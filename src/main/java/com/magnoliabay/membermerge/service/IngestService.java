package com.magnoliabay.membermerge.service;

import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

import io.micrometer.core.instrument.MeterRegistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.magnoliabay.membermerge.repository.ClaimRepository;
import com.magnoliabay.membermerge.repository.IngestRepository;
import com.magnoliabay.membermerge.repository.MemberRepository;
import com.magnoliabay.membermerge.dto.Claim;
import com.magnoliabay.membermerge.dto.ClaimFeedRequest;
import com.magnoliabay.membermerge.dto.IngestResponse;
import com.magnoliabay.membermerge.dto.MemberPageRequest;
import com.magnoliabay.membermerge.dto.MemberRecord;
import com.magnoliabay.membermerge.entity.AuditEntity;
import com.magnoliabay.membermerge.entity.CareManagerEntity;
import com.magnoliabay.membermerge.entity.MemberEntity;
import com.magnoliabay.membermerge.enums.AuditAction;
import com.magnoliabay.membermerge.repository.AuditRepository;
import com.magnoliabay.membermerge.repository.CareManagerRepository;
import com.magnoliabay.membermerge.exception.BadRequestException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class IngestService {

	private static final Logger log = LoggerFactory.getLogger(IngestService.class);

	private final MemberRepository members;
	private final ClaimRepository claims;
	private final CareManagerRepository careManagers;
	private final IngestRepository ingest;
	private final AuditRepository audit;
	private final MeterRegistry metrics;
	private final JsonMapper json;
	private final boolean v2Enabled;
	private final LocalDate v1Cutoff;

	IngestService(MemberRepository members, ClaimRepository claims, CareManagerRepository careManagers,
			IngestRepository ingest, AuditRepository audit, MeterRegistry metrics, JsonMapper json,
			@Value("${app.v2-enabled:true}") boolean v2Enabled,
			@Value("${app.v1-cutoff:2026-12-21}") String v1Cutoff) {
		this.v1Cutoff = LocalDate.parse(v1Cutoff);
		this.v2Enabled = v2Enabled;
		this.members = members;
		this.claims = claims;
		this.careManagers = careManagers;
		this.ingest = ingest;
		this.audit = audit;
		this.metrics = metrics;
		this.json = json;
	}

	@Transactional
	public IngestResponse ingestMembers(String tenant, MemberPageRequest request) {
		LocalDate snapshot = snapshotDate(request.snapshotDate());
		List<JsonNode> data = requireData(request.data());
		ingest.lockTenant(tenant);
		int created = 0, updated = 0, unchanged = 0, rejected = 0, held = 0;
		for (JsonNode node : data) {
			String payload = canonical(node);
			String hash = sha256(payload);
			MemberRecord incoming;
			try {
				if (!v2Enabled && Normalizer.isV2(node)) {
					throw new IllegalArgumentException("v2 records are not enabled");
				}
				incoming = Normalizer.member(node, snapshot, hash);
			}
			catch (IllegalArgumentException | DateTimeParseException e) {
				reject(tenant, "MEMBER", e, payload, hash);
				rejected++;
				continue;
			}
			if (Normalizer.unreliableGaps(node)) {
				// The rest of the record still applies; this entry makes the ignored gap list visible.
				ingest.saveRejected(tenant, "MEMBER_GAPS", "gap list missing or unrecognised, stored gaps kept",
						payload, hash);
			}
			if (!Normalizer.isV2(node) && !snapshot.isBefore(v1Cutoff)) {
				// Accepted and merged as usual; the entry is for raising with the vendor.
				ingest.saveRejected(tenant, "MEMBER_V1_AFTER_CUTOFF", "accepted: v1 record after the v1 cutoff",
						payload, hash);
			}
			Optional<Long> newRawId = ingest.saveRaw(tenant, incoming.memberKey(), payload, hash,
					incoming.lastContactAt());
			Optional<MemberEntity> stored = members.findByTenantIdAndMemberKey(tenant, incoming.memberKey());
			if (stored.isEmpty()) {
				MemberEntity added = members
						.save(new MemberEntity(tenant, incoming, careManager(tenant, incoming.careManager())));
				audit.save(new AuditEntity(tenant, "ingest", AuditAction.MEMBER_CREATED, added.getId(), null));
				created++;
			}
			else if (MemberMerge.conflicts(stored.get().toRecord(), incoming)) {
				newRawId.ifPresent(rawId -> ingest.holdForReview(tenant, rawId, incoming.memberKey(),
						"SEX_OR_BIRTH_YEAR_CONFLICT"));
				MemberRecord current = stored.get().toRecord();
				MemberRecord restricted = MemberMerge.restrictions(current, incoming);
				stored.get().markHeldForReview();
				if (!restricted.equals(current)) {
					stored.get().apply(restricted, stored.get().getCareManager());
					audit.save(new AuditEntity(tenant, "ingest", AuditAction.MEMBER_RESTRICTED, stored.get().getId(),
							changedFields(current, restricted)));
				}
				held++;
			}
			else {
				MemberRecord current = stored.get().toRecord();
				MemberRecord merged = MemberMerge.merge(current, incoming);
				if (merged.equals(current)) {
					unchanged++;
				}
				else {
					// saved by JPA when the transaction commits
					stored.get().apply(merged, careManager(tenant, merged.careManager()));
					audit.save(new AuditEntity(tenant, "ingest", AuditAction.MEMBER_MERGED, stored.get().getId(),
							changedFields(current, merged)));
					updated++;
				}
			}
		}
		count("member", "created", created);
		count("member", "updated", updated);
		count("member", "unchanged", unchanged);
		count("member", "rejected", rejected);
		count("member", "held", held);
		members.recomputeOpenGaps(tenant);
		log.info("member ingest: received={} created={} updated={} unchanged={} rejected={} held={}", data.size(),
				created, updated, unchanged, rejected, held);
		return new IngestResponse(data.size(), created, updated, unchanged, rejected, held);
	}

	@Transactional
	public IngestResponse ingestClaims(String tenant, ClaimFeedRequest request) {
		List<JsonNode> data = requireData(request.data());
		ingest.lockTenant(tenant);
		int created = 0, unchanged = 0, rejected = 0;
		for (JsonNode node : data) {
			String payload = canonical(node);
			try {
				Claim claim = Normalizer.claim(node);
				if (claims.insertIfNew(tenant, claim.memberKey(), claim.code(), claim.serviceDate(),
						claim.receivedDate(), claim.note()) == 1) {
					created++;
				}
				else {
					unchanged++;
				}
			}
			catch (IllegalArgumentException | DateTimeParseException e) {
				reject(tenant, "CLAIM", e, payload, sha256(payload));
				rejected++;
			}
		}
		members.recomputeOpenGaps(tenant);
		count("claim", "created", created);
		count("claim", "unchanged", unchanged);
		count("claim", "rejected", rejected);
		log.info("claim ingest: received={} created={} unchanged={} rejected={}", data.size(), created, unchanged,
				rejected);
		return new IngestResponse(data.size(), created, 0, unchanged, rejected, 0);
	}

	private CareManagerEntity careManager(String tenant, String name) {
		if (name == null) {
			return null;
		}
		careManagers.insertIfNew(tenant, name);
		return careManagers.findByTenantIdAndName(tenant, name).orElseThrow();
	}

	private void count(String kind, String result, int records) {
		metrics.counter("ingest.records", "kind", kind, "result", result).increment(records);
	}

	/** Names only: values are member data and stay out of the audit trail. */
	private static String changedFields(MemberRecord before, MemberRecord after) {
		return Arrays.stream(MemberRecord.class.getRecordComponents()).map(RecordComponent::getName)
				.filter(name -> !name.equals("payloadHash"))
				.filter(name -> !Objects.equals(value(before, name), value(after, name)))
				.collect(Collectors.joining(","));
	}

	private static Object value(MemberRecord record, String component) {
		try {
			return MemberRecord.class.getMethod(component).invoke(record);
		}
		catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void reject(String tenant, String kind, Exception e, String payload, String hash) {
		String reason = e instanceof DateTimeParseException ? "invalid date" : e.getMessage();
		ingest.saveRejected(tenant, kind, reason, payload, hash);
	}

	private static List<JsonNode> requireData(List<JsonNode> data) {
		if (data == null) {
			throw new BadRequestException("body must have a data array");
		}
		return data;
	}

	private static LocalDate snapshotDate(String value) {
		try {
			if (value != null) {
				return LocalDate.parse(value);
			}
		}
		catch (DateTimeParseException e) {
			// reported below
		}
		throw new BadRequestException("snapshot_date must be a date (yyyy-MM-dd)");
	}

	/** Field order must not change the hash. */
	private String canonical(JsonNode node) {
		return node.isObject() ? json.writeValueAsString(json.treeToValue(node, TreeMap.class))
				: json.writeValueAsString(node);
	}

	private static String sha256(String text) {
		try {
			return HexFormat.of()
					.formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
