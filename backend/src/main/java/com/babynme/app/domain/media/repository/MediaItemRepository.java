package com.babynme.app.domain.media.repository;

import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.baby.entity.BabyMediaEntity;
import com.babynme.app.domain.cluster.entity.MediaClusterTempLinkEntity;
import com.babynme.app.domain.keyword.entity.MediaKeywordEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;

public interface MediaItemRepository extends JpaRepository<MediaItemEntity, UUID>, JpaSpecificationExecutor<MediaItemEntity> {
    Optional<MediaItemEntity> findByMediaIdAndGroupIdAndDeletedAtIsNull(UUID mediaId, UUID groupId);

    @Query("""
        select m from MediaItemEntity m
        where m.groupId = :groupId
          and m.deletedAt is null
          and (m.takenAt >= :startAt or :startAt is null)
          and (m.takenAt <= :endAt or :endAt is null)
          and (
            m.takenAt < :cursorTakenAt
            or (m.takenAt = :cursorTakenAt and m.mediaId < :cursorMediaId)
            or :cursorTakenAt is null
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
        select distinct m from MediaItemEntity m
        join MediaKeywordEntity mk on mk.mediaId = m.mediaId
        where m.groupId = :groupId
          and m.deletedAt is null
          and mk.keywordId in :keywordIds
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByKeywordIds(
            @Param("groupId") UUID groupId,
            @Param("keywordIds") Collection<UUID> keywordIds,
            Pageable pageable
    );

    @Query("""
        select distinct m from MediaItemEntity m
        left join MediaKeywordEntity mk on mk.mediaId = m.mediaId
        left join MediaClusterTempLinkEntity t on t.mediaId = m.mediaId
        where m.groupId = :groupId
          and m.deletedAt is null
          and (
            mk.keywordId in :keywordIds
            or (t.clusterId = :clusterId and t.runId = :runId)
          )
          and (
            :cursorTakenAt is null
            or m.takenAt < :cursorTakenAt
            or (m.takenAt = :cursorTakenAt and m.mediaId < :cursorMediaId)
          )
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByKeywordIdsOrTempCluster(
            @Param("groupId") UUID groupId,
            @Param("keywordIds") Collection<UUID> keywordIds,
            @Param("clusterId") UUID clusterId,
            @Param("runId") UUID runId,
            @Param("cursorTakenAt") OffsetDateTime cursorTakenAt,
            @Param("cursorMediaId") UUID cursorMediaId,
            Pageable pageable
    );

    @Query("""
        select distinct m from MediaItemEntity m
        left join MediaKeywordEntity mk on mk.mediaId = m.mediaId
        left join MediaClusterTempLinkEntity t on t.mediaId = m.mediaId
        where m.groupId = :groupId
          and m.deletedAt is null
          and (
            mk.keywordId in :keywordIds
            or (t.clusterId = :clusterId and t.runId = :runId)
          )
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByKeywordIdsOrTempCluster(
            @Param("groupId") UUID groupId,
            @Param("keywordIds") Collection<UUID> keywordIds,
            @Param("clusterId") UUID clusterId,
            @Param("runId") UUID runId,
            Pageable pageable
    );

    @Query("""
        select distinct m from MediaItemEntity m
        join MediaClusterTempLinkEntity t on t.mediaId = m.mediaId
        where m.groupId = :groupId
          and m.deletedAt is null
          and t.clusterId = :clusterId
          and t.runId = :runId
          and (
            :cursorTakenAt is null
            or m.takenAt < :cursorTakenAt
            or (m.takenAt = :cursorTakenAt and m.mediaId < :cursorMediaId)
          )
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByTempCluster(
            @Param("groupId") UUID groupId,
            @Param("clusterId") UUID clusterId,
            @Param("runId") UUID runId,
            @Param("cursorTakenAt") OffsetDateTime cursorTakenAt,
            @Param("cursorMediaId") UUID cursorMediaId,
            Pageable pageable
    );

    @Query("""
        select distinct m from MediaItemEntity m
        join MediaClusterTempLinkEntity t on t.mediaId = m.mediaId
        where m.groupId = :groupId
          and m.deletedAt is null
          and t.clusterId = :clusterId
          and t.runId = :runId
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findPageByTempCluster(
            @Param("groupId") UUID groupId,
            @Param("clusterId") UUID clusterId,
            @Param("runId") UUID runId,
            Pageable pageable
    );
    @Query("""
        select m from MediaItemEntity m
        where m.groupId = :groupId
          and m.deletedAt is null
          and m.mediaId in (select bm.mediaId from BabyMediaEntity bm where bm.babyId = :babyId)
        order by m.takenAt desc, m.mediaId desc
        """)
    List<MediaItemEntity> findFirstPageByBabyId(
            @Param("groupId") UUID groupId,
            @Param("babyId") UUID babyId,
            Pageable pageable
    );

    @Query("""
        select m from MediaItemEntity m
        where m.groupId = :groupId
          and m.deletedAt is null
          and m.mediaId in (select bm.mediaId from BabyMediaEntity bm where bm.babyId = :babyId)
          and (
            m.takenAt < :cursorTakenAt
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
