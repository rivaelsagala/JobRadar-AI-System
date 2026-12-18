package com.agentai.lokerradar.match;

import java.util.Optional;

/**
 * Vector cache keyed by {@code content_hash}: unchanged text must never be
 * embedded twice.
 */
public interface EmbeddingCache {

    Optional<float[]> find(String contentHash);

    void store(long jobId, String contentHash, float[] vector, String model);
}
