package com.magnoliabay.membermerge.dto;

import java.util.List;

/** A member's place on the worklist and why they are there. */
public record WorklistItemResponse(long rank, List<String> reasons, MemberResponse member) {
}
