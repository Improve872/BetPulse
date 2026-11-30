package com.betpulse.admin;
import com.betpulse.IntegrationTestBase;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithAnonymousUser;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;

@WithMockUser(roles="ADMIN")
class AdminConsoleTest extends IntegrationTestBase {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper json;
 @Test void summaryReadsMetricsWithoutCredentials() throws Exception {
  var r=mvc.perform(get("/api/admin/console/summary")).andExpect(status().isOk()).andExpect(jsonPath("$.totals.users").isNumber()).andExpect(jsonPath("$.sportstats.used").isNumber()).andReturn();
  assertThat(r.getResponse().getContentAsString()).doesNotContain("password_hash","SPORTSTATS_API_KEY","sk_live_");
 }
 @Test void listsAndUserHistoryExecuteRealSql() throws Exception {
  UUID id=db.queryForObject("SELECT id FROM users WHERE email='admin@betpulse.local'",UUID.class);
  for(String path:List.of("markets","bets","users","audit","incidents","users/"+id+"/history?kind=bets","users/"+id+"/history?kind=wallet","users/"+id+"/history?kind=audit")) {
   mvc.perform(get("/api/admin/console/"+path)).andExpect(status().isOk()).andExpect(jsonPath("$.items").isArray()).andExpect(jsonPath("$.pageSize").value(25));
  }
  mvc.perform(get("/api/admin/console/users/"+id)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("admin@betpulse.local")).andExpect(jsonPath("$.password_hash").doesNotExist());
 }
 @Test void auditPaginationHasStableNonOverlappingPagesAndDateFilters() throws Exception {
  String action="QA_"+UUID.randomUUID().toString().replace("-","");
  db.update("INSERT INTO audit_logs(action,entity_type,entity_id,details) SELECT ?,'TEST',n::text,'{}'::jsonb FROM generate_series(1,27)n",action);
  var first=mvc.perform(get("/api/admin/console/audit").param("action",action)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(27)).andExpect(jsonPath("$.items.length()").value(25)).andReturn();
  var second=mvc.perform(get("/api/admin/console/audit").param("action",action).param("page","1")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(2)).andReturn();
  Set<String> ids=new HashSet<>();json.readTree(first.getResponse().getContentAsString()).path("items").forEach(n->ids.add(n.path("id").asText()));
  json.readTree(second.getResponse().getContentAsString()).path("items").forEach(n->assertThat(ids).doesNotContain(n.path("id").asText()));
  mvc.perform(get("/api/admin/console/audit").param("action",action).param("to","2000-01-01")).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
  mvc.perform(get("/api/admin/console/audit").param("from","invalid")).andExpect(status().isBadRequest());
 }
 @Test void marketFilteringIncludesEverySportAndSearchesSelectionLabels() throws Exception {
  String prefix="adm"+UUID.randomUUID().toString().substring(0,8);
  for(String sport:List.of("DOTA","DOTA_SERIES","SOCCER","BASKETBALL")) {
   UUID id=db.queryForObject("INSERT INTO markets(match_id,market_key,market_type,title,status,source,sport) VALUES (?,'SERIES_WINNER','SERIES_WINNER','Test','OPEN','SPORTSTATS',?) RETURNING id",UUID.class,prefix+sport,sport);
   db.update("INSERT INTO selections(market_id,selection_key,label,probability,odds) VALUES (?,'HOME',?,0.5,1.887)",id,prefix+"Team");
   mvc.perform(get("/api/admin/console/markets").param("q",prefix).param("sport",sport)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].sport").value(sport));
  }
  mvc.perform(get("/api/admin/console/markets").param("q",prefix+"Team")).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(4));
 }
 @Test @WithMockUser(roles="USER") void nonAdminCannotReadAnyConsole() throws Exception {
  for(String path:List.of("summary","markets","bets","users","audit","incidents","users/"+UUID.randomUUID(),"users/"+UUID.randomUUID()+"/history")) mvc.perform(get("/api/admin/console/"+path)).andExpect(status().isForbidden());
 }
 @Test @WithAnonymousUser void anonymousCannotReadConsole() throws Exception {mvc.perform(get("/api/admin/console/summary")).andExpect(status().isUnauthorized());}
}
