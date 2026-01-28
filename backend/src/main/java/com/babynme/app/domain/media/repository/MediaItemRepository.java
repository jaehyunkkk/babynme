package com.babynme.app.domain.media.repository;

import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.baby.entity.BabyMediaEntity;
import com.babynme.app.domain.keyword.entity.MediaKeywordEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;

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

    @Query("""
        select distinct m from MediaItemEntity m
        join MediaKeywordEntity mk on mk.mediaId = m.mediaId
        where m.groupId = :groupId
          and m.deletedAt is null
          and mk.keywordId in :keywordIds
          and (
            :cursorTakenAt is null
            or m.takenAt < :cursorTakenAt
            or (m.takenAt = :cursorTakenAt and m.mediaId < :cursorMediaId)
          )
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByKeywordIds(
            @Param("groupId") UUID groupId,
            @Param("keywordIds") Collection<UUID> keywordIds,
            @Param("cursorTakenAt") OffsetDateTime cursorTakenAt,
            @Param("cursorMediaId") UUID cursorMediaId,
            Pageable pageable
    );
    @Query("""
        select m from MediaItemEntity m
        where m.groupId = :groupId
          and m.deletedAt is null
          and m.mediaId in (select bm.mediaId from BabyMediaEntity bm where bm.babyId = :babyId)
          and (
            :cursorTakenAt is null
            or m.takenAt < :cursorTakenAt
            or (m.takenAt = :cursorTakenAt and m.mediaId < :cursorMediaId)
          )
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByBabyId(
            @Param("groupId") UUID groupId,
            @Param("babyId") UUID babyId,
            @Param("cursorTakenAt") OffsetDateTime cursorTakenAt,
            @Param("cursorMediaId") UUID cursorMediaId,
            Pageable pageable
    );
}
