package com.agentai.lokerradar.source.remotive;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.source.remotive")
public record RemotiveProperties(String url) {
}
