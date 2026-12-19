package com.agentai.lokerradar.notify;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.heartbeat")
public record HeartbeatProperties(boolean enabled) {
}
