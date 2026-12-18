package com.agentai.lokerradar.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class IngestMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final IngestMetrics metrics = new IngestMetrics(registry);

    @Test
    void countsInsertedDuplicatedAndFailedPerSource() {
        metrics.recordRun("remotive", new IngestOutcome(10, 7, 3, 0), Duration.ofMillis(250));
        metrics.recordRun("arbeitnow", new IngestOutcome(5, 0, 0, 1), Duration.ofMillis(500));

        assertThat(counter("remotive", "inserted")).isEqualTo(7.0);
        assertThat(counter("remotive", "duplicated")).isEqualTo(3.0);
        assertThat(counter("arbeitnow", "failed")).isEqualTo(1.0);
        assertThat(counter("arbeitnow", "inserted")).isZero();
    }

    @Test
    void timesEachRunPerSource() {
        metrics.recordRun("remotive", new IngestOutcome(1, 1, 0, 0), Duration.ofMillis(250));

        assertThat(registry.find("lokerradar.ingest.run").tag("source", "remotive").timer().count())
                .isEqualTo(1);
    }

    private double counter(String source, String result) {
        return registry.find("lokerradar.ingest.postings")
                .tags("source", source, "result", result)
                .counter()
                .count();
    }
}
