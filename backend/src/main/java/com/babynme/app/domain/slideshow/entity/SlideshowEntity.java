package com.babynme.app.domain.slideshow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "slideshow_projects", schema = "public")
@Getter
@Setter
public class SlideshowEntity {
    @Id
    @Column(name = "slideshow_id", nullable = false)
    private UUID slideshowId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "project_type", nullable = false)
    private String projectType;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "keyword_id")
    private UUID keywordId;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "result_url")
    private String resultUrl;

    @Column(name = "result_thumb_url")
    private String resultThumbUrl;

    @Column(name = "media_count")
    private Integer mediaCount;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
}