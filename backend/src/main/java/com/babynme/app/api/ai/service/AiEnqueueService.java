package com.babynme.app.api.ai.service;

import com.babynme.app.api.ai.event.AiAnalysisNeededEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

@Service
public class AiEnqueueService {
    private static final Logger log = LoggerFactory.getLogger(AiEnqueueService.class);

    private final VisionKeywordService visionKeywordService;
    private final CaptionKeywordService captionKeywordService;

    public AiEnqueueService(VisionKeywordService visionKeywordService,
                            CaptionKeywordService captionKeywordService) {
        this.visionKeywordService = visionKeywordService;
        this.captionKeywordService = captionKeywordService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleAiAnalysisEvent(AiAnalysisNeededEvent event) {
        log.info("Starting AI analysis for mediaId: {}", event.mediaId());
        log.info("AI analysis event received. groupId={}, mediaId={}, captionPresent={}, captionLength={}",
                event.groupId(),
                event.mediaId(),
                event.caption() != null && !event.caption().isBlank(),
                event.caption() == null ? 0 : event.caption().length());
        try {
            visionKeywordService.analyze(event.groupId(), event.mediaId());
        } catch (Exception e) {
            log.warn("Vision keyword analysis failed for mediaId={}", event.mediaId(), e);
        }
        try {
            captionKeywordService.analyze(event.groupId(), event.mediaId(), event.caption());
        } catch (Exception e) {
            log.warn("Caption keyword analysis failed for mediaId={}", event.mediaId(), e);
        }
        log.info("AI analysis finished for mediaId: {}", event.mediaId());
    }

    @Async
    public void enqueueCaptionAnalysis(UUID groupId, UUID mediaId, String caption) {
        try {
            captionKeywordService.analyze(groupId, mediaId, caption);
        } catch (Exception e) {
            log.warn("Caption keyword analysis failed for mediaId={}", mediaId, e);
        }
    }

    @Async
    public void enqueueVisionAnalysis(UUID groupId, UUID mediaId) {
        try {
            visionKeywordService.analyze(groupId, mediaId);
        } catch (Exception e) {
            log.warn("Vision keyword analysis failed for mediaId={}", mediaId, e);
        }
    }
}
