package com.betpulse.sports;
import com.betpulse.IntegrationTestBase;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;
@org.springframework.transaction.annotation.Transactional
class DotaSeriesAdapterTest extends IntegrationTestBase {
 @Autowired DotaSeriesService service;
 @Autowired ObjectMapper json;
 @Autowired JdbcTemplate db;
 @Autowired com.betpulse.live.JdbcMatchResultStore liveResults;
 private ObjectNode sample(String name) throws Exception {try(var in=getClass().getResourceAsStream("/sportstats/"+name+".json")){return (ObjectNode)json.readTree(in).path("data").get(0).deepCopy();}}
 private JsonNode body(ObjectNode...rows){ObjectNode b=json.createObjectNode();b.putArray("data").addAll(Arrays.asList(rows));return b;}
 private ObjectNode prepare() throws Exception {
  ObjectNode f=sample("upcoming");String code=UUID.randomUUID().toString();f.put("code",code).put("start_at",Instant.now().plusSeconds(3600).toString());
  ((ObjectNode)f.path("home_team")).put("code","h"+code);((ObjectNode)f.path("away_team")).put("code","a"+code);
  ObjectNode past=f.deepCopy();past.put("code","past"+code.substring(0,20)).put("status","Finished").put("winner","home").put("start_at",Instant.now().minusSeconds(3600).toString());
  ((ObjectNode)past.path("home_team")).put("score",2);((ObjectNode)past.path("away_team")).put("score",0);
  service.ingest(body(past,f));db.update("UPDATE sportstats_state SET success_at=now() WHERE id=1");service.reprice();return f;
 }
 @Test void publishesFromRealPayloadAndVoidsScheduleChangesWithoutReopening() throws Exception {
  ObjectNode f=prepare();String id="DS:"+f.path("code").asText();
  assertThat(db.queryForObject("SELECT count(*) FROM selections WHERE market_id=(SELECT id FROM markets WHERE match_id=?)",Integer.class,id)).isEqualTo(2);
  f.put("start_at",Instant.now().plusSeconds(7200).toString());service.ingest(body(f));service.reprice();
  assertThat(db.queryForObject("SELECT status FROM sport_results WHERE match_id=?",String.class,id)).isEqualTo("VOID");
  assertThat(db.queryForObject("SELECT status FROM markets WHERE match_id=?",String.class,id)).isEqualTo("CLOSED");
 }
 @Test void walkoverCannotBecomeFinalAndClosedMarketCannotReopen() throws Exception {
  ObjectNode f=prepare();String id="DS:"+f.path("code").asText();f.put("status","WO");service.ingest(body(f));
  assertThat(db.queryForObject("SELECT status FROM sport_results WHERE match_id=?",String.class,id)).isEqualTo("VOID");
  f.put("status","NS");service.ingest(body(f));service.reprice();assertThat(db.queryForObject("SELECT status FROM markets WHERE match_id=?",String.class,id)).isEqualTo("CLOSED");
 }
 @Test void finalRequiresWinnerAndCompleteSeries() throws Exception {
  ObjectNode f=sample("results");assertThat(DotaSeriesService.validFinal(f)).isTrue();f.put("winner","home");assertThat(DotaSeriesService.validFinal(f)).isFalse();
 }
 @Test void missingHistoryCannotCreateMarket() throws Exception {
  ObjectNode f=sample("upcoming");f.put("code",UUID.randomUUID().toString());((ObjectNode)f.path("home_team")).put("code",UUID.randomUUID().toString());service.ingest(body(f));service.reprice();
  assertThat(db.queryForObject("SELECT count(*) FROM markets WHERE match_id=?",Integer.class,"DS:"+f.path("code").asText())).isZero();
 }
 @Test void eloQuotesConserveProbabilityAndPrecision(){
  assertThat(DotaSeriesModel.change(1500,1500,true)).isEqualTo(16);
  var q=DotaSeriesModel.quotes(1516,1484,new BigDecimal("0.06"));assertThat(q.get(0).probability().add(q.get(1).probability())).isEqualByComparingTo("1");assertThat(q.get(0).odds().scale()).isEqualTo(3);assertThat(q.get(0).probability().scale()).isEqualTo(8);
 }
 @Test void durableRequestBudgetLimitsBurstAndDailyUse() {
  db.update("DELETE FROM sportstats_requests");
  for(int i=0;i<5;i++) assertThat(service.reserveRequest()).isTrue();
  assertThat(service.reserveRequest()).isFalse();
  db.update("UPDATE sportstats_requests SET requested_at=now()-interval '2 minutes'");
  db.update("INSERT INTO sportstats_requests(requested_at) SELECT now()-interval '2 minutes' FROM generate_series(1,75)");
  assertThat(service.reserveRequest()).isFalse();
  db.update("DELETE FROM sportstats_requests");
 }
 @Test void liveResultPollerNeverEnqueuesSeries() throws Exception {
  ObjectNode f=prepare();String id="DS:"+f.path("code").asText();
  db.update("UPDATE markets SET status='CLOSED' WHERE match_id=?",id);
  liveResults.enqueueClosedMatchesWithoutResult();
  assertThat(db.queryForObject("SELECT count(*) FROM match_results WHERE match_id=?",Integer.class,id)).isZero();
  service.reprice();assertThat(db.queryForObject("SELECT status FROM markets WHERE match_id=?",String.class,id)).isEqualTo("CLOSED");
 }
}
