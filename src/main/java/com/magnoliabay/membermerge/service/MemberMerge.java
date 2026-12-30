package com.magnoliabay.membermerge.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;

import com.magnoliabay.membermerge.dto.MemberRecord;

/**
 * Merges two records for the same member_key. The result does not depend on arrival order, and merging the same
 * record again changes nothing.
 */
final class MemberMerge {

	private MemberMerge() {
	}

	/** Same key but a different sex or birth year may be two people, so it must not be merged. */
	static boolean conflicts(MemberRecord a, MemberRecord b) {
		return differ(a.sex(), b.sex()) || differ(a.birthYear(), b.birthYear());
	}

	private static boolean differ(Object a, Object b) {
		return a != null && b != null && !a.equals(b);
	}

	static MemberRecord merge(MemberRecord stored, MemberRecord in) {
		// Newer snapshot wins, then the later source update; the hash only breaks ties.
		Comparator<MemberRecord> age = Comparator.comparing(MemberRecord::snapshotDate)
				.thenComparing((MemberRecord r) -> r.sourceUpdatedAt() == null ? null : r.sourceUpdatedAt().toInstant(),
						Comparator.nullsFirst(Comparator.naturalOrder()))
				.thenComparing(MemberRecord::payloadHash);
		MemberRecord newer = age.compare(in, stored) > 0 ? in : stored;
		MemberRecord older = newer == in ? stored : in;

		// Contact history: the latest event wins, whichever file carried it.
		Comparator<MemberRecord> contact = Comparator
				.comparing((MemberRecord r) -> r.lastContactAt() == null ? null : r.lastContactAt().toInstant(),
						Comparator.nullsFirst(Comparator.naturalOrder()))
				.thenComparing(MemberRecord::lastContactOutcome, Comparator.nullsFirst(Comparator.naturalOrder()));
		MemberRecord contacted = contact.compare(in, stored) > 0 ? in : stored;

		MemberRecord consent = consent(stored, in);

		LocalDate deceased = death(stored, in);

		return new MemberRecord(stored.memberKey(), first(newer.firstName(), older.firstName()),
				first(newer.lastName(), older.lastName()), first(newer.sex(), older.sex()),
				first(newer.birthYear(), older.birthYear()),
				first(newer.preferredLanguage(), older.preferredLanguage()), first(newer.phone(), older.phone()),
				first(newer.careManager(), older.careManager()), first(newer.riskLevel(), older.riskLevel()),
				first(newer.reportedGaps(), older.reportedGaps()), contacted.lastContactAt(), contacted.lastContactOutcome(), consent.optedOut(),
				consent.optOutAsOf(), deceased, newer.snapshotDate(), newer.payloadHash(), consent.consentRecordedAt(), newer.sourceUpdatedAt());
	}

	/** For a record held for review: take only what stops contact. Everything else stays as stored. */
	static MemberRecord restrictions(MemberRecord stored, MemberRecord in) {
		MemberRecord consent = Boolean.TRUE.equals(in.optedOut()) ? consent(stored, in) : stored;
		return new MemberRecord(stored.memberKey(), stored.firstName(), stored.lastName(), stored.sex(),
				stored.birthYear(), stored.preferredLanguage(), stored.phone(), stored.careManager(),
				stored.riskLevel(), stored.reportedGaps(), stored.lastContactAt(), stored.lastContactOutcome(),
				consent.optedOut(), consent.optOutAsOf(), death(stored, in), stored.snapshotDate(),
				stored.payloadHash(), consent.consentRecordedAt(), stored.sourceUpdatedAt());
	}

	/**
	 * Returns the record whose consent value applies. Most restrictive wins (docs/consent-rule.md): an opt-out is
	 * lifted only by an explicit v2 "granted" recorded after it. A blank never changes anything.
	 */
	private static MemberRecord consent(MemberRecord stored, MemberRecord in) {
		if (in.optedOut() == null) {
			return stored;
		}
		if (stored.optedOut() == null) {
			return in;
		}
		if (stored.optedOut().equals(in.optedOut())) {
			// Same answer: keep the v2 one, or the later one, so a later comparison uses the right time.
			boolean storedV2 = stored.consentRecordedAt() != null;
			boolean inV2 = in.consentRecordedAt() != null;
			if (!in.optedOut() && storedV2 != inV2) {
				return inV2 ? in : stored;
			}
			return recorded(in).isAfter(recorded(stored)) ? in : stored;
		}
		MemberRecord out = in.optedOut() ? in : stored;
		MemberRecord allowed = out == in ? stored : in;
		return allowed.consentRecordedAt() != null && recorded(allowed).isAfter(recorded(out)) ? allowed : out;
	}

	/** v1 gives only the export date, so it counts as the end of that day: a grant must be from a later day. */
	private static Instant recorded(MemberRecord r) {
		return r.consentRecordedAt() != null ? r.consentRecordedAt().toInstant()
				: r.optOutAsOf().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
	}

	/** A reported death is never erased. */
	private static LocalDate death(MemberRecord stored, MemberRecord in) {
		return stored.deceasedDate() == null
				|| in.deceasedDate() != null && in.deceasedDate().isBefore(stored.deceasedDate()) ? in.deceasedDate()
						: stored.deceasedDate();
	}

	private static <T> T first(T preferred, T fallback) {
		return preferred != null ? preferred : fallback;
	}
}
