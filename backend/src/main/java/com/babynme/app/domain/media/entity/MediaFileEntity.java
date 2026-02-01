package com.babynme.app.domain.media.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "media_files", schema = "public")
@IdClass(MediaFileId.class)
@Getter @Setter
public class MediaFileEntity {
    @Id
    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

    @Id
    @Column(name = "variant", nullable = false)
    private String variant;

    @Column(name = "storage_url")
    private String storageUrl;

    @Column(name = "thumb_url")
    private String thumbUrl;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;
}
