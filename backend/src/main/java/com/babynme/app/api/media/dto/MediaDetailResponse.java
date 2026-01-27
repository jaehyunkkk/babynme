package com.babynme.app.api.media.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MediaDetailResponse(
        UUID mediaId,
        String mediaType,
        String caption,
        OffsetDateTime takenAt,
        String storageUrl,
        String thumbUrl,
        MediaUserSummary uploadedBy
) {}
