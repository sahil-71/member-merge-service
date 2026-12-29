-- Which fields a merge changed (names only, never values).
ALTER TABLE audit_log ADD COLUMN detail TEXT;
CREATE INDEX idx_audit_target ON audit_log (tenant_id, target, id);
