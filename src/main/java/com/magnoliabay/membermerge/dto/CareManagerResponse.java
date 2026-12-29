package com.magnoliabay.membermerge.dto;

import java.util.UUID;

public record CareManagerResponse(UUID id, String name, long memberCount) {
}
