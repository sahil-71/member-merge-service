package com.magnoliabay.membermerge.entity;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import com.magnoliabay.membermerge.enums.AuditAction;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Append-only. Holds opaque ids and field names, never member data. */
@Entity
@Table(name = "audit_log")
public class AuditEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String tenantId;
	private String actor;

	@Enumerated(EnumType.STRING)
	private AuditAction action;

	private String target;
	private String detail;
	private OffsetDateTime at;

	protected AuditEntity() {
	}

	public AuditEntity(String tenantId, String actor, AuditAction action, UUID memberId, String detail) {
		this.tenantId = tenantId;
		this.actor = actor;
		this.action = action;
		this.target = memberId.toString();
		this.detail = detail;
		this.at = OffsetDateTime.now(ZoneOffset.UTC);
	}

	public String getActor() {
		return actor;
	}

	public AuditAction getAction() {
		return action;
	}

	public String getDetail() {
		return detail;
	}

	public OffsetDateTime getAt() {
		return at;
	}
}
