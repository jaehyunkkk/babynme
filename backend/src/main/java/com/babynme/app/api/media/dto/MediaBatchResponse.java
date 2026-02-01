package com.babynme.app.api.media.dto;

import java.util.List;

public record MediaBatchResponse(int total,
                                 int successCount,
                                 int failCount,
                                 List<MediaBatchItemResponse> results) {}
