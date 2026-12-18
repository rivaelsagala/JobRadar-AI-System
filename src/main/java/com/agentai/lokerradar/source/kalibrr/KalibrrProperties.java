package com.agentai.lokerradar.source.kalibrr;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.source.kalibrr")
public record KalibrrProperties(String url) {
}
