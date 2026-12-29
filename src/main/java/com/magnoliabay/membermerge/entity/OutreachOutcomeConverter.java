package com.magnoliabay.membermerge.entity;

import com.magnoliabay.membermerge.enums.OutreachOutcome;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Stores the lower-case value rather than the constant name. */
@Converter
public class OutreachOutcomeConverter implements AttributeConverter<OutreachOutcome, String> {

	@Override
	public String convertToDatabaseColumn(OutreachOutcome outcome) {
		return outcome == null ? null : outcome.value();
	}

	@Override
	public OutreachOutcome convertToEntityAttribute(String value) {
		return value == null ? null : OutreachOutcome.from(value).orElseThrow();
	}
}
