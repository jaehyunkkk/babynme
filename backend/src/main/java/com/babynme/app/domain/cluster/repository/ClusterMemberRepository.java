package com.babynme.app.domain.cluster.repository;

import com.babynme.app.domain.cluster.entity.ClusterMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ClusterMemberRepository extends JpaRepository<ClusterMemberEntity, UUID> {
    @Query("""
        select cm.keywordId from ClusterMemberEntity cm
        where cm.clusterId = :clusterId
          and cm.keywordId is not null
        """)
    List<UUID> findKeywordIdsByClusterId(@Param("clusterId") UUID clusterId);
}
