package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.match.Profile;
import com.agentai.lokerradar.match.ProfileStore;
import com.agentai.lokerradar.match.RerankOutcome;
import com.agentai.lokerradar.match.Reranker;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Manual rerank trigger. Each call spends budget, so the limit is small by default. */
@RestController
@RequestMapping("/api/v1/admin")
class RerankController {

    private final JobPostingStore postings;
    private final ProfileStore profiles;
    private final Reranker reranker;

    RerankController(JobPostingStore postings, ProfileStore profiles, Reranker reranker) {
        this.postings = postings;
        this.profiles = profiles;
        this.reranker = reranker;
    }

    @PostMapping("/rerank")
    ResponseEntity<RerankReport> rerank(@RequestParam(name = "limit", defaultValue = "5") int limit) {
        int bounded = Math.clamp(limit, 1, 50);
        Profile profile = profiles.active().orElseThrow(NoSuchElementException::new);

        int scored = 0;
        int cached = 0;
        int skipped = 0;
        int failed = 0;
        List<ScoreLine> lines = new ArrayList<>();

        for (JobPosting posting : postings.recent(bounded)) {
            RerankOutcome outcome = reranker.score(posting, profile);
            switch (outcome.status()) {
                case SCORED -> scored++;
                case CACHED -> cached++;
                case SKIPPED -> skipped++;
                case FAILED -> failed++;
            }
            lines.add(new ScoreLine(posting.id(), posting.title(), outcome.status().name(),
                    outcome.result() == null ? null : outcome.result().score(),
                    outcome.result() == null ? List.of() : outcome.result().reasons(),
                    outcome.error()));
        }

        return ResponseEntity.ok(new RerankReport(scored, cached, skipped, failed, lines));
    }

    record RerankReport(int scored, int cached, int skipped, int failed, List<ScoreLine> samples) {
    }

    record ScoreLine(Long jobId, String title, String status, Integer score, List<String> reasons, String error) {
    }
}
