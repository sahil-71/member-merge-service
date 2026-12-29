-- The source gives care managers by name only, so one row is created per (tenant, name).
CREATE TABLE care_manager (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id TEXT NOT NULL,
    name      TEXT NOT NULL,
    UNIQUE (tenant_id, name)
);

INSERT INTO care_manager (tenant_id, name)
SELECT DISTINCT tenant_id, care_manager FROM member WHERE care_manager IS NOT NULL;

ALTER TABLE member ADD COLUMN care_manager_id UUID REFERENCES care_manager (id);
UPDATE member m SET care_manager_id = c.id FROM care_manager c
WHERE c.tenant_id = m.tenant_id AND c.name = m.care_manager;

DROP INDEX idx_member_care_manager;
ALTER TABLE member DROP COLUMN care_manager;
CREATE INDEX idx_member_care_manager ON member (tenant_id, care_manager_id);
