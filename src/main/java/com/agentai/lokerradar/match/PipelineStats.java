package com.agentai.lokerradar.match;

public record PipelineStats(
        int scanned,
        int prefilterRejected,
        int embedded,
        int reranked,
        int cached,
        int skippedBudget,
        int notified) {

    static PipelineStats empty() {
        return new PipelineStats(0, 0, 0, 0, 0, 0, 0);
    }
}
