package com.magnoliabay.membermerge.entity;

import java.time.OffsetDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The record exactly as received, kept for lineage. */
@Entity
@Table(name = "raw_source_record")
public class RawSourceRecordEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String tenantId;
	private String feed;
	private String memberKey;

	@JdbcTypeCode(SqlTypes.JSON)
	private String payload;

	private String payloadHash;
	private OffsetDateTime eventTime;

	protected RawSourceRecordEntity() {
	}
}
