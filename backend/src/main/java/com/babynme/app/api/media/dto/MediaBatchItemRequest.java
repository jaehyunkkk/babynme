package com.babynme.app.api.media.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.OffsetDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MediaBatchItemRequest(
        String mediaType,
        String caption,
        OffsetDateTime takenAt,
        MediaBatchFilesRequest files
) {}
