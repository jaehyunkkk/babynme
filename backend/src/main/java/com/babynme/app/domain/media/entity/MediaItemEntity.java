package com.babynme.app.domain.media.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "media_items", schema = "public")
@Getter @Setter
public class MediaItemEntity {
    @Id
    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "media_type")
    private String mediaType;

    @Column(name = "storage_url")
    private String storageUrl;

    @Column(name = "thumb_url")
    private String thumbUrl;

    @Column(name = "caption")
    private String caption;

    @Column(name = "taken_at")
    private OffsetDateTime takenAt;

    @Column(name = "camera_facing")
    private String cameraFacing;

    @Column(name = "orientation")
    private Short orientation;

    @Column(name = "duration_ms")
    private Integer durationMs;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;
}
