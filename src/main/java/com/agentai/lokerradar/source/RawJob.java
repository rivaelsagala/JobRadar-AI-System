package com.agentai.lokerradar.source;

import java.time.Instant;

/**
 * One posting exactly as a source reported it: no database identity, no score,
 * no normalization beyond what the adapter had to do to make sense of the feed.
 */
public record RawJob(
        String source,
        String externalId,
        String url,
        String title,
        String company,
        String location,
        String employmentType,
        boolean remote,
        String description,
        Instant postedAt) {
}
