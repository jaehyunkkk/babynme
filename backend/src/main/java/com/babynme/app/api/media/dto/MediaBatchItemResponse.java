package com.babynme.app.api.media.dto;

import java.util.UUID;

public record MediaBatchItemResponse(String clientMediaKey,
                                     String status,
                                     UUID mediaId,
                                     String coverThumbUrl,
                                     MediaBatchFilesResponse files) {}
