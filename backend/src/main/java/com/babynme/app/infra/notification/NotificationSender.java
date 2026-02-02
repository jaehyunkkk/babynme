package com.babynme.app.infra.notification;

import java.util.Collection;

public interface NotificationSender {
    void sendToTokens(Collection<String> tokens, NotificationMessage message);
}
