package com.babynme.app.domain.user.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "users", schema = "public",
        uniqueConstraints = @UniqueConstraint(name="uk_users_email", columnNames="email"))
@Getter @Setter
public class UserEntity {

    @Id
    @Column(name="user_id", nullable=false)
    private UUID userId;

    @Column(name="email", nullable=false)
    private String email;

    @Column(name="password", nullable=false)
    private String password; // BCrypt hash

    @Column(name="nickname")
    private String nickname;

    @Column(name="profile_image_url")
    private String profileImageUrl;

    @Column(name="created_at")
    private OffsetDateTime createdAt;

    @Column(name="updated_at")
    private OffsetDateTime updatedAt;

    @Column(name="deleted_at")
    private OffsetDateTime deletedAt;

    public boolean isActive() {
        return deletedAt == null;
    }
}