package com.agentai.lokerradar.match;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.embedding")
public record EmbeddingProperties(String model) {
}
