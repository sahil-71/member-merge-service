package com.magnoliabay.membermerge.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.magnoliabay.membermerge.dto.Claim;
import com.magnoliabay.membermerge.dto.MemberRecord;

import tools.jackson.databind.JsonNode;

/** Turns messy source values into clean ones. Throws IllegalArgumentException for unusable records. */
final class Normalizer {

	static final Set<String> MEASURES = Set.of("BCS-E", "CBP");

	private Normalizer() {
	}

	/** Blank means nothing recorded. An unrecognised value is treated as opted out, the safe direction. */
	static Boolean optOut(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		return !Set.of("false", "0", "no", "n").contains(raw.trim().toLowerCase(Locale.ROOT));
	}

	static OffsetDateTime utc(String raw) {
		return raw == null ? null : OffsetDateTime.parse(raw).withOffsetSameInstant(ZoneOffset.UTC);
	}

	static String text(JsonNode node, String field) {
		JsonNode value = node.get(field);
		if (value == null || value.isNull()) {
			return null;
		}
		String text = value.asString().trim();
		return text.isEmpty() ? null : text;
	}

	static String required(JsonNode node, String field) {
		String value = text(node, field);
		if (value == null) {
			throw new IllegalArgumentException("missing " + field);
		}
		return value;
	}

	static LocalDate date(String raw) {
		return raw == null ? null : LocalDate.parse(raw);
	}

	static Claim claim(JsonNode node) {
		String note = text(node, "note");
		return new Claim(required(node, "member_key"), required(node, "code").toUpperCase(Locale.ROOT),
				date(required(node, "service_date")), date(text(node, "received_date")), note == null ? "" : note);
	}

	static MemberRecord member(JsonNode node, LocalDate snapshotDate, String payloadHash) {
		List<String> gaps = node.path("open_gaps").valueStream()
				.map(gap -> gap.asString().trim().toUpperCase(Locale.ROOT))
				.filter(MEASURES::contains).distinct().sorted().toList();
		String birthYear = text(node, "birth_year");
		Boolean optedOut = optOut(text(node, "outreach_opt_out"));
		return new MemberRecord(required(node, "member_key"), text(node, "first_name"), text(node, "last_name"),
				text(node, "sex"), birthYear == null ? null : Integer.valueOf(birthYear),
				text(node, "preferred_language"), text(node, "phone"), text(node, "care_manager"),
				text(node, "risk_level"), gaps, utc(text(node, "last_contact_at")),
				text(node, "last_contact_outcome"), optedOut, optedOut == null ? null : snapshotDate,
				date(text(node, "deceased_date")), snapshotDate, payloadHash);
	}
}
