package com.babynme.app.api.slideshow.dto;

import java.util.UUID;

public record SlideshowDetailResponse(
    Integer mediaCount,
    String resultUrl,
    String resultThumbUrl
) {}
