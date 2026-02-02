package com.babynme.app.domain.cluster.entity;

import com.babynme.app.domain.category.entity.CategoryEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "clusters", schema = "public")
@Getter
@Setter
public class ClusterEntity {
    @Id
    @Column(name = "cluster_id", nullable = false)
    private UUID clusterId;

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "canonical_tag_id")
    private UUID canonicalTagId;

    @Column(name = "canonical_media_id")
    private UUID canonicalMediaId;

    @Column(name = "size_count", nullable = false)
    private Integer sizeCount;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private CategoryEntity category;
}
