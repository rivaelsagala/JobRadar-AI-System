package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.notify.Notifier;
import com.agentai.lokerradar.notify.NotifyOutcome;
import com.agentai.lokerradar.source.RawJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

class PipelineServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final FakeChatModel chat = new FakeChatModel();
    private final FakeEmbeddingModel embeddings = new FakeEmbeddingModel();
    private final FakeNotifier notifier = new FakeNotifier();
    private final List<JobPosting> candidates = new ArrayList<>();
    private final FakeJobPostingStore store = new FakeJobPostingStore(candidates);

    private final Profile profile = JobPostingTestData.profile(List.of("java", "spring boot"), true, List.of());

    @Test
    void runsTheWholeFunnelAndNotifiesSurvivors() {
        candidates.add(posting(1L, "Senior Java Engineer", "Spring Boot", "Remote", true, "full_time"));
        candidates.add(posting(2L, "Account Executive", "Sales", "Berlin", false, "full_time"));
        candidates.add(posting(3L, "Java Developer", "java spring boot", "Worldwide", true, "full_time"));

        PipelineStats stats = pipeline().run();

        assertThat(stats.scanned()).isEqualTo(3);
        assertThat(stats.prefilterRejected()).isEqualTo(1);
        assertThat(stats.embedded()).isEqualTo(2);
        assertThat(stats.reranked()).isEqualTo(2);
        assertThat(stats.notified()).isEqualTo(2);
        assertThat(notifier.notifiedIds).containsExactly(1L, 3L);
        assertThat(store.rejectedIds).containsExactly(2L);
        assertThat(chat.calls).isEqualTo(2);
    }

    @Test
    void doesNotScanTheSameRejectedPostingAgain() {
        candidates.add(posting(1L, "Account Executive", "Sales", "Berlin", false, "full_time"));

        pipeline().run();
        PipelineStats second = pipeline().run();

        assertThat(second.scanned()).isZero();
        assertThat(second.prefilterRejected()).isZero();
        assertThat(store.rejectedIds).containsExactly(1L);
    }

    @Test
    void spendsNothingWhenEveryCandidateIsRejectedEarly() {
        candidates.add(posting(1L, "Account Executive", "Sales", "Berlin", false, "full_time"));

        PipelineStats stats = pipeline().run();

        assertThat(stats.prefilterRejected()).isEqualTo(1);
        assertThat(stats.embedded()).isZero();
        assertThat(stats.reranked()).isZero();
        assertThat(chat.calls).isZero();
        assertThat(embeddings.calls).isZero();
    }

    private PipelineService pipeline() {
        MatchProperties match = new MatchProperties(2, List.of(), true);
        Prefilter prefilter = new Prefilter(List.of(
                new SkillSignalRule(match), new LocationRule(), new EmploymentTypeRule(match)));
        EmbeddingService embeddingService = new EmbeddingService(
                embeddings, new InMemoryEmbeddingCache(), new EmbeddingProperties("test-embed"));
        Reranker reranker = new Reranker(
                chat,
                new InMemoryScoreCache(),
                new AiBudget(10, Clock.fixed(NOW, ZoneOffset.UTC)),
                new RerankProperties(true, 10, 20, "v1", "test-chat"),
                new tools.jackson.databind.ObjectMapper());
        VectorSearch search = (vector, limit) -> candidates.stream()
                .map(posting -> new VectorHit(posting.id(), 1.0))
                .limit(limit)
                .toList();

        return new PipelineService(
                store,
                new FakeProfileStore(profile),
                prefilter,
                embeddingService,
                search,
                reranker,
                notifier,
                new PipelineProperties(true, 50, 20),
                embeddings,
                new RerankProperties(true, 10, 20, "v1", "test-chat"),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static JobPosting posting(long id, String title, String description, String location,
                                      boolean remote, String employmentType) {
        RawJob raw = new RawJob("test", "ext-" + id, "https://x.test/" + id, title, "Acme", location,
                employmentType, remote, description, NOW);
        JobPosting posting = JobPosting.from(raw, "hash-" + id, NOW);
        TestIds.assign(posting, id);
        return posting;
    }

    private static final class FakeProfileStore implements ProfileStore {

        private final Profile profile;

        FakeProfileStore(Profile profile) {
            this.profile = profile;
        }

        @Override
        public Optional<Profile> active() {
            return Optional.of(profile);
        }

        @Override
        public Profile save(Profile profile) {
            return profile;
        }
    }

    private static final class FakeJobPostingStore implements JobPostingStore {

        private final List<JobPosting> candidates;
        private final Set<Long> rejected = new HashSet<>();
        private final List<Long> rejectedIds = new ArrayList<>();

        FakeJobPostingStore(List<JobPosting> candidates) {
            this.candidates = candidates;
        }

        @Override
        public void resetPrefilterMarks() {
            rejected.clear();
        }

        @Override
        public void markPrefilterRejected(long jobId, Instant rejectedAt) {
            rejected.add(jobId);
            rejectedIds.add(jobId);
        }

        @Override
        public boolean existsByUrl(String url) {
            return false;
        }

        @Override
        public boolean existsByContentHash(String contentHash) {
            return false;
        }

        @Override
        public void save(JobPosting posting) {
            // not exercised here
        }

        @Override
        public void touchLastSeen(String url, Instant seenAt) {
            // not exercised here
        }

        @Override
        public List<JobPosting> recent(int limit) {
            return candidates;
        }

        @Override
        public List<JobPosting> unscored(int limit, int profileVersion, String promptVersion) {
            return candidates.stream()
                    .filter(posting -> !rejected.contains(posting.id()))
                    .limit(limit)
                    .toList();
        }
    }

    private static final class FakeNotifier implements Notifier {

        private final List<Long> notifiedIds = new ArrayList<>();

        @Override
        public NotifyOutcome notify(JobPosting posting, ScoreResult score) {
            notifiedIds.add(posting.id());
            return NotifyOutcome.sent();
        }
    }

    private static final class FakeEmbeddingModel implements EmbeddingModel {

        private final float[] vector = {1.0f, 0.0f, 0.0f};
        private int calls;

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            calls++;
            return new EmbeddingResponse(List.of(new Embedding(vector, 0)));
        }

        @Override
        public float[] embed(Document document) {
            calls++;
            return vector;
        }
    }

    private static final class FakeChatModel implements ChatModel {

        private int calls;

        @Override
        public ChatResponse call(Prompt prompt) {
            calls++;
            return new ChatResponse(List.of(new Generation(new AssistantMessage("""
                    {"score": 90, "reasons": ["match"], "redFlags": [], "seniority": "senior", "recommend": true}
                    """))));
        }
    }

    private static final class InMemoryEmbeddingCache implements EmbeddingCache {

        private final Map<String, float[]> vectors = new HashMap<>();

        @Override
        public Optional<float[]> find(String contentHash) {
            return Optional.ofNullable(vectors.get(contentHash));
        }

        @Override
        public void store(long jobId, String contentHash, float[] vector, String model) {
            vectors.put(contentHash, vector);
        }
    }

    private static final class InMemoryScoreCache implements ScoreCache {

        private final Map<String, ScoreResult> scores = new HashMap<>();

        @Override
        public Optional<ScoreResult> find(long jobId, int profileVersion, String promptVersion) {
            return Optional.ofNullable(scores.get(jobId + "/" + promptVersion));
        }

        @Override
        public void store(long jobId, int profileVersion, String promptVersion, ScoreResult score, String model) {
            scores.put(jobId + "/" + promptVersion, score);
        }
    }
}
