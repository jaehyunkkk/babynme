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
@Table(name = "keywords", schema = "public")
@Getter
@Setter
public class KeywordEntity {
    @Id
    @Column(name = "keyword_id", nullable = false)
    private UUID keywordId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "value", nullable = false)
    private String value;

    @Column(name = "normalized", nullable = false)
    private String normalized;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
}
