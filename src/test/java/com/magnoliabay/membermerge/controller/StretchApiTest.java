package com.magnoliabay.membermerge.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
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
@AutoConfigureMetrics
@Testcontainers
class StretchApiTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-bookworm");

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient db;

	private void ingest(String snapshot, String records) throws Exception {
		mvc.perform(post("/api/v1/ingest/members").header("X-API-Key", "key-a").contentType(MediaType.APPLICATION_JSON)
				.content("{\"snapshot_date\":\"%s\",\"data\":[%s]}".formatted(snapshot, records)))
				.andExpect(status().isOk());
	}

	@Test
	void rejectedRecordsAuditTrailAndMetrics() throws Exception {
		ingest("2026-12-01", "{\"member_key\":\"K1\",\"phone\":\"1\"},{\"phone\":\"no key\"}");
		ingest("2026-12-14", "{\"member_key\":\"K1\",\"phone\":\"2\"}");
		String id = db.sql("SELECT id::text FROM member WHERE member_key = 'K1'").query(String.class).single();

		mvc.perform(get("/api/v1/admin/rejected").header("X-API-Key", "key-a"))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].reason").value("missing member_key"));
		mvc.perform(get("/api/v1/admin/rejected").header("X-API-Key", "key-b"))
				.andExpect(jsonPath("$.length()").value(0));

		mvc.perform(get("/api/v1/members/" + id + "/audit").header("X-API-Key", "key-a"))
				.andExpect(jsonPath("$[0].action").value("MEMBER_CREATED"))
				.andExpect(jsonPath("$[1].action").value("MEMBER_MERGED"))
				.andExpect(jsonPath("$[1].detail").value(containsString("phone")));
		mvc.perform(get("/api/v1/members/" + id + "/audit").header("X-API-Key", "key-b"))
				.andExpect(status().isNotFound());

		mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
				.andExpect(content().string(containsString("ingest_records_total")));
	}
}
