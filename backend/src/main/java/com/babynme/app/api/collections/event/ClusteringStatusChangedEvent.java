package com.babynme.app.api.collections.event;

import java.util.UUID;

public record ClusteringStatusChangedEvent(
        UUID groupId,
        String status
) {}
