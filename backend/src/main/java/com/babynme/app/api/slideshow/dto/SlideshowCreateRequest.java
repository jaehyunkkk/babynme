package com.babynme.app.api.slideshow.dto;

import java.time.LocalDate;
import java.util.UUID;

public record SlideshowCreateRequest(
    String projectType,
    LocalDate startDate,
    LocalDate endDate,
    UUID keywordId
) {}
