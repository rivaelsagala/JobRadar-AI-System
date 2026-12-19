package com.agentai.lokerradar.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.common.config.SourceSelectionProperties;
import com.agentai.lokerradar.match.PipelineProperties;
import com.agentai.lokerradar.notify.Heartbeat;
import com.agentai.lokerradar.notify.HeartbeatProperties;
import com.agentai.lokerradar.notify.QuietHours;
import com.agentai.lokerradar.notify.TelegramClient;
import com.agentai.lokerradar.notify.TelegramProperties;
import com.agentai.lokerradar.match.PipelineStats;
import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.RawJob;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class IngestSchedulerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final RecordingJobPostingStore postings = new RecordingJobPostingStore();
    private final RecordingSourceRunStore runs = new RecordingSourceRunStore();
    private final IngestService service =
            new IngestService(postings, runs, new ContentHasher(), Clock.fixed(NOW, ZoneOffset.UTC), new IngestMetrics(new SimpleMeterRegistry()));

    @Test
    void doesNothingWhenIngestIsDisabled() {
        IngestScheduler scheduler = scheduler(false, source("remotive", "https://x.test/a"));

        scheduler.poll();

        assertThat(runs.rows).isEmpty();
        assertThat(postings.saved).isEmpty();
    }

    @Test
    void runsEveryConfiguredSourceWhenEnabled() {
        IngestScheduler scheduler = scheduler(true,
                source("remotive", "https://x.test/a"),
                source("arbeitnow", "https://y.test/b"));

        scheduler.poll();

        assertThat(runs.rows).hasSize(2);
        assertThat(runs.rows).extracting(SourceRun::source).containsExactly("remotive", "arbeitnow");
        assertThat(postings.saved).hasSize(2);
    }

    @Test
    void sendsHeartbeatWhenNoNewPostingsWereFound() {
        List<String> sent = new ArrayList<>();
        IngestScheduler scheduler = scheduler(true, true, sent, source("glints", "https://x.test/a"));
        postings.seenUrls.add("https://x.test/a");

        scheduler.poll();

        assertThat(runs.rows).hasSize(1);
        assertThat(postings.saved).isEmpty();
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst()).contains("Tidak ada lowongan baru").contains("glints");
    }

    private IngestScheduler scheduler(boolean enabled, JobSource... sources) {
        return scheduler(enabled, false, new ArrayList<>(), sources);
    }

    private IngestScheduler scheduler(
            boolean enabled, boolean heartbeatEnabled, List<String> sentMessages, JobSource... sources) {
        IngestProperties properties =
                new IngestProperties(enabled, Duration.ofMinutes(15), "LokerRadar/test", 3, Duration.ZERO);
        TelegramProperties telegram = new TelegramProperties(
                "token", "chat", "https://telegram.test", "Asia/Jakarta",
                LocalTime.of(23, 0), LocalTime.of(7, 0));
        Heartbeat heartbeat = new Heartbeat(
                new TelegramClient() {
                    @Override
                    public long sendMessage(String chatId, String text, String inlineKeyboardJson) {
                        sentMessages.add(text);
                        return 1L;
                    }

                    @Override
                    public void answerCallbackQuery(String callbackQueryId, String text) {
                        // unused
                    }
                },
                telegram,
                new QuietHours(ZoneId.of("Asia/Jakarta"), LocalTime.of(23, 0), LocalTime.of(7, 0)),
                new HeartbeatProperties(heartbeatEnabled),
                Clock.fixed(NOW, ZoneOffset.UTC));
        return new IngestScheduler(service, properties, List.of(sources),
                () -> new PipelineStats(0, 0, 0, 0, 0, 0, 0),
                new PipelineProperties(false, 50, 20),
                new SourceSelectionProperties(List.of()),
                heartbeat);
    }

    private static JobSource source(String name, String url) {
        List<RawJob> jobs = List.of(new RawJob(
                name, name + "-1", url, "Java Engineer", "Acme", "Remote",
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

    private static final class RecordingJobPostingStore implements JobPostingStore {

        private final List<JobPosting> saved = new ArrayList<>();
        private final List<String> seenUrls = new ArrayList<>();

        @Override
        public boolean existsByUrl(String url) {
            return seenUrls.contains(url);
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
            saved.add(posting);
            seenUrls.add(posting.url());
        }

        @Override
        public void touchLastSeen(String url, Instant seenAt) {
            // not exercised here
        }
    }

    private static final class RecordingSourceRunStore implements SourceRunStore {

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
