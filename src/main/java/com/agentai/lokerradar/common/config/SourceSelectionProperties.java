package com.agentai.lokerradar.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Which adapters the scheduler polls. Empty means all registered adapters. */
@ConfigurationProperties("lokerradar.sources")
public record SourceSelectionProperties(List<String> enabled) {

    public SourceSelectionProperties {
        enabled = enabled == null ? List.of() : List.copyOf(enabled);
    }

    public boolean allows(String name) {
        return enabled.isEmpty() || enabled.contains(name);
    }
}
