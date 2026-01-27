package com.babynme.app.domain.baby.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "baby_media", schema = "public")
@Getter
@Setter
public class BabyMediaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "baby_media_id", nullable = false)
    private UUID babyMediaId;

    @Column(name = "baby_id", nullable = false)
    private UUID babyId;

    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
}
