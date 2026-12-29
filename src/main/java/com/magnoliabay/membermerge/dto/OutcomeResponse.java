package com.magnoliabay.membermerge.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.magnoliabay.membermerge.enums.OutreachOutcome;

/** duplicate is true when this Idempotency-Key was already saved and nothing changed. */
public record OutcomeResponse(UUID id, UUID memberId, OutreachOutcome outcome, OffsetDateTime occurredAt, boolean duplicate) {
}
