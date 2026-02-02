package com.babynme.app.infra.ai;

import java.util.List;
import java.util.UUID;

public interface AiKeywordClient {
    List<KeywordCandidate> extractVisionKeywords(UUID mediaId);

    List<KeywordCandidate> extractCaptionKeywords(String caption);

    String categorizeKeyword(String keyword);

    record KeywordCandidate(String value, double confidence) {}
}
