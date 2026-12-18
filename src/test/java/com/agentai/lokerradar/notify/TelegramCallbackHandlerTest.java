package com.agentai.lokerradar.notify;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.tracker.Application;
import com.agentai.lokerradar.tracker.ApplicationStatus;
import com.agentai.lokerradar.tracker.ApplicationStore;
import com.agentai.lokerradar.tracker.TrackerService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TelegramCallbackHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final Store store = new Store();
    private final FakeTelegramClient client = new FakeTelegramClient();
    private final TelegramCallbackHandler handler = new TelegramCallbackHandler(
            new TrackerService(store, Clock.fixed(NOW, ZoneOffset.UTC)), client);

    @Test
    void applyMarksTheJobAsApplied() {
        handler.handle("cb-1", "apply:42");

        assertThat(store.byJobId.get(42L).status()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void skipMarksTheJobAsSkipped() {
        handler.handle("cb-1", "skip:42");

        assertThat(store.byJobId.get(42L).status()).isEqualTo(ApplicationStatus.SKIPPED);
    }

    @Test
    void garbageCallbackIsAnsweredButChangesNothing() {
        handler.handle("cb-1", "hello");

        assertThat(store.byJobId).isEmpty();
        assertThat(client.answers).hasSize(1);
        assertThat(client.answers.getFirst()).contains("Gagal");
    }

    @Test
    void illegalTransitionIsReportedNotCrashed() {
        handler.handle("cb-1", "applied:42");
        handler.handle("cb-2", "applied:42");

        assertThat(store.byJobId.get(42L).status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(client.answers.getLast()).contains("Gagal");
    }

    private static final class FakeTelegramClient implements TelegramClient {

        private final List<String> answers = new ArrayList<>();

        @Override
        public long sendMessage(String chatId, String text, String inlineKeyboardJson) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void answerCallbackQuery(String callbackQueryId, String text) {
            answers.add(text);
        }
    }

    private static final class Store implements ApplicationStore {

        private final Map<Long, Application> byJobId = new HashMap<>();

        @Override
        public Optional<Application> findByJobId(long jobId) {
            return Optional.ofNullable(byJobId.get(jobId));
        }

        @Override
        public Application save(Application application) {
            byJobId.put(application.jobId(), application);
            return application;
        }

        @Override
        public void recordEvent(long applicationId, String from, String to, Instant at) {
            // history not asserted here
        }
    }
}
