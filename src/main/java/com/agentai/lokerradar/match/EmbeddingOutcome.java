package com.agentai.lokerradar.match;

/** What happened to one posting at the embedding stage. */
public record EmbeddingOutcome(int embedded, int reused, int skipped) {
}
