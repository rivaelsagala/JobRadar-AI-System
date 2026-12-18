package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.source.RawJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

class RerankerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final String GOOD_JSON = """
            {"score": 82, "reasons": ["Spring Boot", "remote"], "redFlags": ["on-call rotation"],
             "seniority": "senior", "recommend": true}
            """;

    private final FakeChatModel chat = new FakeChatModel(GOOD_JSON);
    private final InMemoryScoreCache cache = new InMemoryScoreCache();
    private final RerankProperties properties = new RerankProperties(true, 2, 20, "v1", "test-model");
    private final Reranker reranker = new Reranker(chat, cache, new AiBudget(2, Clock.fixed(NOW, ZoneOffset.UTC)),
            properties, new tools.jackson.databind.ObjectMapper());

    private final Profile profile = JobPostingTestData.profile(List.of("java", "spring boot"), true, List.of());

    @Test
    void scoresAndStoresTheResult() {
        RerankOutcome outcome = reranker.score(posting(1L), profile);

        assertThat(outcome.status()).isEqualTo(RerankOutcome.Status.SCORED);
        assertThat(outcome.result().score()).isEqualTo(82);
        assertThat(outcome.result().reasons()).contains("Spring Boot");
        assertThat(outcome.result().seniority()).isEqualTo("senior");
        assertThat(outcome.result().recommend()).isTrue();
        assertThat(chat.calls).isEqualTo(1);
        assertThat(cache.stored).hasSize(1);
    }

    @Test
    void returnsACachedScoreWithoutSpendingBudget() {
        cache.vectors.put("1/v1", new ScoreResult(90, List.of("cached"), List.of(), "mid", true));

        RerankOutcome outcome = reranker.score(posting(1L), profile);

        assertThat(outcome.status()).isEqualTo(RerankOutcome.Status.CACHED);
        assertThat(outcome.result().score()).isEqualTo(90);
        assertThat(chat.calls).isZero();
    }

    @Test
    void stopsAtTheDailyBudget() {
        Reranker limited = new Reranker(chat, cache, new AiBudget(1, Clock.fixed(NOW, ZoneOffset.UTC)),
                properties, new tools.jackson.databind.ObjectMapper());

        assertThat(limited.score(posting(1L), profile).status()).isEqualTo(RerankOutcome.Status.SCORED);
        assertThat(limited.score(posting(2L), profile).status()).isEqualTo(RerankOutcome.Status.SKIPPED);
        assertThat(chat.calls).isEqualTo(1);
    }

    @Test
    void reportsMalformedModelOutputWithoutCaching() {
        FakeChatModel broken = new FakeChatModel("this is not json");
        Reranker failing = new Reranker(broken, cache, new AiBudget(2, Clock.fixed(NOW, ZoneOffset.UTC)),
                properties, new tools.jackson.databind.ObjectMapper());

        RerankOutcome outcome = failing.score(posting(1L), profile);

        assertThat(outcome.status()).isEqualTo(RerankOutcome.Status.FAILED);
        assertThat(outcome.error()).isNotBlank();
        assertThat(cache.stored).isEmpty();
    }

    @Test
    void clampsAScoreThatComesBackOutOfRange() {
        FakeChatModel wild = new FakeChatModel(GOOD_JSON.replace("82", "150"));
        Reranker clamping = new Reranker(wild, cache, new AiBudget(2, Clock.fixed(NOW, ZoneOffset.UTC)),
                properties, new tools.jackson.databind.ObjectMapper());

        assertThat(clamping.score(posting(1L), profile).result().score()).isEqualTo(100);
    }

    private static JobPosting posting(Long id) {
        RawJob raw = new RawJob("test", "ext-" + id, "https://x.test/" + id, "Senior Java Engineer",
                "Acme", "Remote", "full_time", true, "Spring Boot and PostgreSQL", NOW);
        JobPosting posting = JobPosting.from(raw, "hash-" + id, NOW);
        if (id != null) {
            TestIds.assign(posting, id);
        }
        return posting;
    }

    private static final class FakeChatModel implements ChatModel {

        private final String reply;
        private int calls;

        FakeChatModel(String reply) {
            this.reply = reply;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            calls++;
            List<Message> ignored = prompt.getInstructions();
            assertThat(ignored).isNotEmpty();
            return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
        }
    }

    private static final class InMemoryScoreCache implements ScoreCache {

        private final Map<String, ScoreResult> vectors = new HashMap<>();
        private final List<String> stored = new ArrayList<>();

        @Override
        public Optional<ScoreResult> find(long jobId, int profileVersion, String promptVersion) {
            return Optional.ofNullable(vectors.get(jobId + "/" + promptVersion));
        }

        @Override
        public void store(long jobId, int profileVersion, String promptVersion, ScoreResult score, String model) {
            vectors.put(jobId + "/" + promptVersion, score);
            stored.add(jobId + "/" + promptVersion);
        }
    }
}
