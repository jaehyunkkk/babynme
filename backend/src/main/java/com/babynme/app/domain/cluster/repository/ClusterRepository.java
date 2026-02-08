package com.babynme.app.domain.cluster.repository;

import com.babynme.app.domain.cluster.entity.ClusterEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClusterRepository extends JpaRepository<ClusterEntity, UUID> {
    @Query("""
        select c from ClusterEntity c
        left join fetch c.category
        left join com.babynme.app.domain.keyword.entity.KeywordEntity k
          on k.keywordId = c.canonicalTagId
        where c.runId = :runId
          and c.sizeCount >= :minSize
        order by c.sizeCount desc, k.value asc
        """)
    List<ClusterEntity> findTopByRunIdAndSizeCount(
            @Param("runId") UUID runId,
            @Param("minSize") int minSize,
            Pageable pageable
    );

    Optional<ClusterEntity> findByRunIdAndCanonicalTagId(UUID runId, UUID canonicalTagId);
}
