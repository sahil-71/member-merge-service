package com.magnoliabay.membermerge.dto;

/** Counts for one ACO. No member data. */
public record StatusResponse(long members, long contactable, long optedOut, long deceased, long claims,
		long claimsWithoutMember, long rejectedRecords, long heldForReview, long outcomesLogged) {
}
