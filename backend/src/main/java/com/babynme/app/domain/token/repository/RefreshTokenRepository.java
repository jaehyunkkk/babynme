package com.babynme.app.domain.token.repository;

import com.babynme.app.domain.token.entity.RefreshTokenEntity;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {

    Optional<RefreshTokenEntity> findByRefreshTokenAndRevokedAtIsNullAndExpiresAtAfter(
            String refreshToken,
            OffsetDateTime now
    );

    @Modifying
    @Query("""
        update RefreshTokenEntity t
           set t.revokedAt = :now
         where t.refreshToken = :token
           and t.revokedAt is null
    """)
    int revokeByToken(@Param("token") String token, @Param("now") OffsetDateTime now);

    @Modifying
    @Query("""
        update RefreshTokenEntity t
           set t.revokedAt = :now
         where t.user.userId = :userId
           and t.deviceId = :deviceId
           and t.revokedAt is null
    """)
    int revokeByUserIdAndDeviceId(@Param("userId") UUID userId,
                                  @Param("deviceId") String deviceId,
                                  @Param("now") OffsetDateTime now);

    @Modifying
    @Query("""
        update RefreshTokenEntity t
           set t.revokedAt = :now
         where t.user.userId = :userId
           and t.revokedAt is null
    """)
    int revokeAllByUserId(@Param("userId") UUID userId, @Param("now") OffsetDateTime now);
}
