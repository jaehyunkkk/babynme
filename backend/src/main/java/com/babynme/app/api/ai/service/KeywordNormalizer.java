package com.babynme.app.api.ai.service;

import java.util.Locale;

public class KeywordNormalizer {
    public String normalize(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
        return cleaned.isBlank() ? null : cleaned;
    }
}
