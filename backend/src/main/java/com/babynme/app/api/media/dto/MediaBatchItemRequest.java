package com.babynme.app.api.media.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.OffsetDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MediaBatchItemRequest(
        String clientMediaKey,
        String mediaType,
        String caption,
        OffsetDateTime takenAt,
        String cameraFacing,
        Short orientation,
        MediaBatchFilesRequest files
) {}
