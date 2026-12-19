package com.agentai.lokerradar.notify;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.IngestOutcome;
import com.agentai.lokerradar.ingest.IngestSummary;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HeartbeatTest {

    private static final Instant NOON = Instant.parse("2026-12-19T05:00:00Z");
    private static final Instant NIGHT = Instant.parse("2026-12-19T20:00:00Z");

    private final FakeClient client = new FakeClient();

    @Test
    void sendsAMessageWhenTheCycleFoundNothingNew() {
        Heartbeat heartbeat = heartbeat(NOON, true);

        boolean sent = heartbeat.reportIfNothingNew(List.of(
                new IngestSummary("glints", new IngestOutcome(10, 0, 10, 0), null)));

        assertThat(sent).isTrue();
        assertThat(client.messages).hasSize(1);
        assertThat(client.messages.getFirst())
                .contains("Tidak ada lowongan baru")
                .contains("glints")
                .contains("fetched 10");
    }

    @Test
    void staysSilentWhenThereWereNewPostings() {
        Heartbeat heartbeat = heartbeat(NOON, true);

        boolean sent = heartbeat.reportIfNothingNew(List.of(
                new IngestSummary("glints", new IngestOutcome(10, 3, 7, 0), null)));

        assertThat(sent).isFalse();
        assertThat(client.messages).isEmpty();
    }

    @Test
    void respectsQuietHours() {
        Heartbeat heartbeat = heartbeat(NIGHT, true);

        boolean sent = heartbeat.reportIfNothingNew(List.of(
                new IngestSummary("glints", new IngestOutcome(10, 0, 10, 0), null)));

        assertThat(sent).isFalse();
        assertThat(client.messages).isEmpty();
    }

    @Test
    void canBeSwitchedOff() {
        Heartbeat heartbeat = heartbeat(NOON, false);

        assertThat(heartbeat.reportIfNothingNew(List.of(
                new IngestSummary("glints", new IngestOutcome(0, 0, 0, 1), "boom")))).isFalse();
        assertThat(client.messages).isEmpty();
    }

    @Test
    void returnsFalseWithoutThrowingWhenTelegramFails() {
        TelegramProperties telegram = new TelegramProperties(
                "token", "chat-1", "https://telegram.test", "Asia/Jakarta",
                LocalTime.of(23, 0), LocalTime.of(7, 0));
        Heartbeat heartbeat = new Heartbeat(
                new TelegramClient() {
                    @Override
                    public long sendMessage(String chatId, String text, String inlineKeyboardJson) {
                        throw new IllegalStateException("telegram down");
                    }

                    @Override
                    public void answerCallbackQuery(String callbackQueryId, String text) {
                        // unused
                    }
                },
                telegram,
                new QuietHours(ZoneId.of("Asia/Jakarta"), LocalTime.of(23, 0), LocalTime.of(7, 0)),
                new HeartbeatProperties(true),
                Clock.fixed(NOON, ZoneOffset.UTC));

        boolean sent = heartbeat.reportIfNothingNew(List.of(
                new IngestSummary("glints", new IngestOutcome(0, 0, 0, 0), null)));

        assertThat(sent).isFalse();
    }

    private Heartbeat heartbeat(Instant now, boolean enabled) {
        TelegramProperties telegram = new TelegramProperties(
                "token", "chat-1", "https://telegram.test", "Asia/Jakarta",
                LocalTime.of(23, 0), LocalTime.of(7, 0));
        return new Heartbeat(
                client, telegram,
                new QuietHours(ZoneId.of("Asia/Jakarta"), LocalTime.of(23, 0), LocalTime.of(7, 0)),
                new HeartbeatProperties(enabled),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private static final class FakeClient implements TelegramClient {

        private final List<String> messages = new ArrayList<>();

        @Override
        public long sendMessage(String chatId, String text, String inlineKeyboardJson) {
            messages.add(text);
            return 1L;
        }

        @Override
        public void answerCallbackQuery(String callbackQueryId, String text) {
            // unused
        }
    }
}
