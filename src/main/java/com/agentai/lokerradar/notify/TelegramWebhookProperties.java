package com.agentai.lokerradar.notify;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.telegram.webhook")
public record TelegramWebhookProperties(String secret) {
}
