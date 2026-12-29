package com.magnoliabay.membermerge.enums;

import java.util.Arrays;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonValue;

/** What happened on an outreach attempt. value() is the text used in the API, the export and the database. */
public enum OutreachOutcome {

	REACHED("reached"),
	VOICEMAIL("voicemail"),
	NO_ANSWER("no_answer"),
	WRONG_NUMBER("wrong_number"),
	OPTED_OUT("opted_out");

	private final String value;

	OutreachOutcome(String value) {
		this.value = value;
	}

	@JsonValue
	public String value() {
		return value;
	}

	public static Optional<OutreachOutcome> from(String value) {
		return Arrays.stream(values()).filter(o -> o.value.equals(value)).findFirst();
	}
}
