# Change note: member export v2

**Changed:** v1+v2 accepted. Consent: most-restrictive-wins, reapplied to merged members; no consent on file means not contactable. Late v1 flagged. Mismatches held and flagged (API, `/admin/review-queue`). Unusable v2 gap lists keep stored gaps. Flag: `V2_ENABLED`.

**Held:** SYN-M-343753, 964960, 151323, 359766: names and birth years differ from last week (359766 also sex). We assume IDs are stable and the file is wrong. On ingest, 964960's revocation removes it from worklists; the others stay, flagged.

**Assumed:** `closes_gap` is reliable.

**Deferred:** review resolution, v2 snapshot.

**Risks:** worklists shrink; migration data changes are irreversible.

**Rollback:** redeploy `e82c572`; pause ingest (old code rejects v2, lets v1 clear opt-outs).

## Appendix: assumptions

| Assumption | Why | Who confirms |
|---|---|---|
| IDs are stable and the delta file is wrong for the four held IDs | Omar's expectation | Quillon, through Omar |
| `closes_gap` is reliable | Quillon owns the measure logic | Confirmed by Omar for this exercise |
| A v1 opt-out counts as the end of its export date, so a v2 grant must be from a later day | v1 has no consent time | Rahul |
| A v2 grant without a date is ignored | It can't be shown to be newer | Rahul |
| v1 is still accepted after its cutoff, each record flagged; "after" means snapshot date 2026-12-21 or later | Rejecting it could lose opt-outs | Omar (agreed) |
| A v2 record without a consent block keeps the stored consent | A blank shouldn't change anything | Rahul |
