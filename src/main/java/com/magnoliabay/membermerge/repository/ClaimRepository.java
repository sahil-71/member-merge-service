package com.magnoliabay.membermerge.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.magnoliabay.membermerge.entity.ClaimEntity;

public interface ClaimRepository extends Repository<ClaimEntity, Long> {

	/** Returns 0 if this claim was already stored. */
	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO claim (tenant_id, member_key, code, service_date, received_date, note)
			VALUES (:tenant, :memberKey, :code, :serviceDate, :receivedDate, :note) ON CONFLICT DO NOTHING""")
	int insertIfNew(@Param("tenant") String tenant, @Param("memberKey") String memberKey, @Param("code") String code,
			@Param("serviceDate") LocalDate serviceDate, @Param("receivedDate") LocalDate receivedDate,
			@Param("note") String note);
}
