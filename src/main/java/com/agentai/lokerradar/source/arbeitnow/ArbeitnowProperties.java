package com.agentai.lokerradar.source.arbeitnow;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.source.arbeitnow")
public record ArbeitnowProperties(String url) {
}
