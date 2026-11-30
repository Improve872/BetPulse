package com.betpulse.sports;

import java.net.URI;
import java.net.http.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.betpulse.markets.*;
import com.betpulse.sports.SportsDtos.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** Durable, quota-bounded adapter. Public reads never contact the provider. */
@Service
public class DotaSeriesService {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final PrematchMarketPublisher publisher;
    private final Clock clock;
    private final OddsProperties odds;
    private final TransactionTemplate tx;
    private final String key;
    private final boolean enabled;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    public DotaSeriesService(JdbcTemplate db, ObjectMapper json, PrematchMarketPublisher publisher,
            Clock clock, OddsProperties odds, PlatformTransactionManager manager,
            @Value("${SPORTSTATS_API_KEY:}") String key,
            @Value("${betpulse.dota-series.scheduler-enabled:true}") boolean enabled) {
        this.db=db; this.json=json; this.publisher=publisher; this.clock=clock; this.odds=odds;
        this.tx=new TransactionTemplate(manager); this.key=key; this.enabled=enabled;
    }
    @Scheduled(initialDelay=15000, fixedDelay=60000)
    public void tick() {
        if (!enabled) return;
        try {
            closeAndExpire();
            if (key.isBlank()) return;
            Boolean due=tx.execute(s -> {
                db.queryForObject("SELECT id FROM sportstats_state WHERE id=1 FOR UPDATE", Integer.class);
                int n=db.update("UPDATE sportstats_state SET attempted_at=? WHERE id=1 AND (attempted_at IS NULL OR attempted_at < ?)",
                    Timestamp.from(clock.instant()), Timestamp.from(clock.instant().minusSeconds(3600)));
                return n>0;
            });
            if (!Boolean.TRUE.equals(due)) return;
            ingest(fetch("future=true&limit=100"));
            LocalDate today=LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
            String range="date_from="+today.minusDays(7)+"&date_to="+today+"&limit=100";
            JsonNode results=fetch(range); ingest(results);
            if (results.path("meta").path("total").asInt()>100) ingest(fetch(range+"&offset=100"));
            db.update("UPDATE sportstats_state SET success_at=? WHERE id=1",Timestamp.from(clock.instant()));
            reprice();
        } catch (Exception exception) {
            // Do not log provider bodies, headers or credentials.
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Dota prepartida: actualización incompleta ({})", exception.getClass().getSimpleName());
        }
    }
    private JsonNode fetch(String query) throws Exception {
        boolean reserved=reserveRequest();
        if (!reserved) throw new IllegalStateException("Request budget exhausted");
        HttpRequest request=HttpRequest.newBuilder(URI.create("https://api.sportstatsapi.com/api/v1/esports/matches?game=dota2&"+query))
            .timeout(Duration.ofSeconds(20)).header("Authorization","Bearer "+key).header("Accept","application/json").GET().build();
        HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=200) throw new IllegalStateException("Provider unavailable");
        JsonNode body=json.readTree(response.body());
        if (!body.path("success").asBoolean() || !body.path("data").isArray()) throw new IllegalStateException("Invalid response");
        return body;
    }
    boolean reserveRequest() {
        return Boolean.TRUE.equals(tx.execute(s -> {
            db.queryForObject("SELECT id FROM sportstats_state WHERE id=1 FOR UPDATE", Integer.class);
            Long daily=db.queryForObject("SELECT count(*) FROM sportstats_requests WHERE requested_at >= ?", Long.class,
                Timestamp.from(clock.instant().minusSeconds(86400)));
            Long minute=db.queryForObject("SELECT count(*) FROM sportstats_requests WHERE requested_at >= ?", Long.class,
                Timestamp.from(clock.instant().minusSeconds(60)));
            if (daily>=80 || minute>=5) return false;
            db.update("INSERT INTO sportstats_requests(requested_at) VALUES (?)",Timestamp.from(clock.instant()));
            return true;
        }));
    }
    public void ingest(JsonNode body) {
        tx.executeWithoutResult(s -> {
            for (JsonNode row:body.path("data")) {
                if (!"dota2".equals(row.path("game").asText()) || row.path("code").asText().isBlank()) continue;
                Instant kickoff;
                try { kickoff=Instant.parse(row.path("start_at").asText()); } catch (RuntimeException e) { continue; }
                String code=row.path("code").asText();
                List<JsonNode> old=db.query("SELECT payload::text FROM dota_series WHERE code=? FOR UPDATE",(r,n)->parse(r.getString(1)),code);
                if (!old.isEmpty() && (!team(old.get(0),"home").equals(team(row,"home"))
                    || !team(old.get(0),"away").equals(team(row,"away"))
                    || old.get(0).path("best_of").asInt()!=row.path("best_of").asInt()
                    || ("NS".equals(row.path("status").asText()) && !old.get(0).path("start_at").asText().equals(row.path("start_at").asText())))) {
                    voidResult(code,"Fixture modificado");
                }
                // A final result cannot regress to a delayed scheduled response.
                if (!old.isEmpty() && validFinal(old.get(0)) && !validFinal(row)) continue;
                db.update("INSERT INTO dota_series(code,payload,first_kickoff,updated_at) VALUES (?,CAST(? AS jsonb),?,?) ON CONFLICT(code) DO UPDATE SET payload=EXCLUDED.payload, first_kickoff=LEAST(dota_series.first_kickoff,EXCLUDED.first_kickoff), updated_at=EXCLUDED.updated_at",
                    code,row.toString(),Timestamp.from(kickoff),Timestamp.from(clock.instant()));
                applyResult(row);
            }
        });
    }
    private void applyResult(JsonNode row) {
        String code=row.path("code").asText();
        if (!"NS".equals(row.path("status").asText())) publisher.closeMarkets("DS:"+code);
        if (validFinal(row)) {
            db.update("UPDATE sport_results SET status='READY',home_score=?,away_score=?,winner=?,source='SPORTSTATS',detail='FINAL',resolved_at=now(),updated_at=now() WHERE match_id=? AND status='PENDING'",
                row.path("home_team").path("score").asInt(),row.path("away_team").path("score").asInt(),
                row.path("winner").asText().toUpperCase(Locale.ROOT),"DS:"+code);
        } else if (Set.of("WO","Cancelled","Canceled","Postponed","Abandoned").contains(row.path("status").asText())) voidResult(code,"Serie anulada por proveedor");
    }
    public static boolean validFinal(JsonNode row) {
        int bo=row.path("best_of").asInt();
        if (!"Finished".equals(row.path("status").asText()) || !Set.of(1,3,5).contains(bo)) return false;
        JsonNode h=row.path("home_team").path("score"), a=row.path("away_team").path("score");
        if (!h.isIntegralNumber() || !a.isIntegralNumber()) return false;
        int home=h.asInt(),away=a.asInt(), needed=bo/2+1;
        return home>=0 && away>=0 && Math.max(home,away)==needed && Math.min(home,away)<needed
            && row.path("winner").asText().equals(home>away?"home":"away");
    }
    private void voidResult(String code,String detail) {
        publisher.closeMarkets("DS:"+code);
        db.update("UPDATE sport_results SET status='VOID',detail=?,resolved_at=now(),updated_at=now() WHERE match_id=? AND status='PENDING'",detail,"DS:"+code);
    }
    public void closeAndExpire() {
        publisher.closeStarted("DOTA_SERIES");
        db.update("UPDATE sport_results SET status='VOID',detail='Sin resultado en 48 h',resolved_at=now(),updated_at=now() WHERE sport='DOTA_SERIES' AND status='PENDING' AND kickoff_at < ?",Timestamp.from(clock.instant().minusSeconds(172800)));
    }
    public void reprice() {
        tx.executeWithoutResult(s -> {
            Map<String,Double> ratings=new HashMap<>();
            for (JsonNode row:rows()) {
                if (!validFinal(row)) continue;
                String h=team(row,"home"), a=team(row,"away");
                double rh=ratings.getOrDefault(h,1500.0),ra=ratings.getOrDefault(a,1500.0);
                double delta=DotaSeriesModel.change(rh,ra,"home".equals(row.path("winner").asText()));
                ratings.put(h,rh+delta);ratings.put(a,ra-delta);
            }
            for (JsonNode row:rows()) {
                String code=row.path("code").asText();
                if (!"NS".equals(row.path("status").asText()) || !Set.of(1,3,5).contains(row.path("best_of").asInt())) continue;
                Instant start=firstKickoff(code);
                if (!recent(code) || !start.isAfter(clock.instant()) || !ratings.containsKey(team(row,"home")) || !ratings.containsKey(team(row,"away")) || !knownTeams(row)) continue;
                publisher.registerResult("DS:"+code,"DOTA_SERIES",row.path("league_code").asText(),code,start);
                db.update("UPDATE sport_results SET source='SPORTSTATS' WHERE match_id=?","DS:"+code);
                if (!"PENDING".equals(publisher.resultStatus("DS:"+code))) continue;
                publisher.publish("DS:"+code,"DOTA_SERIES","SERIES_WINNER","Ganador de la serie · BO"+row.path("best_of").asInt(),null,
                    DotaSeriesModel.quotes(ratings.get(team(row,"home")),ratings.get(team(row,"away")),odds.getMargin()),"ELO_SERIES_V1",
                    k->row.path("HOME".equals(k)?"home_team":"away_team").path("name").asText(),"SPORTSTATS");
            }
        });
    }
    private static boolean knownTeams(JsonNode row) {
        return !team(row,"home").isBlank() && !team(row,"away").isBlank() && !team(row,"home").equals(team(row,"away"))
            && !row.path("home_team").path("name").asText().isBlank() && !row.path("away_team").path("name").asText().isBlank()
            && !row.path("home_team").path("name").asText().equalsIgnoreCase("TBD") && !row.path("away_team").path("name").asText().equalsIgnoreCase("TBD");
    }
    private List<JsonNode> rows() {
        return db.query("SELECT payload::text FROM dota_series ORDER BY first_kickoff,code",(r,n)->parse(r.getString(1)));
    }
    private boolean recent(String code) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT updated_at > ? FROM dota_series WHERE code=?", Boolean.class, Timestamp.from(clock.instant().minusSeconds(7200)), code));
    }
    private Instant firstKickoff(String code) { return db.queryForObject("SELECT first_kickoff FROM dota_series WHERE code=?",Timestamp.class,code).toInstant(); }
    private JsonNode parse(String value) { try { return json.readTree(value); } catch(Exception e) { throw new IllegalStateException("Invalid cached JSON",e); } }
    private static String team(JsonNode row,String side) { return row.path(side+"_team").path("code").asText(); }
    public FixturesResponse fixtures() {
        Instant success=db.queryForObject("SELECT success_at FROM sportstats_state WHERE id=1",(r,n)->r.getTimestamp(1)==null?null:r.getTimestamp(1).toInstant());
        boolean fresh=success!=null && success.plusSeconds(7200).isAfter(clock.instant());
        Map<String,List<FixtureView>> groups=new LinkedHashMap<>();
        Map<String,String> names=new HashMap<>();
        for(JsonNode row:rows()) {
            Instant start=firstKickoff(row.path("code").asText());
            if (!start.isAfter(clock.instant()) || !"NS".equals(row.path("status").asText()) || !knownTeams(row)) continue;
            String league=row.path("league_code").asText()+":"+row.path("division_code").asText(),name=row.path("league_name").asText(); names.put(league,name);
            groups.computeIfAbsent(league,k->new ArrayList<>()).add(new FixtureView(row.path("code").asText(),league,name,start,"SCHEDULED",
                "BO"+row.path("best_of").asInt(),viewTeam(row,"home"),viewTeam(row,"away"),null,null,null,List.of()));
        }
        FixturesResponse result=publisher.attachMarkets(new FixturesResponse("DOTA_SERIES",success==null?clock.instant():success,success==null?"DOWN":fresh?"LIVE":"STALE",success,null,
            groups.entrySet().stream().map(e->new LeagueFixtures(e.getKey(),names.get(e.getKey()),e.getValue())).toList()),"DOTA_SERIES","DS:");
        if(fresh) return new FixturesResponse(result.sport(),result.updatedAt(),result.status(),success,null,result.leagues().stream().map(l->new LeagueFixtures(l.id(),l.name(),l.fixtures().stream().map(f->recent(f.id())?f:f.withMarkets(List.of())).toList())).toList());
        return new FixturesResponse(result.sport(),result.updatedAt(),result.status(),success,null,result.leagues().stream().map(l->new LeagueFixtures(l.id(),l.name(),l.fixtures().stream().map(f->f.withMarkets(List.of())).toList())).toList());
    }
    private static FixtureTeam viewTeam(JsonNode row,String side) {
        JsonNode t=row.path(side+"_team"); return new FixtureTeam(Integer.toUnsignedLong(t.path("code").asText().hashCode()),t.path("name").asText(),null,null,null);
    }
}
