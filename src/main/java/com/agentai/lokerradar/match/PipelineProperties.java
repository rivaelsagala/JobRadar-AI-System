package com.agentai.lokerradar.match;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.pipeline")
public record PipelineProperties(boolean enabled, int batchSize, int topK) {

    public PipelineProperties {
        batchSize = Math.clamp(batchSize, 1, 500);
        topK = Math.clamp(topK, 1, 100);
    }
}
