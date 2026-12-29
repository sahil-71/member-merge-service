-- Outcomes logged through the API. Rows are never updated, so this is also the audit trail of outcome writes.
CREATE TABLE outreach_outcome (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       TEXT        NOT NULL,
    member_id       UUID        NOT NULL REFERENCES member (id),
    outcome         TEXT        NOT NULL,
    occurred_at     TIMESTAMPTZ NOT NULL,
    idempotency_key TEXT        NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, idempotency_key)
);
CREATE INDEX idx_outcome_member ON outreach_outcome (tenant_id, member_id);

-- Kept apart from the export's opt_out value, so that no later file can reverse an opt-out given on a call.
ALTER TABLE member ADD COLUMN opted_out_by_outreach BOOLEAN NOT NULL DEFAULT FALSE;
