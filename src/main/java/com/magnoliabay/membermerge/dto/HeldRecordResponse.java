package com.magnoliabay.membermerge.dto;

import java.time.Instant;
import java.util.UUID;

/** An incoming record waiting for identity review. Only its opt-out and death date were applied to the member. */
public record HeldRecordResponse(long id, UUID memberId, String memberKey, String reason, String payload,
		Instant receivedAt) {
}
