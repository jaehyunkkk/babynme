package com.babynme.app.domain.device.repository;

import com.babynme.app.domain.device.entity.UserDeviceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface UserDeviceRepository extends JpaRepository<UserDeviceEntity, UUID> {
    List<UserDeviceEntity> findByUserIdInAndIsEnabledTrue(Collection<UUID> userIds);

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO user_devices (
              device_id, user_id, fcm_token, platform, is_enabled, last_seen_at, updated_at
            ) VALUES (
              :deviceId, :userId, :fcmToken, :platform, true, now(), now()
            )
            ON CONFLICT (device_id)
            DO UPDATE SET
              user_id = EXCLUDED.user_id,
              fcm_token = EXCLUDED.fcm_token,
              platform = EXCLUDED.platform,
              is_enabled = true,
              last_seen_at = now(),
              updated_at = now()
            """, nativeQuery = true)
    int upsertFcmToken(@Param("deviceId") UUID deviceId,
                       @Param("userId") UUID userId,
                       @Param("platform") String platform,
                       @Param("fcmToken") String fcmToken);

    @Modifying
    @Transactional
    @Query(value = """
            UPDATE user_devices
            SET is_enabled = false,
                updated_at = now()
            WHERE device_id = :deviceId
              AND user_id = :userId
            """, nativeQuery = true)
    int disableDevice(@Param("deviceId") UUID deviceId,
                      @Param("userId") UUID userId);
}
