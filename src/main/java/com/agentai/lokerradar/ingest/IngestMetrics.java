package com.agentai.lokerradar.ingest;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** Thin wrapper so ingestion code never sprinkles MeterRegistry calls around. */
@Component
public class IngestMetrics {

    private static final String POSTINGS = "lokerradar.ingest.postings";
    private static final String RUN = "lokerradar.ingest.run";

    private final MeterRegistry registry;

    public IngestMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void recordRun(String source, IngestOutcome outcome, Duration duration) {
        count(source, "fetched", outcome.fetched());
        count(source, "inserted", outcome.inserted());
        count(source, "duplicated", outcome.duplicated());
        count(source, "failed", outcome.failed());
        registry.timer(RUN, "source", source).record(duration);
    }

    private void count(String source, String result, int amount) {
        registry.counter(POSTINGS, "source", source, "result", result).increment(amount);
    }
}
