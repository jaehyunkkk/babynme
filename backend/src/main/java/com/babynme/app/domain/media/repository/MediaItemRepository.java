package com.babynme.app.domain.media.repository;

import com.babynme.app.domain.media.entity.MediaItemEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MediaItemRepository extends JpaRepository<MediaItemEntity, UUID> {
    Optional<MediaItemEntity> findByMediaIdAndGroupIdAndDeletedAtIsNull(UUID mediaId, UUID groupId);

    @Query("""
        select m from MediaItemEntity m
        where m.groupId = :groupId
          and m.deletedAt is null
          and (cast(:startAt as timestamp) is null or m.takenAt >= :startAt)
          and (cast(:endAt as timestamp) is null or m.takenAt <= :endAt)
          and (
            cast(:cursorTakenAt as timestamp) is null
            or m.takenAt < :cursorTakenAt
            or (m.takenAt = :cursorTakenAt and m.mediaId < :cursorMediaId)
          )
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPage(
            @Param("groupId") UUID groupId,
            @Param("cursorTakenAt") OffsetDateTime cursorTakenAt,
            @Param("cursorMediaId") UUID cursorMediaId,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            Pageable pageable
    );
}
