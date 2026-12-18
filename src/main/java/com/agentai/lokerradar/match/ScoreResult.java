package com.agentai.lokerradar.match;

import java.util.List;

/** Structured output required from the chat model, per ADR 0001. */
public record ScoreResult(
        int score,
        List<String> reasons,
        List<String> redFlags,
        String seniority,
        boolean recommend) {

    public ScoreResult {
        reasons = List.copyOf(reasons);
        redFlags = List.copyOf(redFlags);
        seniority = seniority == null ? "unknown" : seniority;
    }
}
