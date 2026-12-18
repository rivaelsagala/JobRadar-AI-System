package com.agentai.lokerradar.notify;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.match.ScoreResult;
import java.time.Clock;
import org.springframework.stereotype.Service;

/**
 * Decides whether a scored posting deserves an alert: threshold first, then
 * quiet hours (urgent scores excepted), then the dedupe claim, and only then the
 * network call.
 */
@Service
public class TelegramNotifier implements Notifier {

    private final TelegramClient client;
    private final NotificationStore store;
    private final QuietHours quietHours;
    private final NotifyProperties notifyProperties;
    private final TelegramProperties telegramProperties;
    private final Clock clock;

    public TelegramNotifier(
            TelegramClient client,
            NotificationStore store,
            QuietHours quietHours,
            NotifyProperties notifyProperties,
            TelegramProperties telegramProperties,
            Clock clock) {
        this.client = client;
        this.store = store;
        this.quietHours = quietHours;
        this.notifyProperties = notifyProperties;
        this.telegramProperties = telegramProperties;
        this.clock = clock;
    }

    @Override
    public NotifyOutcome notify(JobPosting posting, ScoreResult score) {
        if (posting.id() == null) {
            return NotifyOutcome.failed("posting not persisted");
        }
        if (score.score() < notifyProperties.threshold()) {
            return NotifyOutcome.belowThreshold();
        }

        boolean urgent = score.score() >= notifyProperties.urgentScore();
        if (!urgent && quietHours.isQuiet(clock.instant())) {
            return NotifyOutcome.quietHours();
        }

        String chatId = telegramProperties.chatId();
        if (!store.claim(posting.id(), chatId, score.score())) {
            return NotifyOutcome.duplicate();
        }

        try {
            client.sendMessage(chatId, text(posting, score), keyboard(posting));
            return NotifyOutcome.sent();
        } catch (RuntimeException failure) {
            store.release(posting.id(), chatId);
            return NotifyOutcome.failed(failure.getMessage() == null
                    ? failure.getClass().getSimpleName()
                    : failure.getMessage());
        }
    }

    static String text(JobPosting posting, ScoreResult score) {
        StringBuilder body = new StringBuilder()
                .append("<b>").append(escape(posting.title())).append("</b>\n")
                .append(escape(posting.company()))
                .append(posting.location() == null ? "" : " · " + escape(posting.location()))
                .append(posting.remote() ? " · remote" : "")
                .append("\n\nSkor <b>").append(score.score()).append("</b>")
                .append(" · ").append(escape(score.seniority())).append("\n");

        for (String reason : score.reasons().stream().limit(3).toList()) {
            body.append("• ").append(escape(reason)).append("\n");
        }
        body.append("\n").append(escape(posting.url()));
        return body.toString();
    }

    static String keyboard(JobPosting posting) {
        long id = posting.id() == null ? 0L : posting.id();
        return """
                {"inline_keyboard":[[
                  {"text":"Apply","callback_data":"apply:%d"},
                  {"text":"Skip","callback_data":"skip:%d"},
                  {"text":"Applied","callback_data":"applied:%d"}
                ]]}""".formatted(id, id, id);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
