package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Counts what a sample of stored postings does at the funnel entrance. */
@Component
public class PrefilterReport {

    private final Prefilter prefilter;

    public PrefilterReport(Prefilter prefilter) {
        this.prefilter = prefilter;
    }

    public PrefilterStats summarize(List<JobPosting> postings, Profile profile) {
        int accepted = 0;
        Map<String, Integer> byRule = new HashMap<>();

        for (JobPosting posting : postings) {
            PrefilterDecision decision = prefilter.evaluate(posting, profile);
            if (decision.accepted()) {
                accepted++;
                continue;
            }
            decision.rejections().forEach(rejection -> byRule.merge(rejection.rule(), 1, Integer::sum));
        }

        return new PrefilterStats(postings.size(), accepted, postings.size() - accepted, byRule);
    }
}
