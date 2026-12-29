-- Match the sort order of the two paged lists, so a page is read from the index instead of sorting a whole tenant.
CREATE INDEX idx_member_name ON member (tenant_id, last_name, first_name, id);

-- The expressions and filter must stay the same as MemberRepository.worklist.
CREATE INDEX idx_member_worklist ON member (
    tenant_id,
    (CASE risk_level WHEN 'Very High' THEN 0 WHEN 'High' THEN 1 WHEN 'Moderate' THEN 2 WHEN 'Low' THEN 3 ELSE 4 END),
    (COALESCE(last_contact_outcome, '') = 'wrong_number'),
    (cardinality(open_gaps)) DESC,
    last_contact_at ASC NULLS FIRST,
    id)
WHERE deceased_date IS NULL AND opted_out IS NOT TRUE AND NOT opted_out_by_outreach AND cardinality(open_gaps) > 0;
