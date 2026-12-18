package com.agentai.lokerradar.match;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.rerank")
public record RerankProperties(
        boolean enabled,
        int dailyBudget,
        int topK,
        String promptVersion,
        String model) {

    public RerankProperties {
        dailyBudget = Math.max(0, dailyBudget);
        topK = Math.max(1, topK);
        promptVersion = promptVersion == null ? "v1" : promptVersion;
        model = model == null ? "" : model;
    }
}
