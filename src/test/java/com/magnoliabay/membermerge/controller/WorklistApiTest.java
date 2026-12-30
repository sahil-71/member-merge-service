package com.magnoliabay.membermerge.controller;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = "app.api-keys=a:key-a,b:key-b")
@AutoConfigureMockMvc
@Testcontainers
class WorklistApiTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-bookworm");

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient db;

	@BeforeEach
	void load() throws Exception {
		db.sql("TRUNCATE member, care_manager, claim, rejected_record, review_queue, raw_source_record CASCADE")
				.update();
		ingest("2026-12-14",
				member("LOW", "Low", "\"CBP\"", null, null, "N", null),
				member("TOP", "Very High", "\"CBP\"", null, null, "N", null),
				member("WRONG", "High", "\"CBP\"", null, "wrong_number", "N", null),
				member("OLD", "High", "\"CBP\"", "2026-11-01T10:00:00Z", "reached", "N", null),
				member("NEVER", "High", "\"CBP\"", null, null, "N", null),
				member("TWO", "High", "\"CBP\",\"BCS-E\"", "2026-12-01T10:00:00Z", "reached", "N", null),
				member("OUT", "Very High", "\"CBP\"", null, null, "yes", null),
				member("BLANK", "Very High", "\"CBP\"", null, null, "", null),
				member("DIED", "Very High", "\"CBP\"", null, null, "N", "2026-11-10"),
				member("DONE", "Very High", "", null, null, "N", null));
	}

	private static String json(String value) {
		return value == null ? "null" : "\"" + value + "\"";
	}

	private static String member(String key, String risk, String gaps, String contact, String outcome, String optOut,
			String died) {
		return """
				{"member_key":"%s","risk_level":"%s","open_gaps":[%s],"last_contact_at":%s,"last_contact_outcome":%s,
				 "outreach_opt_out":"%s","deceased_date":%s}"""
				.formatted(key, risk, gaps, json(contact), json(outcome), optOut, json(died));
	}

	private void ingest(String snapshot, String... members) throws Exception {
		mvc.perform(post("/api/v1/ingest/members").header("X-API-Key", "key-a").contentType(MediaType.APPLICATION_JSON)
				.content("{\"snapshot_date\":\"%s\",\"data\":[%s]}".formatted(snapshot, String.join(",", members))))
				.andExpect(status().isOk());
	}

	private ResultActions worklist(String query) throws Exception {
		return mvc.perform(get("/api/v1/worklist" + query).header("X-API-Key", "key-a"))
				.andExpect(status().isOk());
	}

	private void expectOrder(String... keys) throws Exception {
		worklist("").andExpect(jsonPath("$.items[*].member.memberKey", contains(keys)));
	}

	private String idOf(String key) {
		return db.sql("SELECT id::text FROM member WHERE member_key = ?").param(key).query(String.class).single();
	}

	private ResultActions outcome(String apiKey, String member, String idempotencyKey, String body) throws Exception {
		return mvc.perform(post("/api/v1/members/" + idOf(member) + "/outcomes").header("X-API-Key", apiKey)
				.header("Idempotency-Key", idempotencyKey).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	@Test
	void ordersByRiskPhoneGapsThenLastContactAndExplainsWhy() throws Exception {
		expectOrder("TOP", "TWO", "NEVER", "OLD", "WRONG", "LOW");
		worklist("?page=1&size=2").andExpect(jsonPath("$.totalElements").value(6))
				.andExpect(jsonPath("$.items[0].rank").value(3))
				.andExpect(jsonPath("$.items[0].reasons", contains("High risk", "1 open gap: CBP", "Never contacted")));
		worklist("?careManagerId=00000000-0000-0000-0000-000000000000")
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void outcomesMoveMembersOnceAndOptOutIsPermanent() throws Exception {
		String voicemail = "{\"outcome\":\"voicemail\"}";
		outcome("key-a", "NEVER", "call-1", voicemail).andExpect(status().isCreated());
		outcome("key-a", "NEVER", "call-1", voicemail).andExpect(status().isOk())
				.andExpect(jsonPath("$.duplicate").value(true));
		outcome("key-a", "TOP", "call-1", voicemail).andExpect(status().isConflict());
		outcome("key-a", "TOP", "call-2", "{\"outcome\":\"maybe\"}").andExpect(status().isBadRequest());
		outcome("key-a", "TOP", "call-3", "{\"outcome\":\"reached\",\"occurredAt\":\"2099-01-01T00:00:00Z\"}")
				.andExpect(status().isBadRequest());
		outcome("key-b", "TOP", "call-4", voicemail).andExpect(status().isNotFound());
		expectOrder("TOP", "TWO", "OLD", "NEVER", "WRONG", "LOW");

		outcome("key-a", "TOP", "call-5", "{\"outcome\":\"opted_out\"}").andExpect(status().isCreated());
		ingest("2027-01-05", member("TOP", "Very High", "\"CBP\"", null, null, "N", null));
		expectOrder("TWO", "OLD", "NEVER", "WRONG", "LOW");
	}
}
