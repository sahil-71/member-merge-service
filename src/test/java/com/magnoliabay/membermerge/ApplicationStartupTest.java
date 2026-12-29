package com.magnoliabay.membermerge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Starts the application against a real Postgres, so a broken schema or config fails the build. */
@SpringBootTest
@Testcontainers
class ApplicationStartupTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-bookworm");

	@Autowired
	Flyway flyway;

	@Test
	void startsAndAppliesAllMigrations() {
		assertEquals(0, flyway.info().pending().length);
	}
}
