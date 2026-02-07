package com.babynme.app.api.collections.job;

import com.babynme.app.api.collections.service.ClusteringBatchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DailyClusteringJob {
    private static final Logger log = LoggerFactory.getLogger(DailyClusteringJob.class);
    private final ClusteringBatchService clusteringBatchService;

    public DailyClusteringJob(ClusteringBatchService clusteringBatchService) {
        this.clusteringBatchService = clusteringBatchService;
    }

//    @Scheduled(cron = "0 07 17 * * *", zone = "Asia/Seoul")
//    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void run() {
        log.info("Daily clustering job started.");
        clusteringBatchService.runDailyTagClustering();
        log.info("Daily clustering job completed.");
    }
}
