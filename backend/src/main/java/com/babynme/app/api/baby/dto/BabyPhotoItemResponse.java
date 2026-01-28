package com.babynme.app.api.baby.dto;

import com.babynme.app.api.media.dto.MediaUserSummary;
import java.time.OffsetDateTime;
import java.util.UUID;

public record BabyPhotoItemResponse(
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
    String orientation,
    String caption,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {}
