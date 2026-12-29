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
}
