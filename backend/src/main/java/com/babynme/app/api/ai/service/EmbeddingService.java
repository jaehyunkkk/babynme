package com.babynme.app.api.ai.service;

import com.babynme.app.domain.embedding.entity.EmbeddingModelEntity;
import com.babynme.app.domain.embedding.repository.EmbeddingModelRepository;
import com.babynme.app.domain.keyword.entity.KeywordEmbeddingEntity;
import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.domain.keyword.repository.KeywordEmbeddingRepository;
import com.babynme.app.infra.ai.AiEmbeddingClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EmbeddingService {
    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);
    private static final String MODEL_NAME = "text-embedding-3-large";
    private static final int MODEL_DIMS = 3072;
    private static final String MODALITY = "text";

    private final AiEmbeddingClient embeddingClient;
    private final EmbeddingModelRepository modelRepository;
    private final KeywordEmbeddingRepository embeddingRepository;

    public EmbeddingService(AiEmbeddingClient embeddingClient,
                            EmbeddingModelRepository modelRepository,
                            KeywordEmbeddingRepository embeddingRepository) {
        this.embeddingClient = embeddingClient;
        this.modelRepository = modelRepository;
        this.embeddingRepository = embeddingRepository;
    }

    public void generateAndSaveEmbedding(KeywordEntity keyword) {
        if (keyword == null) {
            return;
        }

        log.info("Embedding start. keywordId={}, value={}", keyword.getKeywordId(), keyword.getValue());
        EmbeddingModelEntity model = getOrCreateModel();
        
        Optional<KeywordEmbeddingEntity> existing = embeddingRepository.findByKeywordIdAndModelId(keyword.getKeywordId(), model.getModelId());
        if (existing.isPresent()) {
            log.info("Embedding skipped (already exists). keywordId={}, modelId={}", keyword.getKeywordId(), model.getModelId());
            return;
        }

        List<Double> vectorList = embeddingClient.generateEmbedding(keyword.getValue());
        if (vectorList == null || vectorList.isEmpty()) {
            log.warn("Failed to generate embedding for keyword: {}", keyword.getValue());
            return;
        }

        double[] vector = new double[vectorList.size()];
        for (int i = 0; i < vectorList.size(); i++) {
            vector[i] = vectorList.get(i);
        }

        saveEmbedding(keyword.getKeywordId(), model.getModelId(), vector);
        log.info("Embedding saved. keywordId={}, modelId={}, dims={}", keyword.getKeywordId(), model.getModelId(), vector.length);
    }

    @Transactional
    protected void saveEmbedding(UUID keywordId, Long modelId, double[] vector) {
        KeywordEmbeddingEntity embedding = new KeywordEmbeddingEntity();
        embedding.setEmbeddingId(UUID.randomUUID());
        embedding.setKeywordId(keywordId);
        embedding.setModelId(modelId);
        embedding.setVector(vector);
        embedding.setCreatedAt(OffsetDateTime.now());

        embeddingRepository.save(embedding);
    }

    private EmbeddingModelEntity getOrCreateModel() {
        // Simple lookup by name (assuming name is unique enough or we just pick one)
        // Since repository only has findTopByModality, we might need to add findByName or iterate.
        // For safety, let's use Example or add method to repo. 
        // But for now, I'll rely on findTopByModality if it matches, otherwise create.
        // Actually, it's better to find by name.
        
        // I will add findByName to repository in a separate step if needed, but for now 
        // I can use stream/filtering if the table is small, or just add the method.
        // I'll update the repository to have findByName.
        
        // Let's assume I'll update the repository.
        return modelRepository.findAll().stream()
                .filter(m -> MODEL_NAME.equals(m.getName()))
                .findFirst()
                .orElseGet(() -> {
                    EmbeddingModelEntity newModel = new EmbeddingModelEntity();
                    newModel.setName(MODEL_NAME);
                    newModel.setModality(MODALITY);
                    newModel.setDims(MODEL_DIMS);
                    newModel.setCreatedAt(OffsetDateTime.now());
                    return modelRepository.save(newModel);
                });
    }
}
