package com.babynme.app.domain.media.entity;

import java.io.Serializable;
import java.util.UUID;

public class MediaFileId implements Serializable {
    private UUID mediaId;
    private String variant;

    public MediaFileId() {}

    public MediaFileId(UUID mediaId, String variant) {
        this.mediaId = mediaId;
        this.variant = variant;
    }
}
