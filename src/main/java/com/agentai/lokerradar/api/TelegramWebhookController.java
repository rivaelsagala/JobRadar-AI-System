package com.agentai.lokerradar.api;

import com.agentai.lokerradar.notify.TelegramCallbackHandler;
import com.agentai.lokerradar.notify.TelegramWebhookProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Receives Telegram updates. Locked by the secret token Telegram echoes back, so
 * this endpoint is not an open door even though it lives outside /api/v1/admin.
 */
@RestController
@RequestMapping("/api/v1/telegram")
class TelegramWebhookController {

    private static final Logger log = LoggerFactory.getLogger(TelegramWebhookController.class);
    private static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";

    private final TelegramWebhookProperties properties;
    private final TelegramCallbackHandler callbackHandler;

    TelegramWebhookController(TelegramWebhookProperties properties, TelegramCallbackHandler callbackHandler) {
        this.properties = properties;
        this.callbackHandler = callbackHandler;
    }

    @PostMapping("/webhook")
    ResponseEntity<String> webhook(
            @RequestHeader(name = SECRET_HEADER, required = false) String secret,
            @RequestBody JsonNode update) {

        if (!secretMatches(secret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("unauthorized");
        }

        JsonNode callback = update.path("callback_query");
        if (!callback.isMissingNode()) {
            callbackHandler.handle(
                    callback.path("id").asString(),
                    callback.path("data").asString());
        } else {
            log.debug("ignored telegram update without a callback query");
        }

        return ResponseEntity.ok("ok");
    }

    private boolean secretMatches(String provided) {
        String expected = properties.secret();
        if (expected == null || expected.isBlank() || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }
}
