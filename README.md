# member-merge-service

Ingest-and-merge service for Magnolia Bay Health Partners ACO (fictional; all data synthetic).
It merges member exports and claims into one record per member and serves lookup, lists, a prioritised worklist and outcome logging.

**Deployment:** this service runs locally only. There is no hosted URL.

## Run locally

### 1. What you need
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (or Docker with Compose), running
- Git
- Ports 8080 and 5432 free

Java and Maven are not needed for these steps.

### 2. Get the code and start it
```
git clone https://github.com/sahil-71/member-merge-service.git
cd member-merge-service
docker compose up --build -d
```
The first build downloads images and dependencies, so it takes a few minutes. This starts the app and a separate Postgres database; tables are created automatically.

### 3. Check it is up
Open http://localhost:8080/actuator/health. It should show `"status":"UP"`. The root address `/` has no page.

### 4. Load the data
The export files are not in this repository. From the folder that holds them:

Windows (PowerShell):
```powershell
foreach ($i in 1..3) {
  curl.exe -H "X-API-Key: dev-magnolia-key" -H "Content-Type: application/json" --data-binary "@members_page_$i.json" http://localhost:8080/api/v1/ingest/members
}
curl.exe -H "X-API-Key: dev-magnolia-key" -H "Content-Type: application/json" --data-binary "@recent_claims.json" http://localhost:8080/api/v1/ingest/claims
```

macOS or Linux:
```bash
for i in 1 2 3; do
  curl -H "X-API-Key: dev-magnolia-key" -H "Content-Type: application/json" --data-binary @members_page_$i.json http://localhost:8080/api/v1/ingest/members
done
curl -H "X-API-Key: dev-magnolia-key" -H "Content-Type: application/json" --data-binary @recent_claims.json http://localhost:8080/api/v1/ingest/claims
```
Running the same commands again changes nothing: every record is reported as `unchanged`.

### 5. Use it
| Page | Address |
|---|---|
| API documentation (Swagger UI) | http://localhost:8080/swagger-ui.html |
| Status page | http://localhost:8080/admin.html |

In Swagger, click **Authorize** and enter `dev-magnolia-key`. With the provided files the status page shows 112 members (fewer than 99 contactable, because blank consent is excluded), 8 opted out, 3 deceased and 8 claims.

### 6. Stop
```
docker compose stop      # keeps the data
docker compose down -v   # removes containers and data
```

## Configuration
| Variable | Purpose | Local default |
|---|---|---|
| `API_KEYS` | `tenant:key,tenant:key`; with none set, every API call is refused | `magnolia:dev-magnolia-key,harbor:dev-harbor-key` (set by Docker Compose) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Database connection | the Compose database |

Override them in your shell or a local `.env` file, which Git ignores. The defaults are for local development only.

## Develop without building the image
Needs JDK 21 and Docker for the database. Set `API_KEYS` first, then:
```
docker compose up -d db
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```
Tests start a temporary Postgres, so Docker must be running:
```
./mvnw clean verify
```

## API
Every `/api` call needs `X-API-Key`; the key decides the ACO. Another ACO's records return 404.

| Call | Purpose |
|---|---|
| `POST /api/v1/ingest/members`, `POST /api/v1/ingest/claims` | Load an export page or the claims feed; safe to replay |
| `GET /api/v1/care-managers` | Care managers with IDs and member counts |
| `GET /api/v1/members?careManagerId={id}&page=0&size=50` | Members sorted by name; the filter is optional, size at most 100 |
| `GET /api/v1/members/{id}` | One member by internal ID |
| `POST /api/v1/members/search` with `{"memberKey":"..."}` | One member by member key, kept out of URLs and logs |
| `GET /api/v1/worklist?careManagerId={id}&page=0&size=50` | Members to contact, most urgent first |
| `POST /api/v1/members/{id}/outcomes` | Log an outreach outcome |
| `GET /api/v1/admin/status` | Counts for the ACO |
| `/actuator/health/liveness`, `/actuator/health/readiness` | Health and readiness (no key) |

**Worklist:** deceased, opted-out, members with no consent on file and members with no open gaps are left off. Order: risk level, then (within a level) wrong numbers last, then more open gaps, then never contacted or longest since contact. Each entry lists the reasons for its rank and any warnings.

**Outcomes:** send header `Idempotency-Key` and body `{"outcome":"reached"}`, optionally with `occurredAt` (ISO-8601 with offset, not in the future). Outcomes are `reached`, `voicemail`, `no_answer`, `wrong_number`, `opted_out`. The latest one becomes the last contact. `opted_out` removes the member from the worklist permanently; no later export reverses it. Repeating a key saves nothing (200 instead of 201); reusing it for something else returns 409.

## Operations
- **Metrics:** `/actuator/prometheus`, including `ingest_records_total` by kind and result. It needs no key and holds no member data or tenant names; restrict it at the network in production.
- **Dead letters:** `GET /api/v1/admin/rejected` lists records that failed ingestion, with the reason. Fix and send again.
- **Audit trail:** `GET /api/v1/members/{id}/audit` lists creations, merges (changed field names only) and outcome writes. Gap closures from claims are not audited.

## Data issues and how they are handled
- Opt-out is spelled many ways; all are normalised. A blank means no consent on file, so the member is not contactable until a preference is recorded. An unrecognised value counts as opted out.
- Member export v1 and v2 are accepted together. Consent follows [docs/consent-rule.md](docs/consent-rule.md); see also the [v2 change note](docs/change-note-v2.md). `V2_ENABLED=false` rejects v2 records, including their revocations.
- `GET /api/v1/admin/review-queue` lists records held because sex or birth year does not match the stored member.
- Timestamps mix `Z` and offsets; all are converted to UTC. The newest snapshot wins, the latest contact wins, and a blank never erases an opt-out or date of death.
- Claims dated after the member snapshot are applied. A claim marked `closes_gap` with a 2026 service date closes the gap, even if it arrives before the member. The feed has no blood pressure values, so the label is trusted.
- A `wrong_number` last outcome lowers priority within the risk level.
- The same `member_key` with a different sex or birth year is held for review.
- Unusable records are stored with a reason, not dropped.

## Assumptions
- `member_key` is stable within an ACO, and the API key identifies the ACO, because the files do not.
- Care managers are given by name only, so one is created per name within an ACO. Two people with the same name would be merged.
- A member missing from a later export is left unchanged.

## Cut list
Not built: deployment to a host, matching without `member_key` (every record has one), unmerge, a screen for the review queue, auditing of claim-driven gap closures, outreach or messaging.

## Stack
Java 21, Spring Boot 4, Maven, Spring Data JPA, Flyway, PostgreSQL 16.

## Architecture note: 5M records per tenant
**Built today:** one Spring Boot service and one Postgres database. Ingest is synchronous: each page or claims feed is cleaned, merged and saved in one transaction, under a per-tenant lock. Payload hashes and unique constraints turn repeated records and claims into no-ops. Normal merges do not depend on arrival order; records with a conflicting sex or birth year are held for review. Unusable records are saved with a reason. The member list and worklist are indexed in their sort order. There is no queue yet, and nothing has been load-tested.

**To scale (proposed):** uploads are stored as files, and the API returns 202 with a job ID. A splitter publishes batches of about 1,000 records to a queue partitioned by tenant and a hash of `member_key`, so one member's records reach one worker, in order.

**Backpressure:** workers pull at their own pace with fixed concurrency and database connections. When queue depth passes a limit, the splitter pauses and new uploads receive 429 with Retry-After. Per-tenant quotas stop one ACO starving others.

**Retries and replays:** delivery is at least once, which is safe because repeats are already no-ops. Failed batches retry with backoff, then go to a dead-letter queue.

**Store:** Postgres. Its transactions and unique constraints enforce idempotency. It gives up easy horizontal write scaling: all writes go to one primary, and large total counts become slow. With 5M records per tenant arriving from about 120 feeds, I would partition tables by tenant, add read replicas, cache counts and, if one primary cannot absorb writes, shard by tenant.

## AI-usage note
I used Claude Code (Claude) to plan, write the code, tests and documents, and run builds. One AI output we fixed: while moving the page-size check into a shared method, Claude's edit made the method call itself. It compiled, but the worklist returned nothing when run against the data; the logs showed a StackOverflowError. I made the scope and design decisions: blank opt-out means contactable (later reversed by the compliance consent rule), layered packages, Spring Data JPA over JDBC, a care manager table, enums, Swagger, a Postgres image that accepts my timezone, permanent phone opt-outs, and local-only deployment. I reviewed the work step by step.
