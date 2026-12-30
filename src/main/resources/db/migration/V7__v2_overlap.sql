-- Set only by v2 consent blocks; null means the stored opt-out value came from v1.
ALTER TABLE member ADD COLUMN consent_recorded_at TIMESTAMPTZ;
ALTER TABLE member ADD COLUMN source_updated_at TIMESTAMPTZ;
-- A record for this member_key is waiting for identity review.
ALTER TABLE member ADD COLUMN held_for_review BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE member SET held_for_review = TRUE WHERE id IN (SELECT member_id FROM review_queue WHERE status = 'OPEN');

-- Consent is most-restrictive-wins (docs/consent-rule.md). Re-apply it to members merged before this change:
-- an opt-out in any record ever received for the ID stays.
UPDATE member m SET opted_out = TRUE, opt_out_as_of = COALESCE(m.opt_out_as_of, m.snapshot_date), updated_at = now()
WHERE m.opted_out IS NOT TRUE AND EXISTS (
    SELECT 1 FROM raw_source_record r
    WHERE r.tenant_id = m.tenant_id AND r.member_key = m.member_key
      AND lower(btrim(r.payload ->> 'outreach_opt_out')) NOT IN ('', 'false', '0', 'no', 'n'));

-- A death date on a record already held for review also applies.
UPDATE member m SET deceased_date = d.died, updated_at = now()
FROM (SELECT q.member_id, min(cast(nullif(btrim(r.payload ->> 'deceased_date'), '') AS date)) AS died
      FROM review_queue q JOIN raw_source_record r ON r.id = q.raw_id
      WHERE q.status = 'OPEN' GROUP BY q.member_id) d
WHERE m.id = d.member_id AND m.deceased_date IS NULL AND d.died IS NOT NULL;

-- A member with no consent on file is no longer contactable; the index filter must match the worklist query.
DROP INDEX idx_member_worklist;
CREATE INDEX idx_member_worklist ON member (
    tenant_id,
    (CASE risk_level WHEN 'Very High' THEN 0 WHEN 'High' THEN 1 WHEN 'Moderate' THEN 2 WHEN 'Low' THEN 3 ELSE 4 END),
    (COALESCE(last_contact_outcome, '') = 'wrong_number'),
    (cardinality(open_gaps)) DESC,
    last_contact_at ASC NULLS FIRST,
    id)
WHERE deceased_date IS NULL AND opted_out IS FALSE AND NOT opted_out_by_outreach AND cardinality(open_gaps) > 0;
