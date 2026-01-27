package com.babynme.app.api.ai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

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
    public void enqueueVisionAndCaptionAnalysis(UUID groupId, UUID mediaId, String caption) {
        try {
            visionKeywordService.analyze(groupId, mediaId);
        } catch (Exception e) {
            log.warn("Vision keyword analysis failed for mediaId={}", mediaId, e);
        }
        try {
            captionKeywordService.analyze(groupId, mediaId, caption);
        } catch (Exception e) {
            log.warn("Caption keyword analysis failed for mediaId={}", mediaId, e);
        }
    }

    @Async
    public void enqueueCaptionAnalysis(UUID groupId, UUID mediaId, String caption) {
        try {
            captionKeywordService.analyze(groupId, mediaId, caption);
        } catch (Exception e) {
            log.warn("Caption keyword analysis failed for mediaId={}", mediaId, e);
        }
    }
}
