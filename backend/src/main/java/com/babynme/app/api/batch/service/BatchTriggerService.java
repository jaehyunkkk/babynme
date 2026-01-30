package com.babynme.app.api.batch.service;

import com.babynme.app.api.collections.service.ClusteringBatchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class BatchTriggerService {
    private static final Logger log = LoggerFactory.getLogger(BatchTriggerService.class);

    private final ClusteringBatchService clusteringBatchService;

    public BatchTriggerService(ClusteringBatchService clusteringBatchService) {
        this.clusteringBatchService = clusteringBatchService;
    }

    @Async
    public void runTagClustering() {
        long startedAt = System.currentTimeMillis();
        log.info("Manual clustering batch start.");
        try {
            clusteringBatchService.runDailyTagClustering();
            long elapsedMs = System.currentTimeMillis() - startedAt;
            log.info("Manual clustering batch end. elapsedMs={}", elapsedMs);
        } catch (Exception e) {
            long elapsedMs = System.currentTimeMillis() - startedAt;
            log.warn("Manual clustering batch failed. elapsedMs={}", elapsedMs, e);
        }
    }
}
