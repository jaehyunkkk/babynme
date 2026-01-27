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
@Table(name = "media_keywords", schema = "public")
@Getter
@Setter
public class MediaKeywordEntity {
    @Id
    @Column(name = "media_keywords_id", nullable = false)
    private UUID mediaKeywordsId;

    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

    @Column(name = "keyword_id", nullable = false)
    private UUID keywordId;

    @Column(name = "confidence")
    private Float confidence;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
}
