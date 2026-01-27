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
@Table(name = "group_active_runs", schema = "public")
@Getter
@Setter
public class GroupActiveRunEntity {
    @Id
    @Column(name = "group_active_runs_id", nullable = false)
    private UUID groupActiveRunsId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "active_tag_run_id")
    private UUID activeTagRunId;

    @Column(name = "active_media_run_id")
    private UUID activeMediaRunId;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;
}
