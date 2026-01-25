package com.babynme.app.domain.token.entity;

import com.babynme.app.domain.user.entity.UserEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="user_refresh_tokens", schema="public",
        indexes = {
                @Index(name="idx_user_refresh_tokens_user_id", columnList="user_id"),
                @Index(name="idx_user_refresh_tokens_refresh_token", columnList="refresh_token"),
                @Index(name="idx_user_refresh_tokens_user_device", columnList="user_id, device_id")
        })
@Getter @Setter
public class RefreshTokenEntity {

    @Id
    @Column(name="token_id", nullable=false)
    private UUID tokenId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="user_id", nullable=false)
    private UserEntity user;

    @Column(name="refresh_token", nullable=false, unique = true, columnDefinition="text")
    private String refreshToken;

    @Column(name="device_id")
    private String deviceId;

    @Column(name="expires_at", nullable=false)
    private OffsetDateTime expiresAt;

    @Column(name="revoked_at")
    private OffsetDateTime revokedAt;

    @Column(name="created_at", nullable=false)
    private OffsetDateTime createdAt;

    public boolean isValidNow() {
        return revokedAt == null && OffsetDateTime.now().isBefore(expiresAt);
    }
}
