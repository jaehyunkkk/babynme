package com.babynme.app.api.slideshow.event;

import java.util.UUID;

public record SlideshowStatusChangedEvent(
        UUID groupId,
        UUID slideshowId,
        String status
) {}
