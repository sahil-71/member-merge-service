package com.magnoliabay.membermerge.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** A cleaned member record, either incoming or already stored. */
public record MemberRecord(String memberKey, String firstName, String lastName, String sex, Integer birthYear,
		String preferredLanguage, String phone, String careManager, String riskLevel, List<String> reportedGaps,
		OffsetDateTime lastContactAt, String lastContactOutcome, Boolean optedOut, LocalDate optOutAsOf,
		LocalDate deceasedDate, LocalDate snapshotDate, String payloadHash, OffsetDateTime consentRecordedAt,
		OffsetDateTime sourceUpdatedAt) {
}
