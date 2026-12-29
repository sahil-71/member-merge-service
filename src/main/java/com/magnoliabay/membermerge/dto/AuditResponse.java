package com.magnoliabay.membermerge.dto;

import java.time.OffsetDateTime;

import com.magnoliabay.membermerge.enums.AuditAction;

public record AuditResponse(AuditAction action, String actor, String detail, OffsetDateTime at) {
}
