package com.babynme.app.domain.idempotency.entity;

import java.io.Serializable;
import java.util.UUID;

public class IdempotencyRequestId implements Serializable {
    private UUID userId;
    private UUID groupId;
    private UUID idempotencyKey;

    public IdempotencyRequestId() {}

    public IdempotencyRequestId(UUID userId, UUID groupId, UUID idempotencyKey) {
        this.userId = userId;
        this.groupId = groupId;
        this.idempotencyKey = idempotencyKey;
    }
}
