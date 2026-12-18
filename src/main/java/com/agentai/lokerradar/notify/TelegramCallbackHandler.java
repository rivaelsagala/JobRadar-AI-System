package com.agentai.lokerradar.notify;

import com.agentai.lokerradar.tracker.Application;
import com.agentai.lokerradar.tracker.ApplicationStatus;
import com.agentai.lokerradar.tracker.TrackerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Turns inline-button callbacks into tracker transitions. Every callback gets an
 * answer, because Telegram keeps the phone spinner spinning until it does.
 */
@Service
public class TelegramCallbackHandler {

    private static final Logger log = LoggerFactory.getLogger(TelegramCallbackHandler.class);

    private final TrackerService tracker;
    private final TelegramClient client;

    public TelegramCallbackHandler(TrackerService tracker, TelegramClient client) {
        this.tracker = tracker;
        this.client = client;
    }

    public void handle(String callbackQueryId, String data) {
        try {
            CallbackData callback = CallbackData.parse(data);
            if (callback.ignore()) {
                client.answerCallbackQuery(callbackQueryId, "OK");
                return;
            }

            Application application = tracker.moveTo(callback.jobId(), callback.status());
            client.answerCallbackQuery(callbackQueryId, "Tersimpan: " + application.status());
        } catch (RuntimeException failure) {
            log.warn("telegram callback data={} failed: {}", data, failure.getMessage());
            client.answerCallbackQuery(callbackQueryId, "Gagal: " + failure.getMessage());
        }
    }

    record CallbackData(Action action, long jobId) {

        boolean ignore() {
            return action == Action.NOOP;
        }

        ApplicationStatus status() {
            return action == Action.SKIP ? ApplicationStatus.SKIPPED : ApplicationStatus.APPLIED;
        }

        static CallbackData parse(String data) {
            if (data == null) {
                throw new IllegalArgumentException("empty callback data");
            }
            String[] parts = data.split(":");
            if (parts.length != 2) {
                throw new IllegalArgumentException("unexpected callback data '" + data + "'");
            }
            Action action = Action.valueOf(parts[0].toUpperCase());
            long jobId = Long.parseLong(parts[1]);
            return new CallbackData(action, jobId);
        }
    }

    enum Action {
        APPLY,
        APPLIED,
        SKIP,
        NOOP
    }
}
