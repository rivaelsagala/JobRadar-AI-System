package com.agentai.lokerradar.notify;

import com.agentai.lokerradar.ingest.IngestSummary;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Tells the owner the scheduler is alive on cycles that produced no new posting.
 * Respects quiet hours and can be switched off with {@code lokerradar.heartbeat.enabled}.
 */
@Service
public class Heartbeat {

    private static final Logger log = LoggerFactory.getLogger(Heartbeat.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final TelegramClient client;
    private final TelegramProperties telegramProperties;
    private final QuietHours quietHours;
    private final HeartbeatProperties properties;
    private final Clock clock;

    public Heartbeat(
            TelegramClient client,
            TelegramProperties telegramProperties,
            QuietHours quietHours,
            HeartbeatProperties properties,
            Clock clock) {
        this.client = client;
        this.telegramProperties = telegramProperties;
        this.quietHours = quietHours;
        this.properties = properties;
        this.clock = clock;
    }

    public boolean reportIfNothingNew(List<IngestSummary> summaries) {
        if (!properties.enabled()) {
            return false;
        }
        int inserted = summaries.stream().mapToInt(summary -> summary.outcome().inserted()).sum();
        if (inserted > 0) {
            return false;
        }
        if (quietHours.isQuiet(clock.instant())) {
            return false;
        }

        ZonedDateTime local = clock.instant().atZone(ZoneId.of(telegramProperties.timeZone()));
        String sources = summaries.stream()
                .map(summary -> summary.source() + " (fetched " + summary.outcome().fetched()
                        + ", baru " + summary.outcome().inserted() + ")")
                .collect(Collectors.joining(", "));

        String text = "<b>LokerRadar</b>\nTidak ada lowongan baru pada "
                + TIME.format(local) + " " + local.getZone().getId()
                + ".\nDicek: " + (sources.isBlank() ? "tidak ada sumber" : sources);

        try {
            client.sendMessage(telegramProperties.chatId(), text, null);
            log.info("heartbeat sent=true sources={}", sources.isBlank() ? "none" : sources);
            return true;
        } catch (RuntimeException failure) {
            log.warn("heartbeat sent=false error={}",
                    failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage());
            return false;
        }
    }
}
