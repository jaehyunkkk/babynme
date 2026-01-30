package com.babynme.app.api.media.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MediaAlbumItemResponse(
        UUID mediaId,
        UUID groupId,
        MediaUserSummary uploadedBy,
        String mediaType,
        String thumbUrl,
        String storageUrl,
        String subThumbUrl,
        String subStorageUrl,
        OffsetDateTime takenAt,
        String cameraFacing,
        Short orientation,
        String caption,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
