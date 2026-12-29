package com.magnoliabay.membermerge.dto;

import java.time.LocalDate;

/** A cleaned claim from the claims feed. */
public record Claim(String memberKey, String code, LocalDate serviceDate, LocalDate receivedDate, String note) {
}
