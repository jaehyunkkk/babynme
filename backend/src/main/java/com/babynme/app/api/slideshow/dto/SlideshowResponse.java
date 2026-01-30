package com.babynme.app.api.slideshow.dto;

import java.util.UUID;

public record SlideshowResponse(
    UUID slideshowId,
    String status
) {}
