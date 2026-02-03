package com.babynme.app.api.media.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MediaDetailResponse(
        UUID mediaId,
        UUID groupId,
        MediaUserSummary uploadedBy,
        String mediaType,
        String storageUrl,
        String thumbUrl,
        String frontStorageUrl,
        String frontThumbUrl,
        OffsetDateTime takenAt,
        String cameraFacing,
        Short orientation,
        Integer durationMs,
        String caption,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
