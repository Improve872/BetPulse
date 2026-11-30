package com.betpulse.admin;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import com.betpulse.catalog.CatalogService;
import com.betpulse.sports.*;
import com.betpulse.shared.error.ApiException;

/** Bounded read models for administration. Never returns credentials or contacts upstream APIs. */
@RestController
@RequestMapping("/api/admin/console")
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public class AdminConsoleController {
    private final JdbcTemplate db;
    private final CatalogService catalog;
    private final FixturesService football;
    private final BasketballFixturesService basketball;
    public AdminConsoleController(JdbcTemplate db, CatalogService catalog, FixturesService football, BasketballFixturesService basketball) {
        this.db=db; this.catalog=catalog; this.football=football; this.basketball=basketball;
    }
    public record Page(List<Map<String,Object>> items, long total, int page, int pageSize) {}
    private Page page(String sql, List<Object> args, int requestedPage) {
        int index=Math.max(0, Math.min(100000,requestedPage));
        Long total=db.queryForObject("SELECT count(*) FROM ("+sql+") counted",Long.class,args.toArray());
        List<Object> values=new ArrayList<>(args); values.add(25);values.add(index*25);
        return new Page(db.queryForList(sql+" LIMIT ? OFFSET ?",values.toArray()),total,index,25);
    }
    @GetMapping("/summary")
    public Map<String,Object> summary() {
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("totals",db.queryForMap("""
            SELECT (SELECT count(*) FROM users) AS users,
                (SELECT count(*) FROM bets WHERE status='PLACED') AS open_bets,
                (SELECT count(*) FROM bets WHERE status='NEEDS_REVIEW') AS review_bets,
                (SELECT count(*) FROM markets WHERE status='SUSPENDED') AS suspended_markets,
                (SELECT COALESCE(sum(held_cents),0) FROM wallets) AS held_cents,
                (SELECT COALESCE(sum(potential_payout_cents),0) FROM bets WHERE status IN ('PLACED','NEEDS_REVIEW')) AS potential_cents,
                (SELECT count(*) FROM sport_results WHERE status='PENDING' AND kickoff_at<now()-interval '6 hours') AS overdue_results
            """));
        out.put("exposure",db.queryForList("""
            SELECT m.sport,count(*) AS bets, sum(b.stake_cents) AS stake_cents,
                sum(b.potential_payout_cents) AS potential_cents
            FROM bets b JOIN markets m ON m.id=b.market_id
            WHERE b.status IN ('PLACED','NEEDS_REVIEW') GROUP BY m.sport ORDER BY m.sport
            """));
        var feed=catalog.getLobby().feed();
        var fb=football.getFixtures(); var bb=basketball.getFixtures();
        out.put("feeds",List.of(
            Map.of("name","Dota en vivo", "status",feed.status(),"updated",Objects.toString(feed.lastSuccessAt(),"Sin datos")),
            Map.of("name","Fútbol","status",fb.status(),"updated",Objects.toString(fb.lastSuccessAt(),"Sin datos")),
            Map.of("name","NBA","status",bb.status(),"updated",Objects.toString(bb.lastSuccessAt(),"Sin datos"))));
        out.put("sportstats",db.queryForMap("""
            SELECT success_at, attempted_at,
                (SELECT count(*) FROM sportstats_requests WHERE requested_at>now()-interval '24 hours') AS used,
                CASE WHEN success_at IS NULL THEN 'DOWN' WHEN success_at<now()-interval '2 hours' THEN 'STALE' ELSE 'LIVE' END AS status
            FROM sportstats_state WHERE id=1
            """));
        return out;
    }
    @GetMapping("/markets")
    public Page markets(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String sport,
            @RequestParam(defaultValue="") String status,@RequestParam(defaultValue="0") int page) {
        String like="%"+q.trim().toLowerCase(Locale.ROOT)+"%";
        return page("""
            SELECT m.id,m.match_id,m.title,m.market_key,m.sport,m.source,m.status,m.version,m.suspension_reason,
                m.admin_suspended,m.updated_at,r.kickoff_at,
                COALESCE((SELECT jsonb_agg(jsonb_build_object('key',s.selection_key,'label',s.label,'odds',s.odds) ORDER BY s.selection_key)::text FROM selections s WHERE s.market_id=m.id),'[]') AS selections,
                (SELECT count(*) FROM bets b WHERE b.market_id=m.id AND b.status IN ('PLACED','NEEDS_REVIEW')) AS open_bets
            FROM markets m LEFT JOIN sport_results r ON r.match_id=m.match_id
            WHERE (?='' OR m.sport=?) AND (?='' OR m.status=?)
                AND (lower(m.title) LIKE ? OR lower(m.match_id) LIKE ? OR EXISTS(SELECT 1 FROM selections s WHERE s.market_id=m.id AND lower(s.label) LIKE ?))
            ORDER BY CASE m.status WHEN 'OPEN' THEN 0 WHEN 'SUSPENDED' THEN 1 ELSE 2 END,m.updated_at DESC,m.id
            """,List.of(sport,sport,status,status,like,like,like),page);
    }
    @GetMapping("/bets")
    public Page bets(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String sport,
            @RequestParam(defaultValue="") String status,@RequestParam(defaultValue="0") int page) {
        String like="%"+q.trim().toLowerCase(Locale.ROOT)+"%";
        return page("""
            SELECT b.id,b.user_id,u.email,b.match_id,b.market_title,b.selection_label,b.stake_cents,b.potential_payout_cents,b.status,b.created_at,m.sport,s.payout_cents,s.resolved_at
            FROM bets b JOIN users u ON u.id=b.user_id JOIN markets m ON m.id=b.market_id LEFT JOIN settlements s ON s.bet_id=b.id
            WHERE (?='' OR b.status=?) AND (?='' OR m.sport=?) AND (lower(u.email) LIKE ? OR lower(b.market_title) LIKE ? OR lower(b.match_id) LIKE ?)
            ORDER BY b.created_at DESC,b.id
            """,List.of(status,status,sport,sport,like,like,like),page);
    }
    @GetMapping("/users")
    public Page users(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page) {
        String like="%"+q.trim().toLowerCase(Locale.ROOT)+"%";
        return page("""
            SELECT u.id,u.email,u.display_name,u.status,u.created_at,COALESCE(w.available_cents,0) AS available_cents,COALESCE(w.held_cents,0) AS held_cents,
                (SELECT string_agg(role_name,', ' ORDER BY role_name) FROM user_roles WHERE user_id=u.id) AS roles
            FROM users u LEFT JOIN wallets w ON w.user_id=u.id WHERE lower(u.email) LIKE ? OR lower(u.display_name) LIKE ?
            ORDER BY u.created_at DESC,u.id
            """,List.of(like,like),page);
    }
    @GetMapping("/users/{id}")
    public Map<String,Object> user(@PathVariable UUID id) {
        List<Map<String,Object>> rows=db.queryForList("""
            SELECT u.id,u.email,u.display_name,u.status,u.created_at,w.available_cents,w.held_cents,
                (SELECT string_agg(role_name,', ' ORDER BY role_name) FROM user_roles WHERE user_id=u.id) AS roles
            FROM users u LEFT JOIN wallets w ON w.user_id=u.id WHERE u.id=?
            """,id);
        if(rows.isEmpty()) throw ApiException.notFound("USER_NOT_FOUND","El usuario no existe.");
        return rows.get(0);
    }
    @GetMapping("/users/{id}/history")
    public Page userHistory(@PathVariable UUID id,@RequestParam(defaultValue="bets") String kind,@RequestParam(defaultValue="0") int page) {
        user(id);
        if("wallet".equals(kind)) return page("""
            SELECT t.id,t.type,t.reference,t.created_at,e.amount_cents,a.account_type
            FROM ledger_entries e JOIN ledger_accounts a ON a.id=e.account_id JOIN ledger_transactions t ON t.id=e.transaction_id
            WHERE a.owner_user_id=? ORDER BY t.created_at DESC,e.id DESC
            """,List.of(id),page);
        if("audit".equals(kind)) return page("""
            SELECT a.id,a.action,a.entity_type,a.entity_id,a.details::text AS details,a.created_at,u.email AS actor
            FROM audit_logs a LEFT JOIN users u ON u.id=a.actor_user_id
            WHERE a.actor_user_id=? OR (a.entity_type IN ('USER','WALLET') AND a.entity_id=?) OR a.details->>'targetUserId'=? OR a.details->>'userId'=?
            ORDER BY a.created_at DESC,a.id DESC
            """,List.of(id,id.toString(),id.toString(),id.toString()),page);
        return page("SELECT id,match_id,market_title,selection_label,stake_cents,potential_payout_cents,status,created_at FROM bets WHERE user_id=? ORDER BY created_at DESC,id",List.of(id),page);
    }
    @GetMapping("/audit")
    public Page audit(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String action,
            @RequestParam(defaultValue="") String from,@RequestParam(defaultValue="") String to,@RequestParam(defaultValue="0") int page) {
        String like="%"+q.trim().toLowerCase(Locale.ROOT)+"%";
        java.sql.Date start=date(from),end=date(to);
        return page("""
            SELECT a.id,a.action,a.entity_type,a.entity_id,a.details::text AS details,a.created_at,u.email AS actor
            FROM audit_logs a LEFT JOIN users u ON u.id=a.actor_user_id
            WHERE (?='' OR a.action=?) AND (lower(COALESCE(u.email,'')) LIKE ? OR lower(a.entity_id) LIKE ? OR lower(a.action) LIKE ?)
                AND (CAST(? AS date) IS NULL OR (a.created_at AT TIME ZONE 'America/Lima') >= CAST(? AS date))
                AND (CAST(? AS date) IS NULL OR (a.created_at AT TIME ZONE 'America/Lima') < CAST(? AS date)+interval '1 day')
            ORDER BY a.created_at DESC,a.id DESC
            """,Arrays.asList(action,action,like,like,like,start,start,end,end),page);
    }
    private static java.sql.Date date(String value) {
        try {return value.isBlank()?null:java.sql.Date.valueOf(value);} catch(IllegalArgumentException e) {throw ApiException.badRequest("INVALID_DATE","La fecha debe tener formato AAAA-MM-DD.");}
    }
    @GetMapping("/incidents")
    public Page incidents(@RequestParam(defaultValue="0") int page) {
        return page("""
            SELECT r.match_id,r.sport,r.kickoff_at,r.attempts,r.last_attempt_at,r.detail,
                (SELECT count(*) FROM bets b WHERE b.match_id=r.match_id AND b.status IN ('PLACED','NEEDS_REVIEW')) AS open_bets
            FROM sport_results r WHERE r.status='PENDING' AND r.kickoff_at<now()-interval '6 hours'
            ORDER BY r.kickoff_at,r.match_id
            """,List.of(),page);
    }
}
