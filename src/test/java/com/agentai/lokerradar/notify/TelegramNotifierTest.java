package com.agentai.lokerradar.notify;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.match.ScoreResult;
import com.agentai.lokerradar.source.RawJob;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TelegramNotifierTest {

    private static final Instant NOON = Instant.parse("2026-12-15T05:00:00Z");
    private static final Instant NIGHT = Instant.parse("2026-12-15T20:00:00Z");

    private final FakeTelegramClient client = new FakeTelegramClient();
    private final InMemoryNotificationStore store = new InMemoryNotificationStore();

    @Test
    void sendsAnAlertAboveTheThreshold() {
        TelegramNotifier notifier = notifier(NOON);

        NotifyOutcome outcome = notifier.notify(posting(1L), score(80));

        assertThat(outcome.status()).isEqualTo(NotifyOutcome.Status.SENT);
        assertThat(client.sent).hasSize(1);
        assertThat(client.sent.getFirst())
                .contains("Senior Java Engineer")
                .contains("Acme")
                .contains("80")
                .contains("https://x.test/1");
        assertThat(client.keyboards.getFirst()).contains("Apply").contains("callback_data");
        assertThat(store.claimed).contains("1/chat-1");
    }

    @Test
    void staysQuietBelowTheThreshold() {
        NotifyOutcome outcome = notifier(NOON).notify(posting(1L), score(60));

        assertThat(outcome.status()).isEqualTo(NotifyOutcome.Status.BELOW_THRESHOLD);
        assertThat(client.sent).isEmpty();
        assertThat(store.claimed).isEmpty();
    }

    @Test
    void suppressesNormalScoresDuringQuietHours() {
        NotifyOutcome outcome = notifier(NIGHT).notify(posting(1L), score(80));

        assertThat(outcome.status()).isEqualTo(NotifyOutcome.Status.QUIET_HOURS);
        assertThat(client.sent).isEmpty();
    }

    @Test
    void letsAnUrgentScoreThroughQuietHours() {
        NotifyOutcome outcome = notifier(NIGHT).notify(posting(1L), score(95));

        assertThat(outcome.status()).isEqualTo(NotifyOutcome.Status.SENT);
        assertThat(client.sent).hasSize(1);
    }

    @Test
    void neverSendsTheSameJobTwice() {
        TelegramNotifier notifier = notifier(NOON);
        notifier.notify(posting(1L), score(80));

        NotifyOutcome second = notifier.notify(posting(1L), score(80));

        assertThat(second.status()).isEqualTo(NotifyOutcome.Status.DUPLICATE);
        assertThat(client.sent).hasSize(1);
    }

    @Test
    void releasesTheClaimWhenTelegramRejectsTheMessage() {
        client.failure = new IllegalStateException("telegram 400");
        TelegramNotifier notifier = notifier(NOON);

        NotifyOutcome outcome = notifier.notify(posting(1L), score(80));

        assertThat(outcome.status()).isEqualTo(NotifyOutcome.Status.FAILED);
        assertThat(store.claimed).isEmpty();
        assertThat(store.released).contains("1/chat-1");
    }

    private TelegramNotifier notifier(Instant now) {
        TelegramProperties telegram = new TelegramProperties(
                "test-token", "chat-1", "https://telegram.test",
                "Asia/Jakarta", LocalTime.of(23, 0), LocalTime.of(7, 0));
        return new TelegramNotifier(client, store,
                new QuietHours(ZoneId.of(telegram.timeZone()), telegram.quietFrom(), telegram.quietTo()),
                new NotifyProperties(75, 90), telegram, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static JobPosting posting(Long id) {
        RawJob raw = new RawJob("test", "ext-1", "https://x.test/1", "Senior Java Engineer",
                "Acme", "Remote", "full_time", true, "Spring Boot", NOON);
        JobPosting posting = JobPosting.from(raw, "hash-1", NOON);
        try {
            var field = JobPosting.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(posting, id);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
        return posting;
    }

    private static ScoreResult score(int value) {
        return new ScoreResult(value, List.of("Spring Boot", "remote"), List.of(), "senior", true);
    }

    private static final class FakeTelegramClient implements TelegramClient {

        private final List<String> sent = new ArrayList<>();
        private final List<String> keyboards = new ArrayList<>();
        private RuntimeException failure;

        @Override
        public long sendMessage(String chatId, String text, String inlineKeyboardJson) {
            if (failure != null) {
                throw failure;
            }
            sent.add(text);
            keyboards.add(inlineKeyboardJson);
            return 42L;
        }

        @Override
        public void answerCallbackQuery(String callbackQueryId, String text) {
            // not exercised here
        }
    }

    private static final class InMemoryNotificationStore implements NotificationStore {

        private final Set<String> claimed = new HashSet<>();
        private final List<String> released = new ArrayList<>();

        @Override
        public boolean claim(long jobId, String chatId, int score) {
            return claimed.add(jobId + "/" + chatId);
        }

        @Override
        public void release(long jobId, String chatId) {
            claimed.remove(jobId + "/" + chatId);
            released.add(jobId + "/" + chatId);
        }
    }
}
