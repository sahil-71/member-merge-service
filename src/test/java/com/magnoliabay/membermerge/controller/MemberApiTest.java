package com.magnoliabay.membermerge.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = "app.api-keys=a:key-a,b:key-b")
@AutoConfigureMockMvc
@Testcontainers
class MemberApiTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-bookworm");

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient db;

	@Test
	void lookupListAndTenantSeparation() throws Exception {
		String page = """
				{"snapshot_date":"2026-12-14","data":[
				 {"member_key":"K1","last_name":"A","care_manager":"One X.","open_gaps":["CBP"],"outreach_opt_out":"yes"},
				 {"member_key":"K2","last_name":"B","care_manager":"Two Y.","open_gaps":["CBP"],"outreach_opt_out":"no"}]}""";
		mvc.perform(post("/api/v1/ingest/members").header("X-API-Key", "key-a").contentType(MediaType.APPLICATION_JSON)
				.content(page)).andExpect(status().isOk());
		String manager = db.sql("SELECT id::text FROM care_manager WHERE name = 'Two Y.'").query(String.class).single();
		String id = db.sql("SELECT id::text FROM member WHERE member_key = 'K1'").query(String.class).single();

		mvc.perform(get("/api/v1/care-managers").header("X-API-Key", "key-a"))
				.andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].memberCount").value(1));
		mvc.perform(get("/api/v1/members?careManagerId=" + manager).header("X-API-Key", "key-a"))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.members[0].memberKey").value("K2"))
				.andExpect(jsonPath("$.members[0].careManagerName").value("Two Y."));
		mvc.perform(get("/api/v1/members/" + id).header("X-API-Key", "key-a"))
				.andExpect(jsonPath("$.contactable").value(false))
				.andExpect(jsonPath("$.notContactableReasons[0]").value("OPTED_OUT"));
		mvc.perform(post("/api/v1/members/search").header("X-API-Key", "key-a").contentType(MediaType.APPLICATION_JSON)
				.content("{\"memberKey\":\"K1\"}")).andExpect(jsonPath("$.id").value(id));

		mvc.perform(get("/api/v1/members/" + id).header("X-API-Key", "key-b")).andExpect(status().isNotFound());
		mvc.perform(get("/api/v1/members?careManagerId=" + manager).header("X-API-Key", "key-b"))
				.andExpect(jsonPath("$.totalElements").value(0));
	}
}
