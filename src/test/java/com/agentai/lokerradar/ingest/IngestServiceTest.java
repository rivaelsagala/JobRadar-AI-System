package com.agentai.lokerradar.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.JobSourceException;
import com.agentai.lokerradar.source.RawJob;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IngestServiceTest {

    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");

    private final InMemoryJobPostingStore postings = new InMemoryJobPostingStore();
    private final InMemorySourceRunStore runs = new InMemorySourceRunStore();
    private final IngestService service =
            new IngestService(postings, runs, new ContentHasher(), Clock.fixed(START, ZoneOffset.UTC), new IngestMetrics(new SimpleMeterRegistry()));

    @Test
    void firstRunInsertsEveryPostingAndClosesTheRun() {
        IngestSummary summary = service.run(source("remotive", job("a", "https://x.test/a")));

        assertThat(summary.outcome()).isEqualTo(new IngestOutcome(1, 1, 0, 0));
        assertThat(summary.error()).isNull();
        assertThat(postings.byUrl).hasSize(1);
        assertThat(runs.rows).hasSize(1);
        assertThat(runs.rows.getFirst().finishedAt()).isEqualTo(START);
        assertThat(runs.rows.getFirst().inserted()).isEqualTo(1);
    }

    @Test
    void secondRunCountsDuplicatesByUrlWithoutInsertingAgain() {
        JobSource source = source("remotive", job("a", "https://x.test/a"));

        service.run(source);
        IngestSummary second = service.run(source);

        assertThat(second.outcome()).isEqualTo(new IngestOutcome(1, 0, 1, 0));
        assertThat(postings.byUrl).hasSize(1);
        assertThat(runs.rows).hasSize(2);
        assertThat(postings.byUrl.get("https://x.test/a").lastSeenAt()).isEqualTo(START);
    }

    @Test
    void duplicateByContentIsSkippedEvenWithADifferentUrl() {
        service.run(source("remotive", job("a", "https://x.test/a")));

        IngestSummary second = service.run(source("arbeitnow", job("b", "https://y.test/b")));

        assertThat(second.outcome()).isEqualTo(new IngestOutcome(1, 0, 1, 0));
        assertThat(postings.byUrl).hasSize(1);
    }

    @Test
    void failingSourceStillWritesExactlyOneRunWithTheError() {
        JobSource broken = new JobSource() {
            @Override
            public String name() {
                return "remotive";
            }

            @Override
            public List<RawJob> fetch() {
                throw new JobSourceException("remotive returned 503");
            }
        };

        assertThatCode(() -> service.run(broken)).doesNotThrowAnyException();

        IngestSummary summary = service.run(broken);

        assertThat(summary.outcome().failed()).isEqualTo(1);
        assertThat(summary.error()).contains("503");
        assertThat(runs.rows).hasSize(2);
        assertThat(runs.rows.getLast().error()).contains("503");
        assertThat(runs.rows.getLast().finishedAt()).isNotNull();
        assertThat(postings.byUrl).isEmpty();
    }

    private static JobSource source(String name, RawJob... jobs) {
        List<RawJob> all = List.of(jobs);
        return new JobSource() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<RawJob> fetch() {
                return all;
            }
        };
    }

    private static RawJob job(String externalId, String url) {
        return new RawJob(
                "remotive", externalId, url, "Java Engineer", "Acme", "Remote",
                "full_time", true, "Build services", Instant.parse("2026-12-14T09:00:00Z"));
    }

    private static final class InMemoryJobPostingStore implements JobPostingStore {

        private final Map<String, JobPosting> byUrl = new LinkedHashMap<>();

        @Override
        public boolean existsByUrl(String url) {
            return byUrl.containsKey(url);
        }

        @Override
        public boolean existsByContentHash(String contentHash) {
            return byUrl.values().stream().anyMatch(posting -> posting.contentHash().equals(contentHash));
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
            byUrl.put(posting.url(), posting);
        }

        @Override
        public void touchLastSeen(String url, Instant seenAt) {
            byUrl.get(url).markSeen(seenAt);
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
            // the same instance already lives in rows; a real store updates that row
        }
    }
}
