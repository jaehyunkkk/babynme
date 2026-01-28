package com.babynme.app.api.ai.service;

import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.infra.ai.AiKeywordClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaptionKeywordService {
    private final AiKeywordClient aiKeywordClient;
    private final KeywordPersistenceService persistenceService;
    private final EmbeddingService embeddingService;

    public CaptionKeywordService(AiKeywordClient aiKeywordClient,
                                 KeywordPersistenceService persistenceService,
                                 EmbeddingService embeddingService) {
        this.aiKeywordClient = aiKeywordClient;
        this.persistenceService = persistenceService;
        this.embeddingService = embeddingService;
    }

    public void analyze(UUID groupId, UUID mediaId, String caption) {
        if (caption == null || caption.isBlank()) {
            return;
        }
        List<AiKeywordClient.KeywordCandidate> candidates = aiKeywordClient.extractCaptionKeywords(caption);
        List<KeywordEntity> keywords = persistenceService.upsertKeywords(groupId, mediaId, candidates);
        
        for (KeywordEntity keyword : keywords) {
            embeddingService.generateAndSaveEmbedding(keyword);
        }
    }
}
