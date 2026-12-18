package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.source.RawJob;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

class EmbeddingServiceTest {

    private static final float[] CACHED = {0.1f, 0.2f, 0.3f};

    private final InMemoryEmbeddingCache cache = new InMemoryEmbeddingCache();
    private final CountingEmbeddingModel model = new CountingEmbeddingModel();
    private final EmbeddingService service = new EmbeddingService(model, cache, new EmbeddingProperties("test-model"));

    @Test
    void reusesACachedVectorWithoutCallingTheModel() {
        cache.vectors.put("hash-1", CACHED);

        EmbeddingOutcome outcome = service.embed(posting(1L, "hash-1"));

        assertThat(outcome).isEqualTo(new EmbeddingOutcome(0, 1, 0));
        assertThat(model.calls).isZero();
    }

    @Test
    void callsTheModelOnceAndStoresTheResultForTheHash() {
        EmbeddingOutcome outcome = service.embed(posting(7L, "hash-7"));

        assertThat(outcome).isEqualTo(new EmbeddingOutcome(1, 0, 0));
        assertThat(model.calls).isEqualTo(1);
        assertThat(model.lastText).contains("Senior Java Engineer").contains("Spring Boot");
        assertThat(cache.stored).containsKey("hash-7");
        assertThat(cache.stored.get("hash-7")).isEqualTo(model.vector);
    }

    @Test
    void skipsAPostingThatWasNeverPersisted() {
        EmbeddingOutcome outcome = service.embed(posting(null, "hash-x"));

        assertThat(outcome).isEqualTo(new EmbeddingOutcome(0, 0, 1));
        assertThat(model.calls).isZero();
    }

    private static JobPosting posting(Long id, String contentHash) {
        RawJob raw = new RawJob("test", "ext", "https://x.test/" + contentHash, "Senior Java Engineer",
                "Acme", "Remote", "full_time", true, "Spring Boot and PostgreSQL", Instant.EPOCH);
        JobPosting posting = JobPosting.from(raw, contentHash, Instant.EPOCH);
        if (id != null) {
            TestIds.assign(posting, id);
        }
        return posting;
    }

    private static final class InMemoryEmbeddingCache implements EmbeddingCache {

        private final Map<String, float[]> vectors = new HashMap<>();
        private final Map<String, float[]> stored = new HashMap<>();

        @Override
        public Optional<float[]> find(String contentHash) {
            return Optional.ofNullable(vectors.get(contentHash));
        }

        @Override
        public void store(long jobId, String contentHash, float[] vector, String model) {
            stored.put(contentHash, vector);
            vectors.put(contentHash, vector);
        }
    }

    private static final class CountingEmbeddingModel implements EmbeddingModel {

        private final float[] vector = {0.4f, 0.5f, 0.6f};
        private int calls;
        private String lastText;

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            calls++;
            lastText = String.join("\n", request.getInstructions());
            return new EmbeddingResponse(List.of(new Embedding(vector, 0)));
        }

        @Override
        public float[] embed(Document document) {
            return vector;
        }
    }
}
