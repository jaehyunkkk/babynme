package com.babynme.app.infra.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
@ConditionalOnMissingBean(AiKeywordClient.class)
public class DummyAiKeywordClient implements AiKeywordClient {
    @Override
    public List<KeywordCandidate> extractVisionKeywords(UUID mediaId) {
        return List.of();
    }

    @Override
    public List<KeywordCandidate> extractCaptionKeywords(String caption) {
        if (caption == null || caption.isBlank()) {
            return List.of();
        }
        String cleaned = caption
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
        if (cleaned.isBlank()) {
            return List.of();
        }
        String[] tokens = cleaned.split(" ");
        List<KeywordCandidate> results = new ArrayList<>();
        for (String token : tokens) {
            if (token.length() < 2) {
                continue;
            }
            results.add(new KeywordCandidate(token, 0.5));
        }
        return results;
    }

    @Override
    public String categorizeKeyword(String keyword) {
        return "미분류";
    }
}
