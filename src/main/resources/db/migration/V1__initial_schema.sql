-- Initial schema (see ../../../../../03-design.md). All data is synthetic.
-- tenant_id = the ACO. Practice is a filter, not a tenant boundary.

CREATE TABLE ingest_run (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    kind          TEXT        NOT NULL CHECK (kind IN ('MEMBERS', 'CLAIMS')),
    started_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at   TIMESTAMPTZ,
    last_page     INT         NOT NULL DEFAULT 0,   -- checkpoint to resume from
    status        TEXT        NOT NULL DEFAULT 'RUNNING'
);

-- Append-only raw landing. Same (tenant, feed, member_key, payload_hash) is stored once.
CREATE TABLE raw_source_record (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    feed          TEXT        NOT NULL,             -- practice feed / source
    member_key    TEXT        NOT NULL,             -- Quillon stable key
    payload       JSONB       NOT NULL,
    payload_hash  TEXT        NOT NULL,
    event_time    TIMESTAMPTZ,                      -- normalised to UTC
    ingest_run_id BIGINT REFERENCES ingest_run (id),
    received_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, feed, member_key, payload_hash)
);
CREATE INDEX idx_raw_member ON raw_source_record (tenant_id, member_key);

CREATE TABLE member_golden (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    member_id     TEXT        NOT NULL,             -- opaque id, e.g. SYN-M-000123
    practice_id   TEXT,
    fields        JSONB       NOT NULL,             -- derived winners per field
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, member_id)
);
CREATE INDEX idx_golden_practice ON member_golden (tenant_id, practice_id, member_id);

-- Merge links: which source rows belong to which golden member. Unmerge = delete link, recompute.
CREATE TABLE member_source_link (
    id            BIGSERIAL PRIMARY KEY,
    golden_id     BIGINT NOT NULL REFERENCES member_golden (id),
    raw_id        BIGINT NOT NULL REFERENCES raw_source_record (id),
    match_rule    TEXT   NOT NULL,                  -- MEMBER_KEY | DETERMINISTIC | MANUAL
    linked_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (golden_id, raw_id)
);

CREATE TABLE member_key_alias (
    tenant_id     TEXT NOT NULL,
    old_key       TEXT NOT NULL,
    new_key       TEXT NOT NULL,
    PRIMARY KEY (tenant_id, old_key)
);

CREATE TABLE claim (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    claim_id      TEXT        NOT NULL,
    member_key    TEXT,
    payload       JSONB       NOT NULL,
    payload_hash  TEXT        NOT NULL,
    event_time    TIMESTAMPTZ,                      -- UTC
    matched       BOOLEAN     NOT NULL DEFAULT FALSE,
    UNIQUE (tenant_id, claim_id, payload_hash)
);

-- Unmatched or ambiguous claims: held and retried every ingest, never dropped.
CREATE TABLE claim_pending (
    claim_row_id  BIGINT PRIMARY KEY REFERENCES claim (id),
    reason        TEXT        NOT NULL,             -- UNMATCHED | AMBIGUOUS
    first_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    attempts      INT         NOT NULL DEFAULT 0
);

CREATE TABLE gap_status (
    tenant_id     TEXT        NOT NULL,
    member_id     TEXT        NOT NULL,
    measure       TEXT        NOT NULL CHECK (measure IN ('BCS-E', 'CBP')),
    open          BOOLEAN     NOT NULL,
    closed_by_claim BIGINT REFERENCES claim (id),
    closed_at     TIMESTAMPTZ,
    PRIMARY KEY (tenant_id, member_id, measure)
);
CREATE INDEX idx_gap_open ON gap_status (tenant_id, measure) WHERE open;

CREATE TABLE review_queue (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    raw_id        BIGINT      NOT NULL REFERENCES raw_source_record (id),
    candidate_golden_id BIGINT REFERENCES member_golden (id),
    reason        TEXT        NOT NULL,
    status        TEXT        NOT NULL DEFAULT 'OPEN',
    decided_by    TEXT,
    decided_at    TIMESTAMPTZ
);

CREATE TABLE audit_log (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    actor         TEXT        NOT NULL,
    action        TEXT        NOT NULL,
    target        TEXT,                             -- opaque ids only, never PHI
    at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
