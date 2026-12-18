package com.agentai.lokerradar.api;

import java.time.Instant;
import java.util.List;

/** One posting as the query API shows it: posting fields plus its latest score. */
public record ScoredJob(
        long id,
        String title,
        String company,
        String location,
        boolean remote,
        String status,
        Integer score,
        List<String> reasons,
        String url,
        Instant firstSeenAt) {

    public ScoredJob {
        reasons = List.copyOf(reasons);
    }
}
