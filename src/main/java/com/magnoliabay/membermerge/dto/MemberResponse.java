package com.magnoliabay.membermerge.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record MemberResponse(UUID id, String memberKey, String firstName, String lastName, String sex,
		Integer birthYear, String preferredLanguage, String phone, UUID careManagerId, String careManagerName,
		String riskLevel, List<String> openGaps, OffsetDateTime lastContactAt, String lastContactOutcome,
		boolean contactable, List<String> notContactableReasons, List<String> warnings) {
}
