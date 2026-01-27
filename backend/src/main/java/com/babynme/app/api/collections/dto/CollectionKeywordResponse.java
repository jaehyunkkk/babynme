package com.babynme.app.api.collections.dto;

import java.util.UUID;

public record CollectionKeywordResponse(
        UUID categoryId,
        String categoryValue,
        UUID keywordId,
        String keywordValue,
        int collectionSize
) {}
