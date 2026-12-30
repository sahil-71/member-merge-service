package com.magnoliabay.membermerge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.magnoliabay.membermerge.dto.MemberRecord;

class MemberMergeTest {

	private static final LocalDate OLD = LocalDate.parse("2026-12-01");
	private static final LocalDate NEW = LocalDate.parse("2026-12-14");

	private static MemberRecord record(LocalDate snapshot, String phone, String contact, Boolean optedOut,
			String died) {
		return new MemberRecord("K1", "Test", "Person", "F", 1960, "en", phone, "CM", "High", List.of("CBP"),
				Normalizer.utc(contact), contact == null ? null : "reached", optedOut,
				optedOut == null ? null : snapshot, Normalizer.date(died), snapshot, snapshot + "-" + phone, null,
				null);
	}

	@Test
	void parsesEveryOptOutSpelling() {
		for (String yes : List.of("TRUE", "1", "yes", "Y", "unexpected")) {
			assertTrue(Normalizer.optOut(yes), yes);
		}
		for (String no : List.of("0", "N", "no", "false")) {
			assertEquals(Boolean.FALSE, Normalizer.optOut(no), no);
		}
		assertNull(Normalizer.optOut(""));
	}

	@Test
	void resultIsTheSameInEitherOrderAndNewestValuesWin() {
		MemberRecord older = record(OLD, "111", "2026-11-01T10:00:00Z", true, "2026-11-10");
		MemberRecord newer = record(NEW, "222", null, null, null);
		MemberRecord merged = MemberMerge.merge(older, newer);

		assertEquals(merged, MemberMerge.merge(newer, older));
		assertEquals(merged, MemberMerge.merge(merged, older));
		assertEquals("222", merged.phone());
		assertTrue(merged.optedOut(), "a blank must not erase an opt-out");
		assertEquals(LocalDate.parse("2026-11-10"), merged.deceasedDate());
	}

	@Test
	void onlyALaterV2GrantLiftsAnOptOut() {
		MemberRecord optedOut = record(OLD, "111", null, true, null);
		MemberRecord v1No = record(NEW, "111", null, false, null);
		assertTrue(MemberMerge.merge(optedOut, v1No).optedOut());
		assertTrue(MemberMerge.merge(v1No, optedOut).optedOut());

		MemberRecord earlierGrant = v2Consent("2026-11-30T10:00:00Z", false);
		MemberRecord laterGrant = v2Consent("2026-12-05T10:00:00Z", false);
		assertTrue(MemberMerge.merge(optedOut, earlierGrant).optedOut());
		assertEquals(Boolean.FALSE, MemberMerge.merge(optedOut, laterGrant).optedOut());
		assertEquals(Boolean.FALSE, MemberMerge.merge(laterGrant, optedOut).optedOut());
		assertTrue(MemberMerge.merge(v2Consent("2026-12-06T10:00:00Z", true), v1No).optedOut());
	}

	private static MemberRecord v2Consent(String recordedAt, boolean optedOut) {
		var at = Normalizer.utc(recordedAt);
		return new MemberRecord("K1", "Test", "Person", "F", 1960, "en", "111", "CM", "High", List.of("CBP"), null,
				null, optedOut, at.toLocalDate(), null, NEW, recordedAt, at, at);
	}

	@Test
	void latestContactWinsAcrossTimeZones() {
		MemberRecord earlier = record(NEW, "111", "2026-11-01T12:00:00Z", null, null);
		MemberRecord later = record(OLD, "222", "2026-11-01T08:00:00-05:00", null, null); // 13:00Z
		assertEquals(later.lastContactAt(), MemberMerge.merge(earlier, later).lastContactAt());
	}
}
