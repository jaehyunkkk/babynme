package com.babynme.app.api.collections.service;

import com.babynme.app.domain.category.entity.CategoryEntity;
import com.babynme.app.domain.category.repository.CategoryRepository;
import com.babynme.app.api.collections.event.ClusteringStatusChangedEvent;
import com.babynme.app.domain.cluster.entity.ClusterEntity;
import com.babynme.app.domain.cluster.entity.ClusterMemberEntity;
import com.babynme.app.domain.cluster.entity.ClusteringRunEntity;
import com.babynme.app.domain.cluster.entity.GroupActiveRunEntity;
import com.babynme.app.domain.cluster.repository.ClusterMemberRepository;
import com.babynme.app.domain.cluster.repository.ClusterRepository;
import com.babynme.app.domain.cluster.repository.ClusteringRunRepository;
import com.babynme.app.domain.cluster.repository.GroupActiveRunRepository;
import com.babynme.app.domain.cluster.repository.MediaClusterTempLinkRepository;
import com.babynme.app.domain.embedding.entity.EmbeddingModelEntity;
import com.babynme.app.domain.embedding.repository.EmbeddingModelRepository;
import com.babynme.app.domain.group.repository.GroupRepository;
import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.domain.keyword.repository.KeywordEmbeddingJdbcRepository;
import com.babynme.app.domain.keyword.repository.KeywordRepository;
import com.babynme.app.domain.keyword.repository.MediaKeywordRepository;
import com.babynme.app.infra.ai.AiKeywordClient;
import de.lmu.ifi.dbs.elki.algorithm.clustering.DBSCAN;
import de.lmu.ifi.dbs.elki.data.Clustering;
import de.lmu.ifi.dbs.elki.data.DoubleVector;
import de.lmu.ifi.dbs.elki.data.type.TypeUtil;
import de.lmu.ifi.dbs.elki.database.Database;
import de.lmu.ifi.dbs.elki.database.StaticArrayDatabase;
import de.lmu.ifi.dbs.elki.database.ids.DBIDIter;
import de.lmu.ifi.dbs.elki.database.ids.DBIDRange;
import de.lmu.ifi.dbs.elki.database.relation.Relation;
import de.lmu.ifi.dbs.elki.datasource.ArrayAdapterDatabaseConnection;
import de.lmu.ifi.dbs.elki.distance.distancefunction.CosineDistanceFunction;
import de.lmu.ifi.dbs.elki.data.Cluster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
public class ClusteringBatchService {
    private static final Logger log = LoggerFactory.getLogger(ClusteringBatchService.class);
    private static final int TOP_K = 10;
    private static final int MIN_CLUSTER_SIZE = 2;
    private static final int MIN_SAMPLES = 2;
    private static final double EPS = 0.25;

    private final GroupRepository groupRepository;
    private final EmbeddingModelRepository embeddingModelRepository;
    private final KeywordEmbeddingJdbcRepository keywordEmbeddingJdbcRepository;
    private final KeywordRepository keywordRepository;
    private final MediaKeywordRepository mediaKeywordRepository;
    private final ClusteringRunRepository clusteringRunRepository;
    private final ClusterRepository clusterRepository;
    private final ClusterMemberRepository clusterMemberRepository;
    private final GroupActiveRunRepository groupActiveRunRepository;
    private final MediaClusterTempLinkRepository tempLinkRepository;
    private final AiKeywordClient aiKeywordClient;
    private final CategoryRepository categoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ClusteringBatchService(GroupRepository groupRepository,
                                  EmbeddingModelRepository embeddingModelRepository,
                                  KeywordEmbeddingJdbcRepository keywordEmbeddingJdbcRepository,
                                  KeywordRepository keywordRepository,
                                  MediaKeywordRepository mediaKeywordRepository,
                                  ClusteringRunRepository clusteringRunRepository,
                                  ClusterRepository clusterRepository,
                                  ClusterMemberRepository clusterMemberRepository,
                                  GroupActiveRunRepository groupActiveRunRepository,
                                  MediaClusterTempLinkRepository tempLinkRepository,
                                  AiKeywordClient aiKeywordClient,
                                  CategoryRepository categoryRepository,
                                  ApplicationEventPublisher eventPublisher) {
        this.groupRepository = groupRepository;
        this.embeddingModelRepository = embeddingModelRepository;
        this.keywordEmbeddingJdbcRepository = keywordEmbeddingJdbcRepository;
        this.keywordRepository = keywordRepository;
        this.mediaKeywordRepository = mediaKeywordRepository;
        this.clusteringRunRepository = clusteringRunRepository;
        this.clusterRepository = clusterRepository;
        this.clusterMemberRepository = clusterMemberRepository;
        this.groupActiveRunRepository = groupActiveRunRepository;
        this.tempLinkRepository = tempLinkRepository;
        this.aiKeywordClient = aiKeywordClient;
        this.categoryRepository = categoryRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void runDailyTagClustering() {
        List<com.babynme.app.domain.group.entity.GroupEntity> groups = groupRepository.findAll();
        log.info("Clustering batch start. groupCount={}", groups.size());
        groups.forEach(group -> {
            try {
                clusterGroup(group.getGroupId());
            } catch (Exception e) {
                log.warn("Clustering failed for groupId={}", group.getGroupId(), e);
                eventPublisher.publishEvent(new ClusteringStatusChangedEvent(
                        group.getGroupId(),
                        "CLUSTERING_FAILED"
                ));
            }
        });
        log.info("Clustering batch end.");
    }

    @Transactional
    public void runClusteringForGroup(UUID groupId) {
        log.info("On-demand clustering requested for groupId={}", groupId);
        try {
            clusterGroup(groupId);
            log.info("On-demand clustering completed for groupId={}", groupId);
        } catch (Exception e) {
            log.warn("On-demand clustering failed for groupId={}", groupId, e);
            eventPublisher.publishEvent(new ClusteringStatusChangedEvent(
                    groupId,
                    "CLUSTERING_FAILED"
            ));
            throw new RuntimeException("Clustering failed", e);
        }
    }

    private void clusterGroup(UUID groupId) {
        UUID previousRunId = groupActiveRunRepository.findByGroupId(groupId)
                .map(GroupActiveRunEntity::getActiveTagRunId)
                .orElse(null);

        EmbeddingModelEntity model = embeddingModelRepository
                .findTopByModalityOrderByCreatedAtDesc("text")
                .orElse(null);
        if (model == null) {
            log.info("Clustering skipped: no embedding model. groupId={}", groupId);
            return;
        }

        OffsetDateTime since = OffsetDateTime.now().minusDays(7);
        List<KeywordEmbeddingJdbcRepository.KeywordEmbeddingRow> embeddings =
                keywordEmbeddingJdbcRepository.loadRecentEmbeddings(groupId, model.getModelId(), since);

        List<EmbeddingItem> items = new ArrayList<>();
        for (KeywordEmbeddingJdbcRepository.KeywordEmbeddingRow row : embeddings) {
            if (row.vector().length == 0) {
                continue;
            }
            items.add(new EmbeddingItem(row.keywordId(), row.vector()));
        }

        List<ClusterBucket> clusters;
        String paramsJson;
        if (items.isEmpty()) {
            clusters = fallbackSingletonClusters(groupId);
            paramsJson = "{\"mode\":\"fallback-singleton\"}";
            log.info("Clustering fallback singleton. groupId={}, keywordCount={}", groupId, clusters.size());
        } else {
            clusters = clusterByDbscan(items);
            paramsJson = "{\"algorithm\":\"DBSCAN\",\"metric\":\"cosine\",\"eps\":"
                    + EPS + ",\"minSamples\":" + MIN_SAMPLES + "}";
            log.info("Clustering DBSCAN. groupId={}, itemCount={}, clusterCount={}",
                    groupId, items.size(), clusters.size());
        }

        if (clusters.isEmpty()) {
            log.info("Clustering produced no clusters. groupId={}", groupId);
            return;
        }

        OffsetDateTime now = OffsetDateTime.now();
        UUID runId = UUID.randomUUID();
        ClusteringRunEntity run = new ClusteringRunEntity();
        run.setRunId(runId);
        run.setGroupId(groupId);
        run.setModelId(model.getModelId());
        run.setType("TAG");
        run.setAlgorithm("DBSCAN");
        run.setParamsJson(paramsJson);
        run.setCreatedAt(now);
        clusteringRunRepository.save(run);

        List<ClusterEntity> clusterEntities = new ArrayList<>();
        List<ClusterMemberEntity> memberEntities = new ArrayList<>();

        for (ClusterBucket bucket : clusters) {
            UUID clusterId = UUID.randomUUID();
            UUID canonicalTagId = bucket.canonicalKeywordId;

            List<UUID> topKeywordIds = bucket.members.stream()
                    .sorted(Comparator.comparingDouble(m -> -m.similarity))
                    .limit(TOP_K)
                    .map(m -> m.keywordId)
                    .toList();
            long score = 0;
            if (!topKeywordIds.isEmpty()) {
                Set<UUID> mediaIds = new HashSet<>(
                        mediaKeywordRepository.findDistinctActiveMediaIdsByKeywordIds(topKeywordIds)
                );
                if (previousRunId != null && canonicalTagId != null) {
                    clusterRepository.findByRunIdAndCanonicalTagId(previousRunId, canonicalTagId)
                            .ifPresent(prevCluster -> mediaIds.addAll(
                                    tempLinkRepository.findDistinctActiveMediaIdsByClusterIdAndRunId(
                                            prevCluster.getClusterId(),
                                            previousRunId
                                    )
                            ));
                }
                score = mediaIds.size();
            }

            ClusterEntity cluster = new ClusterEntity();
            cluster.setClusterId(clusterId);
            cluster.setRunId(runId);
            cluster.setCanonicalTagId(canonicalTagId);
            cluster.setCanonicalMediaId(null);
            cluster.setSizeCount((int) score);
            cluster.setCreatedAt(now);
            cluster.setUpdatedAt(now);

            CategoryEntity categoryToSet = null;
            if (canonicalTagId != null) {
                log.info("Categorizing clusterId={} with canonicalTagId={}", cluster.getClusterId(), canonicalTagId);
                Optional<KeywordEntity> keywordOpt = keywordRepository.findById(canonicalTagId);
                if (keywordOpt.isPresent()) {
                    KeywordEntity keywordEntity = keywordOpt.get();
                    log.info("Found keywordEntity id={} value={}", keywordEntity.getKeywordId(), keywordEntity.getValue());
                    String categoryName = aiKeywordClient.categorizeKeyword(keywordEntity.getValue());
                    log.info("AI returned categoryName='{}' for keyword='{}'", categoryName, keywordEntity.getValue());

                    Optional<CategoryEntity> categoryOpt = categoryRepository.findByName(categoryName);
                    if (categoryOpt.isPresent()) {
                        categoryToSet = categoryOpt.get();
                    } else {
                        log.warn("Category '{}' not found in database. Defaulting to '미분류'.", categoryName);
                        categoryToSet = categoryRepository.findByName("미분류").orElse(null);
                    }
                } else {
                    log.warn("KeywordEntity not found for canonicalTagId={}. Cannot categorize clusterId={}.", canonicalTagId, cluster.getClusterId());
                    categoryToSet = categoryRepository.findByName("미분류").orElse(null);
                }
            } else {
                log.warn("canonicalTagId is null for clusterId={}. Setting category to '미분류'.", cluster.getClusterId());
                categoryToSet = categoryRepository.findByName("미분류").orElse(null);
            }

            if (categoryToSet != null) {
                log.info("Setting category id={} name='{}' for clusterId={}", categoryToSet.getCategoryId(), categoryToSet.getName(), cluster.getClusterId());
            } else {
                log.warn("Category could not be determined. Category will be null for clusterId={}", cluster.getClusterId());
            }
            cluster.setCategory(categoryToSet);

            clusterEntities.add(cluster);

            for (MemberScore member : bucket.members) {
                ClusterMemberEntity entity = new ClusterMemberEntity();
                entity.setClusterMembersId(UUID.randomUUID());
                entity.setClusterId(clusterId);
                entity.setKeywordId(member.keywordId);
                entity.setMemberScore(member.similarity);
                entity.setCreatedAt(now);
                entity.setUpdatedAt(now);
                memberEntities.add(entity);
            }
        }

        clusterRepository.saveAll(clusterEntities);
        clusterMemberRepository.saveAll(memberEntities);
        log.info("Clustering saved. groupId={}, runId={}, clusters={}, members={}",
                groupId, runId, clusterEntities.size(), memberEntities.size());

        GroupActiveRunEntity active = groupActiveRunRepository.findByGroupId(groupId)
                .orElseGet(() -> {
                    GroupActiveRunEntity created = new GroupActiveRunEntity();
                    created.setGroupActiveRunsId(UUID.randomUUID());
                    created.setGroupId(groupId);
                    created.setCreatedAt(now);
                    return created;
                });
        active.setActiveTagRunId(runId);
        active.setUpdatedAt(now);
        groupActiveRunRepository.save(active);

        if (previousRunId != null && !previousRunId.equals(runId)) {
            tempLinkRepository.deleteByRunId(previousRunId);
        }

        eventPublisher.publishEvent(new ClusteringStatusChangedEvent(
                groupId,
                "CLUSTERING_COMPLETED"
        ));
    }

    private List<ClusterBucket> fallbackSingletonClusters(UUID groupId) {
        List<KeywordEntity> keywords = keywordRepository.findByGroupId(groupId);
        List<ClusterBucket> buckets = new ArrayList<>();
        for (KeywordEntity keyword : keywords) {
            ClusterBucket bucket = new ClusterBucket();
            MemberScore member = new MemberScore(keyword.getKeywordId(), 1.0);
            bucket.members.add(member);
            bucket.canonicalKeywordId = keyword.getKeywordId();
            buckets.add(bucket);
        }
        return buckets;
    }

    private List<ClusterBucket> clusterByDbscan(List<EmbeddingItem> items) {
        try {
            double[][] data = new double[items.size()][];
            for (int i = 0; i < items.size(); i++) {
                data[i] = items.get(i).vector;
            }
            ArrayAdapterDatabaseConnection connection = new ArrayAdapterDatabaseConnection(data);
            Database database = new StaticArrayDatabase(connection, null);
            database.initialize();

            Relation<DoubleVector> relation = database.getRelation(TypeUtil.DOUBLE_VECTOR_FIELD);
            DBSCAN<DoubleVector> dbscan =
                    new DBSCAN<>(CosineDistanceFunction.STATIC, EPS, MIN_SAMPLES);
            Clustering<?> clustering = dbscan.run(database);
            DBIDRange range = (DBIDRange) relation.getDBIDs();

            List<ClusterBucket> clusters = new ArrayList<>();
            for (Cluster<?> cluster : clustering.getAllClusters()) {
                if (cluster.isNoise()) {
                    continue;
                }
                List<EmbeddingItem> members = new ArrayList<>();
                for (DBIDIter iter = cluster.getIDs().iter(); iter.valid(); iter.advance()) {
                    int index = range.getOffset(iter);
                    if (index >= 0 && index < items.size()) {
                        members.add(items.get(index));
                    }
                }
                if (members.size() < MIN_CLUSTER_SIZE) {
                    continue;
                }
                double[] centroid = centroid(members);
                ClusterBucket bucket = new ClusterBucket();
                for (EmbeddingItem member : members) {
                    double similarity = cosineSimilarity(centroid, member.vector);
                    bucket.members.add(new MemberScore(member.keywordId, similarity));
                }
                bucket.canonicalKeywordId = bucket.members.stream()
                        .max(Comparator.comparingDouble(m -> m.similarity))
                        .map(m -> m.keywordId)
                        .orElse(null);
                clusters.add(bucket);
            }
            return clusters;
        } catch (Exception e) {
            log.warn("DBSCAN clustering failed, fallback to singleton clusters.", e);
            return List.of();
        }
    }

    private double[] centroid(List<EmbeddingItem> items) {
        int dims = items.get(0).vector.length;
        double[] sum = new double[dims];
        for (EmbeddingItem item : items) {
            for (int i = 0; i < dims; i++) {
                sum[i] += item.vector[i];
            }
        }
        double[] centroid = new double[dims];
        for (int i = 0; i < dims; i++) {
            centroid[i] = sum[i] / items.size();
        }
        return centroid;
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

    private record EmbeddingItem(UUID keywordId, double[] vector) {}

    private static class ClusterBucket {
        private UUID canonicalKeywordId;
        private final List<MemberScore> members = new ArrayList<>();
    }

    private record MemberScore(UUID keywordId, double similarity) {}
}

