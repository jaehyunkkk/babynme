package com.babynme.app.api.collections.service;

import com.babynme.app.domain.cluster.entity.ClusterEntity;
import com.babynme.app.domain.cluster.entity.MediaClusterTempLinkEntity;
import com.babynme.app.domain.cluster.repository.ClusterRepository;
import com.babynme.app.domain.cluster.repository.GroupActiveRunRepository;
import com.babynme.app.domain.cluster.repository.MediaClusterTempLinkRepository;
import com.babynme.app.domain.embedding.entity.EmbeddingModelEntity;
import com.babynme.app.domain.embedding.repository.EmbeddingModelRepository;
import com.babynme.app.domain.keyword.repository.KeywordEmbeddingJdbcRepository;
import com.babynme.app.domain.keyword.repository.KeywordEmbeddingJdbcRepository.KeywordEmbeddingRow;
import com.babynme.app.domain.keyword.repository.MediaKeywordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TempClusterLinkService {
    private static final Logger log = LoggerFactory.getLogger(TempClusterLinkService.class);
    
    private final GroupActiveRunRepository groupActiveRunRepository;
    private final ClusterRepository clusterRepository;
    private final EmbeddingModelRepository embeddingModelRepository;
    private final KeywordEmbeddingJdbcRepository keywordEmbeddingJdbcRepository;
    private final MediaKeywordRepository mediaKeywordRepository;
    private final MediaClusterTempLinkRepository tempLinkRepository;

    public TempClusterLinkService(GroupActiveRunRepository groupActiveRunRepository,
                                  ClusterRepository clusterRepository,
                                  EmbeddingModelRepository embeddingModelRepository,
                                  KeywordEmbeddingJdbcRepository keywordEmbeddingJdbcRepository,
                                  MediaKeywordRepository mediaKeywordRepository,
                                  MediaClusterTempLinkRepository tempLinkRepository) {
        this.groupActiveRunRepository = groupActiveRunRepository;
        this.clusterRepository = clusterRepository;
        this.embeddingModelRepository = embeddingModelRepository;
        this.keywordEmbeddingJdbcRepository = keywordEmbeddingJdbcRepository;
        this.mediaKeywordRepository = mediaKeywordRepository;
        this.tempLinkRepository = tempLinkRepository;
    }

    @Transactional
    public void upsertTempClusterLink(UUID groupId, UUID mediaId) {
        UUID activeRunId = groupActiveRunRepository.findByGroupId(groupId)
                .map(active -> active.getActiveTagRunId())
                .orElse(null);
        if (activeRunId == null) {
            log.info("Temp link skipped: no active run. groupId={}, mediaId={}", groupId, mediaId);
            return;
        }

        EmbeddingModelEntity model = embeddingModelRepository
                .findTopByModalityOrderByCreatedAtDesc("text")
                .orElse(null);
        if (model == null) {
            log.info("Temp link skipped: no embedding model. groupId={}, mediaId={}", groupId, mediaId);
            return;
        }

        List<ClusterEntity> clusters = clusterRepository.findTopByRunIdAndSizeCount(
                activeRunId, 0, Pageable.unpaged()
        );
        if (clusters.isEmpty()) {
            log.info("Temp link skipped: no clusters. groupId={}, mediaId={}", groupId, mediaId);
            return;
        }

        List<UUID> mediaKeywordIds = mediaKeywordRepository.findKeywordIdsByMediaId(mediaId);
        Map<UUID, double[]> mediaEmbeddings = mapEmbeddings(
                keywordEmbeddingJdbcRepository.loadEmbeddingsByKeywordIds(model.getModelId(), mediaKeywordIds)
        );

        Map<UUID, double[]> canonicalEmbeddings = mapEmbeddings(
                keywordEmbeddingJdbcRepository.loadEmbeddingsByKeywordIds(
                        model.getModelId(),
                        clusters.stream()
                                .map(ClusterEntity::getCanonicalTagId)
                                .filter(id -> id != null)
                                .toList()
                )
        );

        BestMatch bestMatch = selectBestCluster(clusters, canonicalEmbeddings, mediaEmbeddings);
        ClusterEntity bestCluster = bestMatch != null ? bestMatch.cluster : null;
        if (bestCluster == null) {
            bestCluster = clusters.get(0);
            log.info("Temp link fallback (no embeddings). groupId={}, mediaId={}, clusterId={}, canonicalTagId={}",
                    groupId, mediaId, bestCluster.getClusterId(), bestCluster.getCanonicalTagId());
        } else {
            log.info("Temp link selected. groupId={}, mediaId={}, clusterId={}, canonicalTagId={}, score={}",
                    groupId, mediaId, bestCluster.getClusterId(), bestCluster.getCanonicalTagId(), bestMatch.score);
        }

        saveTempLink(groupId, mediaId, activeRunId, bestCluster);
    }

    private void saveTempLink(UUID groupId, UUID mediaId, UUID activeRunId, ClusterEntity cluster) {
        tempLinkRepository.deleteByMediaId(mediaId);

        MediaClusterTempLinkEntity link = new MediaClusterTempLinkEntity();
        link.setTempLinkId(UUID.randomUUID());
        link.setGroupId(groupId);
        link.setMediaId(mediaId);
        link.setClusterId(cluster.getClusterId());
        link.setRunId(activeRunId);
        link.setCreatedAt(OffsetDateTime.now());
        tempLinkRepository.save(link);
    }

    private Map<UUID, double[]> mapEmbeddings(List<KeywordEmbeddingRow> rows) {
        Map<UUID, double[]> map = new HashMap<>();
        for (KeywordEmbeddingRow row : rows) {
            if (row.vector() != null && row.vector().length > 0) {
                map.put(row.keywordId(), row.vector());
            }
        }
        return map;
    }

    private BestMatch selectBestCluster(List<ClusterEntity> clusters,
                                        Map<UUID, double[]> canonicalEmbeddings,
                                        Map<UUID, double[]> mediaEmbeddings) {
        if (canonicalEmbeddings.isEmpty() || mediaEmbeddings.isEmpty()) {
            return null;
        }
        ClusterEntity best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (ClusterEntity cluster : clusters) {
            UUID canonicalTagId = cluster.getCanonicalTagId();
            if (canonicalTagId == null) {
                continue;
            }
            double[] canonicalVector = canonicalEmbeddings.get(canonicalTagId);
            if (canonicalVector == null || canonicalVector.length == 0) {
                continue;
            }
            double maxScore = Double.NEGATIVE_INFINITY;
            for (double[] mediaVector : mediaEmbeddings.values()) {
                double score = cosineSimilarity(canonicalVector, mediaVector);
                if (score > maxScore) {
                    maxScore = score;
                }
            }
            if (maxScore > bestScore) {
                bestScore = maxScore;
                best = cluster;
            }
        }
        return best != null ? new BestMatch(best, bestScore) : null;
    }

    private double cosineSimilarity(double[] a, double[] b) {
        if (a.length == 0 || b.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private static class BestMatch {
        private final ClusterEntity cluster;
        private final double score;

        private BestMatch(ClusterEntity cluster, double score) {
            this.cluster = cluster;
            this.score = score;
        }
    }
}
