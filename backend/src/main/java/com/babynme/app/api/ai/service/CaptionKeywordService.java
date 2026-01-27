package com.babynme.app.api.ai.service;

import com.babynme.app.infra.ai.AiKeywordClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaptionKeywordService {
    private final AiKeywordClient aiKeywordClient;
    private final KeywordPersistenceService persistenceService;

    public CaptionKeywordService(AiKeywordClient aiKeywordClient,
                                 KeywordPersistenceService persistenceService) {
        this.aiKeywordClient = aiKeywordClient;
        this.persistenceService = persistenceService;
    }

    public void analyze(UUID groupId, UUID mediaId, String caption) {
        if (caption == null || caption.isBlank()) {
            return;
        }
        List<AiKeywordClient.KeywordCandidate> keywords = aiKeywordClient.extractCaptionKeywords(caption);
        persistenceService.upsertKeywords(groupId, mediaId, keywords);
    }
}
