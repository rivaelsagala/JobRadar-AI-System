package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.JobPostingStatus;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class JobQueryController {

    private final JobQueryService query;

    JobQueryController(JobQueryService query) {
        this.query = query;
    }

    @GetMapping("/jobs")
    ResponseEntity<List<ScoredJob>> jobs(
            @RequestParam(name = "minScore", required = false) Integer minScore,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "limit", defaultValue = "20") int limit) {

        String normalizedStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                normalizedStatus = JobPostingStatus.valueOf(status.toUpperCase()).name();
            } catch (IllegalArgumentException unknown) {
                return ResponseEntity.badRequest().build();
            }
        }

        return ResponseEntity.ok(query.search(minScore, normalizedStatus, limit));
    }
}
