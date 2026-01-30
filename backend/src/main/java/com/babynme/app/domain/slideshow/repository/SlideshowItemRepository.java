package com.babynme.app.domain.slideshow.repository;

import com.babynme.app.domain.slideshow.entity.SlideshowItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SlideshowItemRepository extends JpaRepository<SlideshowItemEntity, UUID> {
    List<SlideshowItemEntity> findBySlideshowIdOrderBySeqAsc(UUID slideshowId);
}
