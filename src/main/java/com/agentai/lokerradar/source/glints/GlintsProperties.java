package com.agentai.lokerradar.source.glints;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.source.glints")
public record GlintsProperties(String url) {
}
