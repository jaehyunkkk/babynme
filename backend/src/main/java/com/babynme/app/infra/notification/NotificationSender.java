package com.babynme.app.infra.notification;

import java.util.UUID;

public interface NotificationSender {
    void sendToUser(UUID userId, NotificationMessage message);
}
