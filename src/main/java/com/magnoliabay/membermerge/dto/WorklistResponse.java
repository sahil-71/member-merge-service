package com.magnoliabay.membermerge.dto;

import java.util.List;

public record WorklistResponse(int page, int size, long totalElements, List<WorklistItemResponse> items) {
}
