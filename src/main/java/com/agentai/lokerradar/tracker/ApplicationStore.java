package com.agentai.lokerradar.tracker;

import java.time.Instant;
import java.util.Optional;

public interface ApplicationStore {

    Optional<Application> findByJobId(long jobId);

    Application save(Application application);

    void recordEvent(long applicationId, String fromStatus, String toStatus, Instant occurredAt);
}
