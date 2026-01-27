package com.babynme.app.domain.keyword.repository;

import com.babynme.app.domain.keyword.entity.KeywordEmbeddingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface KeywordEmbeddingRepository extends JpaRepository<KeywordEmbeddingEntity, UUID> {
    Optional<KeywordEmbeddingEntity> findByKeywordIdAndModelId(UUID keywordId, Long modelId);
}
