package com.magnoliabay.membermerge.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.magnoliabay.membermerge.dto.CareManagerResponse;
import com.magnoliabay.membermerge.entity.CareManagerEntity;

public interface CareManagerRepository extends Repository<CareManagerEntity, UUID> {

	Optional<CareManagerEntity> findByTenantIdAndName(String tenantId, String name);

	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO care_manager (tenant_id, name) VALUES (:tenant, :name) ON CONFLICT DO NOTHING""")
	void insertIfNew(@Param("tenant") String tenant, @Param("name") String name);

	@Query("""
			SELECT new com.magnoliabay.membermerge.dto.CareManagerResponse(c.id, c.name, count(m.id))
			FROM CareManagerEntity c LEFT JOIN MemberEntity m ON m.careManager = c
			WHERE c.tenantId = :tenant GROUP BY c.id, c.name ORDER BY c.name""")
	List<CareManagerResponse> summaries(@Param("tenant") String tenant);
}
