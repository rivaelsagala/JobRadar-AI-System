package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.match.Pipeline;
import com.agentai.lokerradar.match.PipelineStats;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Throws away old prefilter marks and re-runs the funnel against the current profile version. */
@RestController
@RequestMapping("/api/v1/admin")
class RescoreController {

    private final JobPostingStore postings;
    private final Pipeline pipeline;

    RescoreController(JobPostingStore postings, Pipeline pipeline) {
        this.postings = postings;
        this.pipeline = pipeline;
    }

    @PostMapping("/rescore")
    ResponseEntity<PipelineStats> rescore() {
        postings.resetPrefilterMarks();
        return ResponseEntity.ok(pipeline.run());
    }
}
