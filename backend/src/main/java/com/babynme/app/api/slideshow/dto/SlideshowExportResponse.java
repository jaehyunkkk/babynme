package com.babynme.app.api.slideshow.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SlideshowExportResponse(
    ExportData data
) {
    public record ExportData(
        UUID slideshowId,
        String downloadUrl,
        OffsetDateTime expiresAt,
        String mimeType,
        String fileName,
        Long fileSizeBytes
    ) {}
}
