package com.babynme.app.domain.slideshow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "slideshow_items", schema = "public")
@Getter
@Setter
public class SlideshowItemEntity {
    @Id
    @Column(name = "slideshow_items_id", nullable = false)
    private UUID slideshowItemsId;

    @Column(name = "slideshow_id", nullable = false)
    private UUID slideshowId;

    @Column(name = "media_id", nullable = false)
    private UUID mediaId;

    @Column(name = "seq", nullable = false)
    private Integer seq;
}
