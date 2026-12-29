package com.magnoliabay.membermerge.repository;

import java.util.List;

import org.springframework.data.repository.Repository;

import com.magnoliabay.membermerge.entity.AuditEntity;

public interface AuditRepository extends Repository<AuditEntity, Long> {

	AuditEntity save(AuditEntity entry);

	List<AuditEntity> findByTenantIdAndTargetOrderById(String tenantId, String target);
}
