package com.magnoliabay.membermerge.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.magnoliabay.membermerge.dto.OutcomeRequest;
import com.magnoliabay.membermerge.dto.OutcomeResponse;
import com.magnoliabay.membermerge.entity.AuditEntity;
import com.magnoliabay.membermerge.entity.MemberEntity;
import com.magnoliabay.membermerge.entity.OutcomeEntity;
import com.magnoliabay.membermerge.enums.AuditAction;
import com.magnoliabay.membermerge.enums.OutreachOutcome;
import com.magnoliabay.membermerge.exception.BadRequestException;
import com.magnoliabay.membermerge.exception.ConflictException;
import com.magnoliabay.membermerge.exception.NotFoundException;
import com.magnoliabay.membermerge.repository.AuditRepository;
import com.magnoliabay.membermerge.repository.IngestRepository;
import com.magnoliabay.membermerge.repository.MemberRepository;
import com.magnoliabay.membermerge.repository.OutcomeRepository;

@Service
public class OutcomeService {

	private final MemberRepository members;
	private final OutcomeRepository outcomes;
	private final IngestRepository ingest;
	private final AuditRepository audit;

	OutcomeService(MemberRepository members, OutcomeRepository outcomes, IngestRepository ingest,
			AuditRepository audit) {
		this.members = members;
		this.outcomes = outcomes;
		this.ingest = ingest;
		this.audit = audit;
	}

	@Transactional
	public OutcomeResponse record(String tenant, UUID memberId, String idempotencyKey, OutcomeRequest request) {
		if (idempotencyKey.isBlank()) {
			throw new BadRequestException("Idempotency-Key must not be blank");
		}
		OutreachOutcome chosen = OutreachOutcome.from(request.outcome()).orElseThrow(() -> new BadRequestException(
				"outcome must be reached, voicemail, no_answer, wrong_number or opted_out"));
		// Same lock as ingest, so an ingest running now cannot overwrite this change, nor two retries both save.
		ingest.lockTenant(tenant);
		MemberEntity member = members.findByTenantIdAndId(tenant, memberId).orElseThrow(NotFoundException::new);
		var saved = outcomes.findByTenantIdAndIdempotencyKey(tenant, idempotencyKey);
		if (saved.isPresent()) {
			OutcomeEntity earlier = saved.get();
			if (!earlier.getMemberId().equals(memberId) || earlier.getOutcome() != chosen) {
				throw new ConflictException("Idempotency-Key was already used for a different outcome");
			}
			return response(earlier, true);
		}
		OffsetDateTime occurredAt = occurredAt(request.occurredAt());
		OutcomeEntity outcome = outcomes
				.save(new OutcomeEntity(tenant, memberId, chosen, occurredAt, idempotencyKey));
		member.recordOutcome(chosen, occurredAt);
		audit.save(new AuditEntity(tenant, "api", AuditAction.OUTCOME_RECORDED, memberId, chosen.value()));
		return response(outcome, false);
	}

	/** A future time is refused, because it would outrank every real contact that follows. */
	private static OffsetDateTime occurredAt(String value) {
		OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
		if (value == null) {
			return now;
		}
		OffsetDateTime parsed;
		try {
			parsed = OffsetDateTime.parse(value).withOffsetSameInstant(ZoneOffset.UTC);
		}
		catch (DateTimeParseException e) {
			throw new BadRequestException("occurredAt must be ISO-8601 with an offset, e.g. 2026-12-29T10:00:00Z");
		}
		if (parsed.isAfter(now.plusMinutes(5))) {
			throw new BadRequestException("occurredAt cannot be in the future");
		}
		return parsed;
	}

	private static OutcomeResponse response(OutcomeEntity o, boolean duplicate) {
		return new OutcomeResponse(o.getId(), o.getMemberId(), o.getOutcome(), o.getOccurredAt(), duplicate);
	}
}
