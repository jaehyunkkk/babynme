package com.babynme.app.domain.keyword.repository;

import com.babynme.app.domain.keyword.entity.KeywordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KeywordRepository extends JpaRepository<KeywordEntity, UUID> {
    Optional<KeywordEntity> findByGroupIdAndNormalized(UUID groupId, String normalized);

    List<KeywordEntity> findByGroupIdAndNormalizedIn(UUID groupId, java.util.Collection<String> normalizedValues);

    List<KeywordEntity> findByGroupId(UUID groupId);
}
