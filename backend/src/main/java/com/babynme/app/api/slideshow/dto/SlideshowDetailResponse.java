package com.babynme.app.api.slideshow.dto;

import java.time.LocalDate;
import java.util.UUID;

public record SlideshowDetailResponse(
    String projectType,
    LocalDate startDate,
    LocalDate endDate,
    UUID keywordId,
    String keywordValue,
    String resultThumbUrl,
    String resultUrl,
    Integer mediaCount
) {}
