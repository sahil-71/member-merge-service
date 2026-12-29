package com.magnoliabay.membermerge.enums;

import java.util.Arrays;
import java.util.Optional;

/** Declared most urgent first. MemberRepository.worklist sorts in this order. */
public enum RiskLevel {

	VERY_HIGH("Very High"),
	HIGH("High"),
	MODERATE("Moderate"),
	LOW("Low");

	private final String value;

	RiskLevel(String value) {
		this.value = value;
	}

	public String value() {
		return value;
	}

	public static Optional<RiskLevel> from(String value) {
		return Arrays.stream(values()).filter(r -> r.value.equals(value)).findFirst();
	}
}
