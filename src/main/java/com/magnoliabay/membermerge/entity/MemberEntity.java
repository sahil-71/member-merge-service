package com.magnoliabay.membermerge.entity;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.magnoliabay.membermerge.dto.MemberRecord;
import com.magnoliabay.membermerge.enums.OutreachOutcome;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One merged member per (tenant, member_key). Column names follow Spring's snake_case naming. */
@Entity
@Table(name = "member")
public class MemberEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String tenantId;
	private String memberKey;
	private String firstName;
	private String lastName;
	private String sex;
	private Integer birthYear;
	private String preferredLanguage;
	private String phone;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "care_manager_id")
	private CareManagerEntity careManager;
	private String riskLevel;
	private List<String> reportedGaps = new ArrayList<>();
	/** Set by MemberRepository.recomputeOpenGaps, from the reported gaps and the claims. */
	private List<String> openGaps = new ArrayList<>();
	private OffsetDateTime lastContactAt;
	private String lastContactOutcome;
	private Boolean optedOut;
	/** Set only by a logged outcome. Ingest never changes it. */
	private boolean optedOutByOutreach;
	private LocalDate optOutAsOf;
	private LocalDate deceasedDate;
	private LocalDate snapshotDate;
	private String payloadHash;
	private OffsetDateTime updatedAt;
	private OffsetDateTime consentRecordedAt;
	private OffsetDateTime sourceUpdatedAt;
	private boolean heldForReview;

	protected MemberEntity() {
	}

	public MemberEntity(String tenantId, MemberRecord record, CareManagerEntity careManager) {
		this.tenantId = tenantId;
		this.memberKey = record.memberKey();
		apply(record, careManager);
	}

	public void apply(MemberRecord r, CareManagerEntity manager) {
		firstName = r.firstName();
		lastName = r.lastName();
		sex = r.sex();
		birthYear = r.birthYear();
		preferredLanguage = r.preferredLanguage();
		phone = r.phone();
		careManager = manager;
		riskLevel = r.riskLevel();
		reportedGaps = r.reportedGaps() == null ? new ArrayList<>() : new ArrayList<>(r.reportedGaps());
		lastContactAt = r.lastContactAt();
		lastContactOutcome = r.lastContactOutcome();
		optedOut = r.optedOut();
		optOutAsOf = r.optOutAsOf();
		deceasedDate = r.deceasedDate();
		snapshotDate = r.snapshotDate();
		payloadHash = r.payloadHash();
		consentRecordedAt = r.consentRecordedAt();
		sourceUpdatedAt = r.sourceUpdatedAt();
		updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
	}

	public MemberRecord toRecord() {
		return new MemberRecord(memberKey, firstName, lastName, sex, birthYear, preferredLanguage, phone,
				careManager == null ? null : careManager.getName(),
				riskLevel, List.copyOf(reportedGaps),
				lastContactAt == null ? null : lastContactAt.withOffsetSameInstant(ZoneOffset.UTC), lastContactOutcome,
				optedOut, optOutAsOf, deceasedDate, snapshotDate, payloadHash,
				consentRecordedAt == null ? null : consentRecordedAt.withOffsetSameInstant(ZoneOffset.UTC),
				sourceUpdatedAt == null ? null : sourceUpdatedAt.withOffsetSameInstant(ZoneOffset.UTC));
	}

	public void markHeldForReview() {
		heldForReview = true;
	}

	public boolean isHeldForReview() {
		return heldForReview;
	}

	public UUID getId() {
		return id;
	}

	public String getMemberKey() {
		return memberKey;
	}

	public String getFirstName() {
		return firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public String getSex() {
		return sex;
	}

	public Integer getBirthYear() {
		return birthYear;
	}

	public String getPreferredLanguage() {
		return preferredLanguage;
	}

	public String getPhone() {
		return phone;
	}

	public CareManagerEntity getCareManager() {
		return careManager;
	}

	public String getRiskLevel() {
		return riskLevel;
	}

	public List<String> getOpenGaps() {
		return openGaps;
	}

	public OffsetDateTime getLastContactAt() {
		return lastContactAt;
	}

	public String getLastContactOutcome() {
		return lastContactOutcome;
	}

	public boolean isOptedOutByOutreach() {
		return optedOutByOutreach;
	}

	public Boolean getOptedOut() {
		return optedOut;
	}

	public LocalDate getDeceasedDate() {
		return deceasedDate;
	}

	/** An outcome logged by a care manager or agent. */
	public void recordOutcome(OutreachOutcome outcome, OffsetDateTime occurredAt) {
		if (lastContactAt == null || occurredAt.isAfter(lastContactAt)) {
			lastContactAt = occurredAt;
			lastContactOutcome = outcome.value();
		}
		if (outcome == OutreachOutcome.OPTED_OUT) {
			optedOutByOutreach = true;
		}
		updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
	}
}
