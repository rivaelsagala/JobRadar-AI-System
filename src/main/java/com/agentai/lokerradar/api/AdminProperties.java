package com.agentai.lokerradar.api;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.admin")
public record AdminProperties(String token) {
}
