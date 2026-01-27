package com.babynme.app.api.media.dto;

import java.util.UUID;

public record MediaBatchItemResponse(UUID mediaId, String status, MediaBatchFilesResponse files, String coverThumbUrl) {}
