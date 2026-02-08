package com.babynme.app.domain.cluster.repository;

import com.babynme.app.domain.cluster.entity.MediaClusterTempLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface MediaClusterTempLinkRepository extends JpaRepository<MediaClusterTempLinkEntity, UUID> {

    @Modifying
    @Transactional
    @Query(value = "delete from media_cluster_temp_links where media_id = :mediaId", nativeQuery = true)
    int deleteByMediaId(@Param("mediaId") UUID mediaId);

    @Modifying
    @Transactional
    @Query(value = "delete from media_cluster_temp_links where run_id = :runId", nativeQuery = true)
    int deleteByRunId(@Param("runId") UUID runId);

    @Query("""
        select distinct t.mediaId from MediaClusterTempLinkEntity t
        where t.clusterId = :clusterId
          and t.runId = :runId
        """)
    List<UUID> findDistinctMediaIdsByClusterIdAndRunId(@Param("clusterId") UUID clusterId,
                                                       @Param("runId") UUID runId);

    @Query("""
        select distinct t.mediaId from MediaClusterTempLinkEntity t
        join MediaItemEntity m on m.mediaId = t.mediaId
        where t.clusterId = :clusterId
          and t.runId = :runId
          and m.deletedAt is null
        """)
    List<UUID> findDistinctActiveMediaIdsByClusterIdAndRunId(@Param("clusterId") UUID clusterId,
                                                             @Param("runId") UUID runId);

    @Query("""
        select count(distinct t.mediaId) from MediaClusterTempLinkEntity t
        join MediaItemEntity m on m.mediaId = t.mediaId
        where t.clusterId = :clusterId
          and t.runId = :runId
          and m.deletedAt is null
        """)
    long countDistinctActiveMediaIdsByClusterIdAndRunId(@Param("clusterId") UUID clusterId,
                                                        @Param("runId") UUID runId);
}
