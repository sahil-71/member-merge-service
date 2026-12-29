-- One merged record per (tenant, member_key). id is the opaque identifier used in URLs.
CREATE TABLE member (
    id                   UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id            TEXT        NOT NULL,
    member_key           TEXT        NOT NULL,
    first_name           TEXT,
    last_name            TEXT,
    sex                  TEXT,
    birth_year           INT,
    preferred_language   TEXT,
    phone                TEXT,
    care_manager         TEXT,
    risk_level           TEXT,
    reported_gaps        TEXT[]      NOT NULL DEFAULT '{}',  -- as stated by the export
    open_gaps            TEXT[]      NOT NULL DEFAULT '{}',  -- reported minus claim closures
    last_contact_at      TIMESTAMPTZ,
    last_contact_outcome TEXT,
    opted_out            BOOLEAN,                            -- NULL = nothing recorded
    opt_out_as_of        DATE,
    deceased_date        DATE,
    snapshot_date        DATE        NOT NULL,
    payload_hash         TEXT        NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, member_key)
);
CREATE INDEX idx_member_care_manager ON member (tenant_id, care_manager);

-- Claims are kept even when the member is unknown, and apply when the member arrives.
DROP TABLE claim_pending, gap_status, claim;
CREATE TABLE claim (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     TEXT NOT NULL,
    member_key    TEXT NOT NULL,
    code          TEXT NOT NULL,
    service_date  DATE NOT NULL,
    received_date DATE,
    note          TEXT NOT NULL DEFAULT '',
    UNIQUE (tenant_id, member_key, code, service_date, note)
);

CREATE TABLE rejected_record (
    id           BIGSERIAL PRIMARY KEY,
    tenant_id    TEXT        NOT NULL,
    kind         TEXT        NOT NULL,
    reason       TEXT        NOT NULL,
    payload      JSONB       NOT NULL,
    payload_hash TEXT        NOT NULL,
    received_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, kind, payload_hash)
);

-- Superseded V1 sketch tables.
DROP TABLE review_queue, member_source_link, member_golden, member_key_alias, ingest_run CASCADE;
CREATE TABLE review_queue (
    id        BIGSERIAL PRIMARY KEY,
    tenant_id TEXT   NOT NULL,
    raw_id    BIGINT NOT NULL UNIQUE REFERENCES raw_source_record (id),
    member_id UUID   NOT NULL REFERENCES member (id),
    reason    TEXT   NOT NULL,
    status    TEXT   NOT NULL DEFAULT 'OPEN'
);
