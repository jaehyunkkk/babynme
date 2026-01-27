package com.babynme.app.domain.idempotency.repository;

import com.babynme.app.domain.idempotency.entity.IdempotencyRequestEntity;
import com.babynme.app.domain.idempotency.entity.IdempotencyRequestId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRequestRepository extends JpaRepository<IdempotencyRequestEntity, IdempotencyRequestId> {
    Optional<IdempotencyRequestEntity> findByUserIdAndGroupIdAndIdempotencyKey(UUID userId, UUID groupId, UUID idempotencyKey);
}
