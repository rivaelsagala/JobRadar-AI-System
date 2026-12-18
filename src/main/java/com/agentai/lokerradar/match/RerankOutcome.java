package com.agentai.lokerradar.match;

public record RerankOutcome(Status status, ScoreResult result, String error) {

    public enum Status {
        SCORED,
        CACHED,
        SKIPPED,
        FAILED
    }

    public static RerankOutcome scored(ScoreResult result) {
        return new RerankOutcome(Status.SCORED, result, null);
    }

    public static RerankOutcome cached(ScoreResult result) {
        return new RerankOutcome(Status.CACHED, result, null);
    }

    public static RerankOutcome skipped(String reason) {
        return new RerankOutcome(Status.SKIPPED, null, reason);
    }

    public static RerankOutcome failed(String error) {
        return new RerankOutcome(Status.FAILED, null, error);
    }
}
