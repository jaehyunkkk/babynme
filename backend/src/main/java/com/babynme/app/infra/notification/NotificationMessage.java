package com.babynme.app.infra.notification;

import java.util.Map;

public record NotificationMessage(String title, String body, Map<String, String> data) {}
