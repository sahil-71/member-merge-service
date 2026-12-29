# member-merge-service

Ingest-and-merge service for Magnolia Bay Health Partners ACO (fictional; all data synthetic).

## Status
Scaffold only: the application starts, creates its database schema and exposes a health check.
Ingest, merge, gap closure, member lookup and worklists are **not implemented yet**.

## Run with Docker (app + separate database)
Needs only Docker.
```
docker compose up --build
```
- Health check: http://localhost:8080/actuator/health
- Database: Postgres on localhost:5432; Flyway creates the schema on startup.

Optional: set `DB_USER` and `DB_PASSWORD` in your shell or a local `.env` file (never commit it).
The defaults are for local development only.

## Run the app outside Docker
Needs JDK 21 and Docker (for the database).
```
docker compose up -d db
./mvnw spring-boot:run
```
On Windows use `mvnw.cmd`. Override the connection with `DB_URL`, `DB_USER`, `DB_PASSWORD`.

## Build and test
Needs JDK 21 and a running Docker (tests start a temporary Postgres).
```
./mvnw clean verify
```

## Planned design
Java 21, Spring Boot 4, Maven, Spring Data JPA, Flyway, PostgreSQL 16.
- Idempotent ingest: upsert on member key + payload hash, so re-exports and overlapping pages change nothing.
- Merge: exact `member_key` with a DOB/sex check, then a strict deterministic fallback; uncertain cases go to a review queue. Newest UTC event time wins per field.
- Claims, including post-snapshot ones, close BCS-E and CBP gaps; unmatched claims are held and retried.
- Tenant = the ACO; practice is a filter. No PHI in logs or URLs.

Out of scope: deployment, outreach/messaging, fuzzy matching, review UI.
