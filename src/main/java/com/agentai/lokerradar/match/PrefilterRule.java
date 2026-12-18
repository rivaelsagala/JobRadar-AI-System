package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.Optional;

/**
 * One deterministic check. Returning a reason instead of a boolean keeps the
 * rejection explainable, so the prefilter can be tuned from real data.
 */
public interface PrefilterRule {

    String name();

    Optional<String> rejection(JobPosting posting, Profile profile);
}
