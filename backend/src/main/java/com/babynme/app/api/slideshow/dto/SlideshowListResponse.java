package com.babynme.app.api.slideshow.dto;

import java.util.UUID;

public record SlideshowListResponse(
    UUID slideshowId,
    UUID userId,
    String resultThumbUrl
) {}
