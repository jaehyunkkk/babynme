package com.babynme.app.domain.embedding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "embedding_models", schema = "public")
@Getter
@Setter
public class EmbeddingModelEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "model_id", nullable = false)
    private Long modelId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "modality", nullable = false)
    private String modality;

    @Column(name = "dims", nullable = false)
    private Integer dims;

    @Column(name = "version")
    private String version;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
}
