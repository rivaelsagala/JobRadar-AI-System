package com.agentai.lokerradar.tracker;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

/** Owns the only legal way to move an application: validated transition + history row. */
@Service
public class TrackerService {

    private final ApplicationStore store;
    private final Clock clock;

    public TrackerService(ApplicationStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    public Application moveTo(long jobId, ApplicationStatus next) {
        Instant now = clock.instant();
        Application application = store.findByJobId(jobId).orElse(null);
        String from = application == null ? null : application.status().name();

        if (application == null) {
            application = Application.newFor(jobId, now);
        }

        application.changeStatus(next, now);
        Application saved = store.save(application);
        store.recordEvent(saved.id(), from, next.name(), now);
        return saved;
    }
}
