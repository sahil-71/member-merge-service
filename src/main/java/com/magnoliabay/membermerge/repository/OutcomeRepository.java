package com.magnoliabay.membermerge.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.magnoliabay.membermerge.entity.OutcomeEntity;

public interface OutcomeRepository extends Repository<OutcomeEntity, UUID> {

	Optional<OutcomeEntity> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

	OutcomeEntity save(OutcomeEntity outcome);
}
