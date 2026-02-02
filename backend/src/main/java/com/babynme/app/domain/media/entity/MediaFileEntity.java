package com.babynme.app.domain.media.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "media_files", schema = "public")
@Getter @Setter
public class MediaFileEntity {
    @Id
    @UuidGenerator
    @Column(name = "media_file_id", nullable = false)
    private UUID mediaFileId;

    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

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
