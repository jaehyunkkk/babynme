package com.babynme.app.api.slideshow.service;

import com.babynme.app.api.slideshow.event.SlideshowStatusChangedEvent;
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
public class SlideshowNotificationListener {
    private static final Logger log = LoggerFactory.getLogger(SlideshowNotificationListener.class);

    private final GroupMemberRepository groupMemberRepository;
    private final UserDeviceRepository userDeviceRepository;
    private final NotificationSender notificationSender;

    public SlideshowNotificationListener(GroupMemberRepository groupMemberRepository,
                                         UserDeviceRepository userDeviceRepository,
                                         NotificationSender notificationSender) {
        this.groupMemberRepository = groupMemberRepository;
        this.userDeviceRepository = userDeviceRepository;
        this.notificationSender = notificationSender;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleSlideshowStatusChanged(SlideshowStatusChangedEvent event) {
        log.info("SlideshowStatusChangedEvent received. groupId={}, slideshowId={}, status={}",
                event.groupId(), event.slideshowId(), event.status());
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

        String status = event.status();
        String type;
        String title;
        String message;
        if ("COMPLETED".equalsIgnoreCase(status)) {
            type = "SLIDESHOW_COMPLETED";
            title = "추억 영상 완성!";
            message = "지난 소중한 순간들을 영상으로 담았습니다.";
        } else {
            type = "SLIDESHOW_FAILED";
            title = "슬라이드쇼 제작에 실패했어요";
            message = "잠시 후 다시 시도해 주세요.";
        }

        NotificationMessage payload = new NotificationMessage(
                null,
                null,
                Map.of(
                        "type", type,
                        "title", title,
                        "message", message,
                        "slideshowId", event.slideshowId().toString()
                )
        );

        try {
            notificationSender.sendToTokens(tokens, payload);
        } catch (Exception e) {
            log.warn("Failed to send slideshow notification", e);
        }
    }
}
