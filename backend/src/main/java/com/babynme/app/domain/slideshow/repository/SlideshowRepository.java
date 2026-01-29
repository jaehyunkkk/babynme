package com.babynme.app.domain.slideshow.repository;

import com.babynme.app.domain.slideshow.entity.SlideshowEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SlideshowRepository extends JpaRepository<SlideshowEntity, UUID> {
    List<SlideshowEntity> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
    Optional<SlideshowEntity> findBySlideshowIdAndGroupId(UUID slideshowId, UUID groupId);
}
