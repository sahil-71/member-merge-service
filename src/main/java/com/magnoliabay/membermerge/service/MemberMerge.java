package com.magnoliabay.membermerge.service;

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
		// Newer snapshot wins; the hash only breaks ties so the outcome is deterministic.
		Comparator<MemberRecord> age = Comparator.comparing(MemberRecord::snapshotDate)
				.thenComparing(MemberRecord::payloadHash);
		MemberRecord newer = age.compare(in, stored) > 0 ? in : stored;
		MemberRecord older = newer == in ? stored : in;

		// Contact history: the latest event wins, whichever file carried it.
		Comparator<MemberRecord> contact = Comparator
				.comparing((MemberRecord r) -> r.lastContactAt() == null ? null : r.lastContactAt().toInstant(),
						Comparator.nullsFirst(Comparator.naturalOrder()))
				.thenComparing(MemberRecord::lastContactOutcome, Comparator.nullsFirst(Comparator.naturalOrder()));
		MemberRecord contacted = contact.compare(in, stored) > 0 ? in : stored;

		// Opt-out: the newest recorded value wins; a blank never erases it; on the same date, opted out wins.
		MemberRecord consent = stored;
		if (in.optedOut() != null && (stored.optedOut() == null || in.optOutAsOf().isAfter(stored.optOutAsOf())
				|| in.optOutAsOf().equals(stored.optOutAsOf()) && in.optedOut())) {
			consent = in;
		}

		// A reported death is never erased.
		var deceased = stored.deceasedDate() == null
				|| in.deceasedDate() != null && in.deceasedDate().isBefore(stored.deceasedDate()) ? in.deceasedDate()
						: stored.deceasedDate();

		return new MemberRecord(stored.memberKey(), first(newer.firstName(), older.firstName()),
				first(newer.lastName(), older.lastName()), first(newer.sex(), older.sex()),
				first(newer.birthYear(), older.birthYear()),
				first(newer.preferredLanguage(), older.preferredLanguage()), first(newer.phone(), older.phone()),
				first(newer.careManager(), older.careManager()), first(newer.riskLevel(), older.riskLevel()),
				newer.reportedGaps(), contacted.lastContactAt(), contacted.lastContactOutcome(), consent.optedOut(),
				consent.optOutAsOf(), deceased, newer.snapshotDate(), newer.payloadHash());
	}

	private static <T> T first(T preferred, T fallback) {
		return preferred != null ? preferred : fallback;
	}
}
