# member-merge-service

Ingest-and-merge service for Magnolia Bay Health Partners ACO (fictional; all data synthetic).

## Status
Ingest, member lookup, lists, the worklist and outcome logging work. The status page is **not implemented yet**.

## Ingest
Every call needs an `X-API-Key`; the key decides which ACO the data belongs to. Docker Compose sets development keys (`dev-magnolia-key`, `dev-harbor-key`). Elsewhere set `API_KEYS=tenant:key,tenant:key`; with none set, every API call is refused.

```
curl -H "X-API-Key: dev-magnolia-key" -H "Content-Type: application/json" \
     --data-binary @members_page_1.json http://localhost:8080/api/v1/ingest/members
curl -H "X-API-Key: dev-magnolia-key" -H "Content-Type: application/json" \
     --data-binary @recent_claims.json http://localhost:8080/api/v1/ingest/claims
```

Sending the same file again changes nothing.

### How data issues are handled
- Opt-out spellings are normalised. A blank means no opt-out recorded, and the member stays contactable (to be confirmed by compliance). An unrecognised value counts as opted out.
- Timestamps are converted to UTC. The newest snapshot wins, the latest contact wins, and a blank never erases an opt-out or date of death.
- A claim marked `closes_gap` with a 2026 service date closes the gap, even if it arrives before the member. The feed has no blood pressure values, so this label is trusted.
- Same `member_key` with a different sex or birth year is held for review.
- Unusable records are stored with a reason, not dropped.

## Member lookup and lists
| Call | Returns |
|---|---|
| `GET /api/v1/care-managers` | Care managers with IDs and member counts |
| `GET /api/v1/members?careManagerId={id}&page=0&size=50` | A page of members, sorted by name; the filter is optional, size is at most 100 |
| `GET /api/v1/members/{id}` | One member |
| `POST /api/v1/members/search` with `{"memberKey":"..."}` | One member, keeping the key out of URLs and logs |

`{id}` is an internal ID. Another ACO's records return 404. Each member shows whether they can be contacted and, if not, why (`DECEASED`, `OPTED_OUT`, `NO_OPEN_GAPS`).

The source gives care managers by name only, so one care manager is created per name within an ACO. Two people with the same name would be merged; a staff directory or source ID would fix that.

## Try it in the browser
Swagger UI is at `/swagger-ui.html` (locally http://localhost:8080/swagger-ui.html). Click **Authorize** and enter an API key.

## Worklist
`GET /api/v1/worklist?careManagerId={id}&page=0&size=50` returns members to contact, most urgent first. Deceased, opted-out and members with no open gaps are left off. Order: risk level, then (within a level) wrong numbers last, then more open gaps, then never contacted or longest since contact. Each entry lists the reasons for its rank and any warnings.

## Outcome logging
`POST /api/v1/members/{id}/outcomes` with header `Idempotency-Key` and body `{"outcome":"reached","occurredAt":"2026-12-29T10:00:00Z"}`.
Outcomes: `reached`, `voicemail`, `no_answer`, `wrong_number`, `opted_out`. `occurredAt` is optional and cannot be in the future.
The latest outcome becomes the member's last contact, which changes their worklist position. `opted_out` removes them from the worklist immediately and permanently: no later export can reverse it. Repeating a call with the same key saves nothing (200 instead of 201); reusing a key for something else returns 409.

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
