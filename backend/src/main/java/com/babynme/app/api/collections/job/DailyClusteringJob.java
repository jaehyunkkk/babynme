package com.babynme.app.api.collections.job;

import com.babynme.app.api.collections.service.ClusteringBatchService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DailyClusteringJob {
    private final ClusteringBatchService clusteringBatchService;

    public DailyClusteringJob(ClusteringBatchService clusteringBatchService) {
        this.clusteringBatchService = clusteringBatchService;
    }

    @Scheduled(cron = "0 0 0 * * *")
    public void run() {
        clusteringBatchService.runDailyTagClustering();
    }
}
