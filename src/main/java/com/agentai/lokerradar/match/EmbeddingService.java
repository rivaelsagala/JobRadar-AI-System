package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.Optional;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

/**
 * Embeds a posting once per {@code content_hash}. The HTTP call belongs to the
 * AI client bean; this class never talks to the network itself.
 */
@Service
public class EmbeddingService {

    private static final int MAX_TEXT_CHARS = 8_000;

    private final EmbeddingModel embeddingModel;
    private final EmbeddingCache cache;
    private final EmbeddingProperties properties;

    public EmbeddingService(
            EmbeddingModel embeddingModel, EmbeddingCache cache, EmbeddingProperties properties) {
        this.embeddingModel = embeddingModel;
        this.cache = cache;
        this.properties = properties;
    }

    public EmbeddingOutcome embed(JobPosting posting) {
        if (posting.id() == null) {
            return new EmbeddingOutcome(0, 0, 1);
        }

        Optional<float[]> cached = cache.find(posting.contentHash());
        if (cached.isPresent()) {
            return new EmbeddingOutcome(0, 1, 0);
        }

        float[] vector = embeddingModel.embed(textOf(posting));
        cache.store(posting.id(), posting.contentHash(), vector, properties.model());
        return new EmbeddingOutcome(1, 0, 0);
    }

    static String textOf(JobPosting posting) {
        String text = posting.title() + "\n" + posting.description();
        return text.length() > MAX_TEXT_CHARS ? text.substring(0, MAX_TEXT_CHARS) : text;
    }
}
