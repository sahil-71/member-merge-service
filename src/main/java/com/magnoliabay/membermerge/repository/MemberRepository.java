package com.magnoliabay.membermerge.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.magnoliabay.membermerge.entity.MemberEntity;

/** Merged members. Every query must be scoped by tenant. */
public interface MemberRepository extends JpaRepository<MemberEntity, UUID> {

	@EntityGraph(attributePaths = "careManager")
	Optional<MemberEntity> findByTenantIdAndMemberKey(String tenantId, String memberKey);

	@EntityGraph(attributePaths = "careManager")
	Optional<MemberEntity> findByTenantIdAndId(String tenantId, UUID id);

	@EntityGraph(attributePaths = "careManager")
	Page<MemberEntity> findByTenantId(String tenantId, Pageable pageable);

	@EntityGraph(attributePaths = "careManager")
	Page<MemberEntity> findByTenantIdAndCareManagerId(String tenantId, UUID careManagerId, Pageable pageable);

	/** Recomputed from source facts, so it is safe to repeat and works whichever file arrived first. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = """
			UPDATE member m SET open_gaps = g.open_gaps, updated_at = now()
			FROM (SELECT id, ARRAY(SELECT gap FROM unnest(reported_gaps) AS gap WHERE NOT EXISTS (
			          SELECT 1 FROM claim c WHERE c.tenant_id = x.tenant_id AND c.member_key = x.member_key
			            AND c.code = gap AND c.note = 'closes_gap'
			            AND c.service_date BETWEEN DATE '2026-01-01' AND DATE '2026-12-31')
			          ORDER BY gap) AS open_gaps
			      FROM member x WHERE x.tenant_id = :tenant) g
			WHERE m.id = g.id AND m.open_gaps IS DISTINCT FROM g.open_gaps""")
	void recomputeOpenGaps(@Param("tenant") String tenant);

	/**
	 * Members who may be contacted, most urgent first. The filter must match Contactability and the order must match
	 * the reasons given by WorklistService. A null careManagerId means all care managers.
	 */
	@Query(nativeQuery = true, value = "SELECT * " + WORKLIST_FILTER + """
			ORDER BY CASE risk_level WHEN 'Very High' THEN 0 WHEN 'High' THEN 1 WHEN 'Moderate' THEN 2
			             WHEN 'Low' THEN 3 ELSE 4 END,
			         COALESCE(last_contact_outcome, '') = 'wrong_number',
			         cardinality(open_gaps) DESC,
			         last_contact_at ASC NULLS FIRST,
			         id""", countQuery = "SELECT count(*) " + WORKLIST_FILTER)
	Page<MemberEntity> worklist(@Param("tenant") String tenant, @Param("careManagerId") UUID careManagerId,
			Pageable pageable);

	String WORKLIST_FILTER = """
			FROM member
			WHERE tenant_id = :tenant AND deceased_date IS NULL AND opted_out IS NOT TRUE AND NOT opted_out_by_outreach
			  AND cardinality(open_gaps) > 0
			  AND (cast(cast(:careManagerId AS text) AS uuid) IS NULL
			       OR care_manager_id = cast(cast(:careManagerId AS text) AS uuid))
			""";

	@Query(nativeQuery = true, value = """
			SELECT
			  (SELECT count(*) FROM member WHERE tenant_id = :tenant) AS "members",
			  (SELECT count(*) FROM member WHERE tenant_id = :tenant AND deceased_date IS NULL
			      AND opted_out IS NOT TRUE AND NOT opted_out_by_outreach
			      AND cardinality(open_gaps) > 0) AS "contactable",
			  (SELECT count(*) FROM member WHERE tenant_id = :tenant
			      AND (opted_out IS TRUE OR opted_out_by_outreach)) AS "optedOut",
			  (SELECT count(*) FROM member WHERE tenant_id = :tenant AND deceased_date IS NOT NULL) AS "deceased",
			  (SELECT count(*) FROM claim WHERE tenant_id = :tenant) AS "claims",
			  (SELECT count(*) FROM claim c WHERE c.tenant_id = :tenant AND NOT EXISTS (
			      SELECT 1 FROM member m WHERE m.tenant_id = c.tenant_id AND m.member_key = c.member_key))
			      AS "claimsWithoutMember",
			  (SELECT count(*) FROM rejected_record WHERE tenant_id = :tenant) AS "rejectedRecords",
			  (SELECT count(*) FROM review_queue WHERE tenant_id = :tenant AND status = 'OPEN') AS "heldForReview",
			  (SELECT count(*) FROM outreach_outcome WHERE tenant_id = :tenant) AS "outcomesLogged"
			""")
	StatusCounts statusCounts(@Param("tenant") String tenant);

	interface StatusCounts {
		long getMembers();

		long getContactable();

		long getOptedOut();

		long getDeceased();

		long getClaims();

		long getClaimsWithoutMember();

		long getRejectedRecords();

		long getHeldForReview();

		long getOutcomesLogged();
	}
}
