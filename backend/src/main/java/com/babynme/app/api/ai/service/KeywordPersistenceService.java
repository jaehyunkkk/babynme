package com.babynme.app.api.ai.service;

import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.domain.keyword.entity.MediaKeywordEntity;
import com.babynme.app.domain.keyword.repository.KeywordRepository;
import com.babynme.app.domain.keyword.repository.MediaKeywordRepository;
import com.babynme.app.infra.ai.AiKeywordClient.KeywordCandidate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class KeywordPersistenceService {
    private final KeywordRepository keywordRepository;
    private final MediaKeywordRepository mediaKeywordRepository;
    private final KeywordNormalizer normalizer;

    public KeywordPersistenceService(KeywordRepository keywordRepository,
                                     MediaKeywordRepository mediaKeywordRepository) {
        this.keywordRepository = keywordRepository;
        this.mediaKeywordRepository = mediaKeywordRepository;
        this.normalizer = new KeywordNormalizer();
    }

    @Transactional
    public List<KeywordEntity> upsertKeywords(UUID groupId, UUID mediaId, List<KeywordCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        OffsetDateTime now = OffsetDateTime.now();
        List<KeywordEntity> result = new java.util.ArrayList<>();
        for (KeywordCandidate candidate : candidates) {
            if (candidate == null || candidate.value() == null) {
                continue;
            }
            String normalized = normalizer.normalize(candidate.value());
            if (normalized == null) {
                continue;
            }
            KeywordEntity keyword = keywordRepository.findByGroupIdAndNormalized(groupId, normalized)
                    .orElseGet(() -> {
                        KeywordEntity created = new KeywordEntity();
                        created.setKeywordId(UUID.randomUUID());
                        created.setGroupId(groupId);
                        created.setValue(candidate.value().trim());
                        created.setNormalized(normalized);
                        created.setCreatedAt(now);
                        return keywordRepository.save(created);
                    });
            
            result.add(keyword);

            MediaKeywordEntity mk = mediaKeywordRepository.findByMediaIdAndKeywordId(mediaId, keyword.getKeywordId())
                    .orElseGet(() -> {
                        MediaKeywordEntity created = new MediaKeywordEntity();
                        created.setMediaKeywordsId(UUID.randomUUID());
                        created.setMediaId(mediaId);
                        created.setKeywordId(keyword.getKeywordId());
                        created.setCreatedAt(now);
                        return created;
                    });
            mk.setConfidence((float) candidate.confidence());
            mediaKeywordRepository.save(mk);
        }
        return result;
    }
}
