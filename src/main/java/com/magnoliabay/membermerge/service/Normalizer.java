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

	static boolean isV2(JsonNode node) {
		return "2".equals(text(node, "schemaVersion"));
	}

	/** v1 records have no schemaVersion. v2 renames and nests the fields (see schema_v2_mapping.md). */
	static MemberRecord member(JsonNode node, LocalDate snapshotDate, String payloadHash) {
		String version = text(node, "schemaVersion");
		if (version == null) {
			return v1(node, snapshotDate, payloadHash);
		}
		if (isV2(node)) {
			return v2(node, snapshotDate, payloadHash);
		}
		throw new IllegalArgumentException("unsupported schemaVersion");
	}

	private static MemberRecord v1(JsonNode node, LocalDate snapshotDate, String payloadHash) {
		Boolean optedOut = optOut(text(node, "outreach_opt_out"));
		return new MemberRecord(required(node, "member_key"), text(node, "first_name"), text(node, "last_name"),
				text(node, "sex"), year(text(node, "birth_year")), text(node, "preferred_language"),
				text(node, "phone"), text(node, "care_manager"), text(node, "risk_level"), gaps(node.path("open_gaps")),
				utc(text(node, "last_contact_at")), text(node, "last_contact_outcome"), optedOut,
				optedOut == null ? null : snapshotDate, date(text(node, "deceased_date")), snapshotDate, payloadHash,
				null, utc(text(node, "updated_at")));
	}

	private static MemberRecord v2(JsonNode node, LocalDate snapshotDate, String payloadHash) {
		JsonNode name = node.path("name");
		JsonNode lastContact = node.path("lastContact");
		String outreach = text(node.path("consent"), "outreach");
		OffsetDateTime recordedAt = utc(text(node.path("consent"), "recordedAt"));
		// Anything but "granted" is an opt-out. An undated grant is ignored, so it cannot reopen contact.
		Boolean optedOut = outreach == null ? null : !outreach.equalsIgnoreCase("granted");
		if (Boolean.FALSE.equals(optedOut) && recordedAt == null) {
			optedOut = null;
		}
		if (optedOut == null) {
			recordedAt = null;
		}
		else if (recordedAt == null) {
			recordedAt = snapshotDate.atStartOfDay().atOffset(ZoneOffset.UTC);
		}
		return new MemberRecord(required(node, "memberId"), text(name, "given"), text(name, "family"),
				text(node, "sex"), year(text(node, "birthYear")), text(node, "language"),
				text(node.path("contact"), "phone"), text(node, "assignedCareManager"), text(node, "riskTier"),
				v2Gaps(node.path("gaps")), utc(text(lastContact, "at")), text(lastContact, "outcome"), optedOut,
				recordedAt == null ? null : recordedAt.toLocalDate(), date(text(node, "deathDate")), snapshotDate,
				payloadHash, recordedAt, utc(text(node, "sourceUpdatedAt")));
	}

	/** A code we do not know may be a rename, so the whole list is treated as not stated. */
	private static List<String> v2Gaps(JsonNode gaps) {
		return hasUnknownCode(gaps) ? null : gaps(gaps);
	}

	/** True when a v2 record does not give a gap list that can be relied on. */
	static boolean unreliableGaps(JsonNode node) {
		return isV2(node) && (!node.path("gaps").isArray() || hasUnknownCode(node.path("gaps")));
	}

	private static boolean hasUnknownCode(JsonNode gaps) {
		return gaps.valueStream().anyMatch(gap -> !MEASURES.contains(gap.asString().trim().toUpperCase(Locale.ROOT)));
	}

	private static Integer year(String raw) {
		return raw == null ? null : Integer.valueOf(raw);
	}

	private static List<String> gaps(JsonNode gaps) {
		// A missing list means "not stated", which keeps the stored gaps. An empty list means none are open.
		if (!gaps.isArray()) {
			return null;
		}
		return gaps.valueStream().map(gap -> gap.asString().trim().toUpperCase(Locale.ROOT)).filter(MEASURES::contains)
				.distinct().sorted().toList();
	}
}
