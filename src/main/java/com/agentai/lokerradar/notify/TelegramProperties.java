package com.agentai.lokerradar.notify;

import java.time.LocalTime;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.telegram")
public record TelegramProperties(
        String token,
        String chatId,
        String apiUrl,
        String timeZone,
        LocalTime quietFrom,
        LocalTime quietTo) {
}
