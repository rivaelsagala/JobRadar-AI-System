package com.agentai.lokerradar.common.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.ingest")
public record IngestProperties(
        boolean enabled,
        Duration interval,
        String userAgent,
        int retryAttempts,
        Duration retryBackoff) {

    public IngestProperties {
        retryAttempts = Math.max(1, retryAttempts);
        retryBackoff = retryBackoff == null ? Duration.ZERO : retryBackoff;
    }
}
