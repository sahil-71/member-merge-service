package com.magnoliabay.membermerge.dto;

import java.util.List;

public record MemberPageResponse(int page, int size, long totalElements, List<MemberResponse> members) {
}
