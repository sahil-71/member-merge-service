# Consent rule (for compliance review)

Owner of the rule: Rahul Pham. Code: `MemberMerge.consent`, `Normalizer.v2`, migration `V7__v2_overlap.sql`.

**Consent is most-restrictive-wins.**

1. A v2 `revoked` or a v1 opt-out sticks.
2. Only an explicit v2 `granted` recorded after the opt-out lifts it. Latest timestamp alone is not enough: a v1
   "not opted out" never lifts anything, however new.
3. v1 carries no consent time, so a v1 opt-out counts as the end of its export date (UTC). A grant must be from a
   later day.
4. Missing or ambiguous values never count as granted: an unrecognised v1 or v2 value is an opt-out, a v2 grant
   without `recordedAt` is ignored, and a blank changes nothing.
5. An opt-out logged on a call (`opted_out_by_outreach`) is never lifted by any file.
6. A member with no consent on file is not contactable (`CONSENT_NOT_RECORDED`) and is left off worklists. They
   still appear in lookup and member lists. A v1 "not opted out" or a dated v2 "granted" makes them contactable.
7. A record held for identity review still applies its opt-out and death date, and nothing else.

## Records merged before this rule
The migration opts out any member for whom any stored v1 record carried an opt-out. This includes records held for
review. These changes are made in SQL and are not in the per-member audit history; `raw_source_record` holds the
evidence.

## Where to check
`GET /api/v1/admin/review-queue` lists held records. `GET /api/v1/members/{id}/history` lists field changes made by
ingest (names only).

## Appendix: assumptions

| Assumption | Why | Who confirms |
|---|---|---|
| IDs are stable and the delta file is wrong for the four held IDs | Omar's expectation | Quillon, through Omar |
| `closes_gap` is reliable | Quillon owns the measure logic | Confirmed by Omar for this exercise |
| A v1 opt-out counts as the end of its export date, so a v2 grant must be from a later day | v1 has no consent time | Rahul |
| A v2 grant without a date is ignored | It can't be shown to be newer | Rahul |
| v1 is still accepted after its cutoff, each record flagged; "after" means snapshot date 2026-12-21 or later | Rejecting it could lose opt-outs | Omar (agreed) |
| A v2 record without a consent block keeps the stored consent | A blank shouldn't change anything | Rahul |
