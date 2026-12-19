package com.agentai.lokerradar.notify;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@Component
class TelegramBotClient implements TelegramClient {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotClient.class);

    private final TelegramProperties properties;
    private final RestClient client;

    TelegramBotClient(TelegramProperties properties) {
        this.properties = properties;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(15));

        this.client = RestClient.builder()
                .baseUrl(properties.apiUrl() + "/bot" + properties.token())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public long sendMessage(String chatId, String text, String inlineKeyboardJson) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("chat_id", chatId);
        body.put("text", text);
        body.put("parse_mode", "HTML");
        if (inlineKeyboardJson != null && !inlineKeyboardJson.isBlank() && !inlineKeyboardJson.trim().equals("{}")) {
            body.put("reply_markup", inlineKeyboardJson);
        }

        JsonNode response = client.post()
                .uri("/sendMessage")
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.path("ok").asBoolean(false)) {
            throw new IllegalStateException("telegram rejected the message: "
                    + (response == null ? "no response" : response.path("description").asString("")));
        }
        return response.path("result").path("message_id").asLong();
    }

    @Override
    public void answerCallbackQuery(String callbackQueryId, String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("callback_query_id", callbackQueryId);
        body.put("text", text);

        try {
            client.post()
                    .uri("/answerCallbackQuery")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RuntimeException failure) {
            // A stale callback id must not turn the webhook into a 500.
            log.warn("answerCallbackQuery failed: {}", failure.getMessage());
        }
    }
}
