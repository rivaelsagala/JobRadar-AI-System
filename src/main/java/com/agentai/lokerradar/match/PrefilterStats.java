package com.agentai.lokerradar.match;

import java.util.Map;

/** Funnel counts plus which rule rejected what, so thresholds are tuned from data. */
public record PrefilterStats(
        int scanned,
        int accepted,
        int rejected,
        Map<String, Integer> rejectionsByRule) {

    public PrefilterStats {
        rejectionsByRule = Map.copyOf(rejectionsByRule);
    }
}
