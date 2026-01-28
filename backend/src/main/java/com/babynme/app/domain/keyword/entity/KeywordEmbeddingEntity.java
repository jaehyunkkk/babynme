package com.babynme.app.domain.keyword.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "keyword_embeddings", schema = "public")
@Getter
@Setter
public class KeywordEmbeddingEntity {
    @Id
    @Column(name = "embedding_id", nullable = false)
    private UUID embeddingId;

    @Column(name = "keyword_id", nullable = false)
    private UUID keywordId;

    @Column(name = "model_id", nullable = false)
    private Long modelId;

    @Column(name = "vector", columnDefinition = "float8[]")
    private double[] vector;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
}
