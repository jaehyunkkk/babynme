package com.babynme.app.domain.media.repository;

import com.babynme.app.domain.media.entity.MediaFileEntity;
import com.babynme.app.domain.media.entity.MediaFileId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MediaFileRepository extends JpaRepository<MediaFileEntity, MediaFileId> {
    List<MediaFileEntity> findByMediaId(UUID mediaId);
    List<MediaFileEntity> findByMediaIdIn(java.util.Collection<UUID> mediaIds);
}
