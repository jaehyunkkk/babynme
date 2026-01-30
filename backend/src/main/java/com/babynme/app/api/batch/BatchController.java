package com.babynme.app.api.batch;

import com.babynme.app.api.batch.service.BatchTriggerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/batch")
public class BatchController {
    private final BatchTriggerService batchTriggerService;

    public BatchController(BatchTriggerService batchTriggerService) {
        this.batchTriggerService = batchTriggerService;
    }

    @PostMapping("/clustering/tags")
    public ResponseEntity<Void> runTagClustering() {
        batchTriggerService.runTagClustering();
        return ResponseEntity.accepted().build();
    }
}
