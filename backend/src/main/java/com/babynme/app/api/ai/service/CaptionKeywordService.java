package com.babynme.app.api.ai.service;

import com.babynme.app.api.collections.service.TempClusterLinkService;
import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.infra.ai.AiKeywordClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaptionKeywordService {
    private static final Logger log = LoggerFactory.getLogger(CaptionKeywordService.class);
    private final AiKeywordClient aiKeywordClient;
    private final KeywordPersistenceService persistenceService;
    private final EmbeddingService embeddingService;
    private final TempClusterLinkService tempClusterLinkService;

    public CaptionKeywordService(AiKeywordClient aiKeywordClient,
                                 KeywordPersistenceService persistenceService,
                                 EmbeddingService embeddingService,
                                 TempClusterLinkService tempClusterLinkService) {
        this.aiKeywordClient = aiKeywordClient;
        this.persistenceService = persistenceService;
        this.embeddingService = embeddingService;
        this.tempClusterLinkService = tempClusterLinkService;
    }

    public void analyze(UUID groupId, UUID mediaId, String caption) {
        if (caption == null || caption.isBlank()) {
            log.info("Caption keyword analysis skipped (empty caption). groupId={}, mediaId={}", groupId, mediaId);
            return;
        }
        log.info("Caption keyword analysis started. groupId={}, mediaId={}, captionLength={}", groupId, mediaId, caption.length());
        List<AiKeywordClient.KeywordCandidate> candidates = aiKeywordClient.extractCaptionKeywords(caption);
        log.info("Caption keyword extraction completed. groupId={}, mediaId={}, count={}",
                groupId, mediaId, candidates == null ? 0 : candidates.size());
        List<KeywordEntity> keywords = persistenceService.upsertKeywords(groupId, mediaId, candidates);
        
        for (KeywordEntity keyword : keywords) {
            embeddingService.generateAndSaveEmbedding(keyword);
        }

        tempClusterLinkService.upsertTempClusterLink(groupId, mediaId);
    }
}
