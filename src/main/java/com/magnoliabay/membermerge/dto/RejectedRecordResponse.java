package com.magnoliabay.membermerge.dto;

import java.time.Instant;

/** A record that could not be ingested. Fix the payload and send it again; ingest is safe to replay. */
public record RejectedRecordResponse(long id, String kind, String reason, String payload, Instant receivedAt) {
}
