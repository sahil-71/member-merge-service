package com.magnoliabay.membermerge.dto;

/** occurredAt is optional (ISO-8601 with offset) and defaults to now. */
public record OutcomeRequest(String outcome, String occurredAt) {
}
