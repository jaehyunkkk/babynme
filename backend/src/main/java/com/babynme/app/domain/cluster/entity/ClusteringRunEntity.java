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
@Table(name = "clustering_runs", schema = "public")
@Getter
@Setter
public class ClusteringRunEntity {
    @Id
    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "model_id", nullable = false)
    private Long modelId;

    @Column(name = "type", nullable = false)
    private String type;

    @Column(name = "algorithm", nullable = false)
    private String algorithm;

    @Column(name = "params_json", nullable = false)
    private String paramsJson;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
}
