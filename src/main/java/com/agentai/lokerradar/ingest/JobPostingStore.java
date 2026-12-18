package com.agentai.lokerradar.ingest;

import java.time.Instant;
import java.util.List;

/** Persistence port for postings, so the ingest service stays testable without a database. */
public interface JobPostingStore {

    boolean existsByUrl(String url);

    boolean existsByContentHash(String contentHash);

    void save(JobPosting posting);

    /** Newest postings first, for reports and rescoring. */
    List<JobPosting> recent(int limit);

    /** Postings with no score for this profile/prompt version and not prefilter-rejected. */
    List<JobPosting> unscored(int limit, int profileVersion, String promptVersion);

    /** Clears old prefilter rejections so every posting is judged against the current profile. */
    void resetPrefilterMarks();

    /** Remembers that the prefilter rejected this posting, so it is never scanned again. */
    void markPrefilterRejected(long jobId, Instant rejectedAt);

    /** Bumps last_seen_at for a posting we already know. */
    void touchLastSeen(String url, Instant seenAt);
}
