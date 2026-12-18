package com.agentai.lokerradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.ContentHasher;
import com.agentai.lokerradar.ingest.IngestMetrics;
import com.agentai.lokerradar.ingest.IngestService;
import com.agentai.lokerradar.ingest.IngestSummary;
import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.ingest.SourceRegistry;
import com.agentai.lokerradar.ingest.SourceRun;
import com.agentai.lokerradar.ingest.SourceRunStore;
import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.RawJob;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class AdminControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final InMemorySourceRunStore runs = new InMemorySourceRunStore();
    private final IngestService ingestService = new IngestService(
            new NoopJobPostingStore(), runs, new ContentHasher(), Clock.fixed(NOW, ZoneOffset.UTC), new IngestMetrics(new SimpleMeterRegistry()));
    private final AdminController controller = new AdminController(
            new SourceRegistry(List.of(source("remotive"))), ingestService);

    @Test
    void triggersTheRequestedSourceAndReturnsItsCounts() {
        ResponseEntity<IngestSummary> response = controller.ingest("remotive");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().source()).isEqualTo("remotive");
        assertThat(response.getBody().outcome().inserted()).isEqualTo(1);
        assertThat(runs.rows).hasSize(1);
    }

    @Test
    void answersNotFoundForAnUnknownSource() {
        ResponseEntity<IngestSummary> response = controller.ingest("jobstreet");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNull();
        assertThat(runs.rows).isEmpty();
    }

    private static JobSource source(String name) {
        List<RawJob> jobs = List.of(new RawJob(
                name, name + "-1", "https://x.test/" + name, "Java Engineer", "Acme", "Remote",
                "full_time", true, "Build services", NOW));
        return new JobSource() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<RawJob> fetch() {
                return jobs;
            }
        };
    }

    private static final class NoopJobPostingStore implements JobPostingStore {

        @Override
        public boolean existsByUrl(String url) {
            return false;
        }

        @Override
        public boolean existsByContentHash(String contentHash) {
            return false;
        }

        @Override
        public List<JobPosting> recent(int limit) {
            return List.of();
        }

        @Override
        public List<JobPosting> unscored(int limit, int profileVersion, String promptVersion) {
            return List.of();
        }

        @Override
        public void resetPrefilterMarks() {
            // not exercised here
        }

        @Override
        public void markPrefilterRejected(long jobId, Instant rejectedAt) {
            // not exercised here
        }

        @Override
        public void save(JobPosting posting) {
            // not inspected by this test
        }

        @Override
        public void touchLastSeen(String url, Instant seenAt) {
            // not exercised here
        }
    }

    private static final class InMemorySourceRunStore implements SourceRunStore {

        private final List<SourceRun> rows = new ArrayList<>();

        @Override
        public SourceRun start(SourceRun run) {
            rows.add(run);
            return run;
        }

        @Override
        public void finish(SourceRun run) {
            // rows holds the same instance
        }
    }
}
