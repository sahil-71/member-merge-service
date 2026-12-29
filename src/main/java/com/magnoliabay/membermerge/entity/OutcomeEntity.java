package com.magnoliabay.membermerge.entity;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import com.magnoliabay.membermerge.enums.OutreachOutcome;

import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "outreach_outcome")
public class OutcomeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String tenantId;
	private UUID memberId;
	@Convert(converter = OutreachOutcomeConverter.class)
	private OutreachOutcome outcome;
	private OffsetDateTime occurredAt;
	private String idempotencyKey;
	private OffsetDateTime createdAt;

	protected OutcomeEntity() {
	}

	public OutcomeEntity(String tenantId, UUID memberId, OutreachOutcome outcome, OffsetDateTime occurredAt,
			String idempotencyKey) {
		this.tenantId = tenantId;
		this.memberId = memberId;
		this.outcome = outcome;
		this.occurredAt = occurredAt;
		this.idempotencyKey = idempotencyKey;
		this.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
	}

	public UUID getId() {
		return id;
	}

	public UUID getMemberId() {
		return memberId;
	}

	public OutreachOutcome getOutcome() {
		return outcome;
	}

	public OffsetDateTime getOccurredAt() {
		return occurredAt;
	}
}
