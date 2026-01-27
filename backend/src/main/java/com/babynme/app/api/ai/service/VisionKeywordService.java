package com.babynme.app.api.ai.service;

import com.babynme.app.infra.ai.AiKeywordClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class VisionKeywordService {
    private final AiKeywordClient aiKeywordClient;
    private final KeywordPersistenceService persistenceService;

    public VisionKeywordService(AiKeywordClient aiKeywordClient,
                                KeywordPersistenceService persistenceService) {
        this.aiKeywordClient = aiKeywordClient;
        this.persistenceService = persistenceService;
    }

    public void analyze(UUID groupId, UUID mediaId) {
        List<AiKeywordClient.KeywordCandidate> keywords = aiKeywordClient.extractVisionKeywords(mediaId);
        persistenceService.upsertKeywords(groupId, mediaId, keywords);
    }
}
