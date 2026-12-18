package com.agentai.lokerradar.ingest;

import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.RawJob;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * One source, one run: fetch, dedupe, persist, and always leave a closed
 * {@code source_run} behind. A failing source produces a recorded failure, not
 * an exception that kills the scheduler.
 */
@Service
public class IngestService {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final JobPostingStore postings;
    private final SourceRunStore runs;
    private final ContentHasher hasher;
    private final Clock clock;
    private final IngestMetrics metrics;

    public IngestService(
            JobPostingStore postings,
            SourceRunStore runs,
            ContentHasher hasher,
            Clock clock,
            IngestMetrics metrics) {
        this.postings = postings;
        this.runs = runs;
        this.hasher = hasher;
        this.clock = clock;
        this.metrics = metrics;
    }

    public IngestSummary run(JobSource source) {
        Instant startedAt = clock.instant();
        SourceRun run = runs.start(SourceRun.start(source.name(), startedAt));

        IngestOutcome outcome;
        String error = null;
        try {
            outcome = persist(source.fetch());
        } catch (RuntimeException failure) {
            error = failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
            outcome = new IngestOutcome(0, 0, 0, 1);
            log.warn("ingest source={} failed: {}", source.name(), error);
        }

        Instant finishedAt = clock.instant();
        run.finish(finishedAt, outcome, error);
        runs.finish(run);
        metrics.recordRun(source.name(), outcome, Duration.between(startedAt, finishedAt));

        log.info("ingest runId={} source={} fetched={} inserted={} duplicated={} failed={}",
                run.id(), source.name(), outcome.fetched(), outcome.inserted(),
                outcome.duplicated(), outcome.failed());

        return new IngestSummary(source.name(), outcome, error);
    }

    private IngestOutcome persist(List<RawJob> fetched) {
        int inserted = 0;
        int duplicated = 0;
        Instant now = clock.instant();

        for (RawJob raw : fetched) {
            String contentHash = hasher.hash(raw.title(), raw.company(), raw.location(), raw.description());

            if (postings.existsByUrl(raw.url())) {
                postings.touchLastSeen(raw.url(), now);
                duplicated++;
                continue;
            }
            if (postings.existsByContentHash(contentHash)) {
                duplicated++;
                continue;
            }

            postings.save(JobPosting.from(raw, contentHash, now));
            inserted++;
        }

        return new IngestOutcome(fetched.size(), inserted, duplicated, 0);
    }
}
