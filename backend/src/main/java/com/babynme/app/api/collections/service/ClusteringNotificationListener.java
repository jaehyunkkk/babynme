package com.babynme.app.api.collections.service;

import com.babynme.app.api.collections.event.ClusteringStatusChangedEvent;
import com.babynme.app.domain.device.entity.UserDeviceEntity;
import com.babynme.app.domain.device.repository.UserDeviceRepository;
import com.babynme.app.domain.group.entity.GroupMemberEntity;
import com.babynme.app.domain.group.repository.GroupMemberRepository;
import com.babynme.app.infra.notification.NotificationMessage;
import com.babynme.app.infra.notification.NotificationSender;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class ClusteringNotificationListener {
    private static final Logger log = LoggerFactory.getLogger(ClusteringNotificationListener.class);

    private final GroupMemberRepository groupMemberRepository;
    private final UserDeviceRepository userDeviceRepository;
    private final NotificationSender notificationSender;

    public ClusteringNotificationListener(GroupMemberRepository groupMemberRepository,
                                          UserDeviceRepository userDeviceRepository,
                                          NotificationSender notificationSender) {
        this.groupMemberRepository = groupMemberRepository;
        this.userDeviceRepository = userDeviceRepository;
        this.notificationSender = notificationSender;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleClusteringStatusChanged(ClusteringStatusChangedEvent event) {
        Set<UUID> userIds = groupMemberRepository.findAllByGroupIdWithUser(event.groupId())
                .stream()
                .map(GroupMemberEntity::getUser)
                .map(u -> u.getUserId())
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return;
        }

        List<UserDeviceEntity> devices = userDeviceRepository.findByUserIdInAndIsEnabledTrue(userIds);
        List<String> tokens = devices.stream()
                .map(UserDeviceEntity::getFcmToken)
                .filter(t -> t != null && !t.isBlank())
                .distinct()
                .toList();
        if (tokens.isEmpty()) {
            return;
        }

        String type = event.status();
        String title;
        String message;
        if ("CLUSTERING_COMPLETED".equalsIgnoreCase(type)) {
            title = "우리 아기 새 사진 도착!";
            message = "오늘 찍은 따끈따끈한 사진들이 앨범에 올라왔어요.";
        } else {
            title = "새 사진 정리에 실패했어요";
            message = "잠시 후 다시 시도해 주세요.";
        }

        NotificationMessage payload = new NotificationMessage(
                null,
                null,
                Map.of(
                        "type", type,
                        "title", title,
                        "message", message
                )
        );

        try {
            notificationSender.sendToTokens(tokens, payload);
        } catch (Exception e) {
            log.warn("Failed to send clustering notification", e);
        }
    }
}
