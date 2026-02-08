package com.babynme.app.domain.keyword.repository;

import com.babynme.app.domain.keyword.entity.MediaKeywordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MediaKeywordRepository extends JpaRepository<MediaKeywordEntity, UUID> {
    Optional<MediaKeywordEntity> findByMediaIdAndKeywordId(UUID mediaId, UUID keywordId);

    @Query("""
        select distinct mk.mediaId from MediaKeywordEntity mk
        where mk.keywordId in :keywordIds
        """)
    List<UUID> findDistinctMediaIdsByKeywordIds(@Param("keywordIds") Collection<UUID> keywordIds);

    @Query("""
        select distinct mk.mediaId from MediaKeywordEntity mk
        join MediaItemEntity m on m.mediaId = mk.mediaId
        where mk.keywordId in :keywordIds
          and m.deletedAt is null
        """)
    List<UUID> findDistinctActiveMediaIdsByKeywordIds(@Param("keywordIds") Collection<UUID> keywordIds);

    @Query("""
        select count(distinct mk.mediaId) from MediaKeywordEntity mk
        where mk.keywordId in :keywordIds
        """)
    long countDistinctMediaIdsByKeywordIds(@Param("keywordIds") Collection<UUID> keywordIds);

    @Query("""
        select mk.keywordId from MediaKeywordEntity mk
        where mk.mediaId = :mediaId
        """)
    List<UUID> findKeywordIdsByMediaId(@Param("mediaId") UUID mediaId);
}
