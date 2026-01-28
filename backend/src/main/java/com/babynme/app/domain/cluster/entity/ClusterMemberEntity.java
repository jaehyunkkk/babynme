package com.babynme.app.domain.cluster.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "cluster_members", schema = "public")
@Getter
@Setter
public class ClusterMemberEntity {
    @Id
    @Column(name = "cluster_members_id", nullable = false)
    private UUID clusterMembersId;

    @Column(name = "cluster_id", nullable = false)
    private UUID clusterId;

    @Column(name = "media_id")
    private UUID mediaId;

    @Column(name = "keyword_id")
    private UUID keywordId;

    @Column(name = "member_score")
    private Double memberScore;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;
}
