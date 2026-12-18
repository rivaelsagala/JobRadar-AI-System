package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.match.PrefilterReport;
import com.agentai.lokerradar.match.PrefilterStats;
import com.agentai.lokerradar.match.Profile;
import com.agentai.lokerradar.match.ProfileStore;
import java.util.NoSuchElementException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only view of how many stored postings the prefilter keeps. No API cost. */
@RestController
@RequestMapping("/api/v1/admin")
class PrefilterController {

    private final JobPostingStore postings;
    private final ProfileStore profiles;
    private final PrefilterReport report;

    PrefilterController(JobPostingStore postings, ProfileStore profiles, PrefilterReport report) {
        this.postings = postings;
        this.profiles = profiles;
        this.report = report;
    }

    @GetMapping("/prefilter")
    ResponseEntity<PrefilterStats> stats(@RequestParam(name = "limit", defaultValue = "100") int limit) {
        int bounded = Math.clamp(limit, 1, 1000);
        Profile profile = profiles.active().orElseThrow(NoSuchElementException::new);
        return ResponseEntity.ok(report.summarize(postings.recent(bounded), profile));
    }
}
