package com.magnoliabay.membermerge.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
class IngestApiTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-bookworm");

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient db;

	@BeforeEach
	void clean() {
		db.sql("TRUNCATE member, care_manager, claim, rejected_record, review_queue, raw_source_record CASCADE").update();
	}

	private static String member(String key, String sex, String phone) {
		return """
				{"member_key":"%s","sex":"%s","birth_year":1960,"phone":"%s","risk_level":"High",
				 "open_gaps":["CBP","BCS-E"],"outreach_opt_out":""}""".formatted(key, sex, phone);
	}

	private static String page(String snapshot, String... members) {
		return "{\"snapshot_date\":\"%s\",\"data\":[%s]}".formatted(snapshot, String.join(",", members));
	}

	private static final String CLAIM = """
			{"data":[{"member_key":"K1","code":"CBP","service_date":"2026-12-16","note":"closes_gap"}]}""";

	private ResultActions send(String key, String path, String body) throws Exception {
		return mvc.perform(post("/api/v1/ingest/" + path).header("X-API-Key", key)
				.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private long count(String sql) {
		return db.sql(sql).query(Long.class).single();
	}

	@Test
	void replayAndOverlappingPagesDoNotDuplicate() throws Exception {
		String first = page("2026-12-14", member("K1", "F", "1"), member("K2", "F", "2"));
		send("key-a", "members", first).andExpect(jsonPath("$.created").value(2));
		send("key-a", "members", first).andExpect(jsonPath("$.unchanged").value(2));
		send("key-a", "members", page("2026-12-14", member("K2", "F", "2"), member("K3", "F", "3")))
				.andExpect(jsonPath("$.created").value(1)).andExpect(jsonPath("$.unchanged").value(1));

		assertEquals(3, count("SELECT count(*) FROM member"));
		assertEquals(3, count("SELECT count(*) FROM raw_source_record"));
	}

	@Test
	void olderFileDoesNotOverwrite() throws Exception {
		send("key-a", "members", page("2026-12-14", member("K1", "F", "new")));
		send("key-a", "members", page("2026-12-01", member("K1", "F", "old")))
				.andExpect(jsonPath("$.unchanged").value(1));
		assertEquals(1, count("SELECT count(*) FROM member WHERE phone = 'new'"));
	}

	@Test
	void claimArrivingFirstClosesTheGapAndStaysClosed() throws Exception {
		send("key-a", "claims", CLAIM).andExpect(jsonPath("$.created").value(1));
		send("key-a", "claims", CLAIM).andExpect(jsonPath("$.unchanged").value(1));
		send("key-a", "members", page("2026-12-14", member("K1", "F", "1")));
		send("key-a", "members", page("2026-12-20", member("K1", "F", "2")));

		assertEquals(1, count("SELECT count(*) FROM member WHERE open_gaps = ARRAY['BCS-E']"));
	}

	@Test
	void conflictingSexIsHeldForReviewOnce() throws Exception {
		send("key-a", "members", page("2026-12-14", member("K1", "F", "1")));
		send("key-a", "members", page("2026-12-20", member("K1", "M", "2")))
				.andExpect(jsonPath("$.heldForReview").value(1));
		send("key-a", "members", page("2026-12-20", member("K1", "M", "2")));

		assertEquals(1, count("SELECT count(*) FROM review_queue"));
		assertEquals(1, count("SELECT count(*) FROM member WHERE sex = 'F' AND phone = '1'"));
	}

	@Test
	void tenantsAreSeparateAndAKeyIsRequired() throws Exception {
		send("key-a", "members", page("2026-12-14", member("K1", "F", "1")));
		send("key-b", "members", page("2026-12-14", member("K1", "F", "1"))).andExpect(jsonPath("$.created").value(1));
		send("key-b", "claims", CLAIM);

		assertEquals(1, count("SELECT count(*) FROM member WHERE tenant_id = 'a' AND 'CBP' = ANY(open_gaps)"));
		assertEquals(0, count("SELECT count(*) FROM member WHERE tenant_id = 'b' AND 'CBP' = ANY(open_gaps)"));
		send("wrong", "members", page("2026-12-14")).andExpect(status().isUnauthorized());
	}
}
