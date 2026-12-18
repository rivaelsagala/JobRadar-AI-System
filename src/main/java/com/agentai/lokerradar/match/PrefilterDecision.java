package com.agentai.lokerradar.match;

import java.util.List;

/** What the prefilter decided, and which rule said what. Empty rejections means accepted. */
public record PrefilterDecision(boolean accepted, List<Rejection> rejections) {

    public PrefilterDecision {
        rejections = List.copyOf(rejections);
    }

    /** Convenience for callers that only need the human-readable text. */
    public List<String> reasons() {
        return rejections.stream().map(Rejection::reason).toList();
    }

    public record Rejection(String rule, String reason) {
    }
}
