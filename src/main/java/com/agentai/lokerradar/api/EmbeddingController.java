package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.match.EmbeddingOutcome;
import com.agentai.lokerradar.match.EmbeddingProperties;
import com.agentai.lokerradar.match.EmbeddingService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
class EmbeddingController {

    private final JobPostingStore postings;
    private final EmbeddingService embeddingService;
    private final EmbeddingProperties properties;

    EmbeddingController(
            JobPostingStore postings,
            EmbeddingService embeddingService,
            EmbeddingProperties properties) {
        this.postings = postings;
        this.embeddingService = embeddingService;
        this.properties = properties;
    }

    @PostMapping("/embed")
    ResponseEntity<EmbedReport> embed(@RequestParam(name = "limit", defaultValue = "50") int limit) {
        int bounded = Math.clamp(limit, 1, 500);
        int embedded = 0;
        int reused = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        for (JobPosting posting : postings.recent(bounded)) {
            try {
                EmbeddingOutcome outcome = embeddingService.embed(posting);
                embedded += outcome.embedded();
                reused += outcome.reused();
                skipped += outcome.skipped();
            } catch (RuntimeException failure) {
                errors.add(posting.id() + ": " + failure.getMessage());
            }
        }

        return ResponseEntity.ok(new EmbedReport(properties.model(), embedded, reused, skipped, errors));
    }

    record EmbedReport(String model, int embedded, int reused, int skipped, List<String> errors) {
    }
}
