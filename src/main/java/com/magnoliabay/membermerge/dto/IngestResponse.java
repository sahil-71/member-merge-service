package com.magnoliabay.membermerge.dto;

/** Counts only: responses and logs carry no member data. */
public record IngestResponse(int received, int created, int updated, int unchanged, int rejected, int heldForReview) {
}
