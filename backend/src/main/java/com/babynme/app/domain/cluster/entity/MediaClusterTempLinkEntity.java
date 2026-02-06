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
@Table(name = "media_cluster_temp_links", schema = "public")
@Getter
@Setter
public class MediaClusterTempLinkEntity {
    @Id
    @Column(name = "temp_link_id", nullable = false)
    private UUID tempLinkId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

    @Column(name = "cluster_id", nullable = false)
    private UUID clusterId;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;
}
