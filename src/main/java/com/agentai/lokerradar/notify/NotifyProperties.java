package com.agentai.lokerradar.notify;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.notify")
public record NotifyProperties(int threshold, int urgentScore) {
}
