package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.match.Profile;
import com.agentai.lokerradar.match.ProfileStore;
import com.agentai.lokerradar.match.RerankProperties;
import com.agentai.lokerradar.match.ScoreCache;
import com.agentai.lokerradar.match.ScoreResult;
import com.agentai.lokerradar.notify.NotifyOutcome;
import com.agentai.lokerradar.notify.TelegramClient;
import com.agentai.lokerradar.notify.TelegramNotifier;
import com.agentai.lokerradar.notify.TelegramProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Manual notification trigger for already-scored postings, plus a channel smoke test. */
@RestController
@RequestMapping("/api/v1/admin")
class NotifyController {

    private final JobPostingStore postings;
    private final ProfileStore profiles;
    private final ScoreCache scores;
    private final RerankProperties rerankProperties;
    private final TelegramNotifier notifier;
    private final TelegramClient telegramClient;
    private final TelegramProperties telegramProperties;

    NotifyController(
            JobPostingStore postings,
            ProfileStore profiles,
            ScoreCache scores,
            RerankProperties rerankProperties,
            TelegramNotifier notifier,
            TelegramClient telegramClient,
            TelegramProperties telegramProperties) {
        this.postings = postings;
        this.profiles = profiles;
        this.scores = scores;
        this.rerankProperties = rerankProperties;
        this.notifier = notifier;
        this.telegramClient = telegramClient;
        this.telegramProperties = telegramProperties;
    }

    @PostMapping("/notify")
    ResponseEntity<NotifyReport> notify(@RequestParam(name = "limit", defaultValue = "20") int limit) {
        int bounded = Math.clamp(limit, 1, 200);
        Profile profile = profiles.active().orElseThrow(NoSuchElementException::new);

        int sent = 0;
        int below = 0;
        int quiet = 0;
        int duplicate = 0;
        int failed = 0;
        List<Line> lines = new ArrayList<>();

        for (JobPosting posting : postings.recent(bounded)) {
            Optional<ScoreResult> score = scores.find(
                    posting.id(), profile.version(), rerankProperties.promptVersion());
            if (score.isEmpty()) {
                continue;
            }

            NotifyOutcome outcome = notifier.notify(posting, score.get());
            switch (outcome.status()) {
                case SENT -> sent++;
                case BELOW_THRESHOLD -> below++;
                case QUIET_HOURS -> quiet++;
                case DUPLICATE -> duplicate++;
                case FAILED -> failed++;
            }
            lines.add(new Line(posting.id(), posting.title(), outcome.status().name(), outcome.detail()));
        }

        return ResponseEntity.ok(new NotifyReport(sent, below, quiet, duplicate, failed, lines));
    }

    @PostMapping("/notify/test")
    ResponseEntity<TestSend> test() {
        long messageId = telegramClient.sendMessage(
                telegramProperties.chatId(),
                "<b>LokerRadar</b>\nTes koneksi: kalau pesan ini masuk, kanal notifikasi sudah benar.",
                "{\"inline_keyboard\":[[{\"text\":\"OK\",\"callback_data\":\"noop:0\"}]]}");
        return ResponseEntity.ok(new TestSend(telegramProperties.chatId(), messageId));
    }

    record NotifyReport(int sent, int belowThreshold, int quietHours, int duplicate, int failed, List<Line> lines) {
    }

    record Line(Long jobId, String title, String status, String detail) {
    }

    record TestSend(String chatId, long messageId) {
    }
}
