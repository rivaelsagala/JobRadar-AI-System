package com.agentai.lokerradar.tracker;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JpaApplicationStore implements ApplicationStore {

    private final ApplicationRepository repository;
    private final JdbcTemplate jdbc;

    JpaApplicationStore(ApplicationRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Application> findByJobId(long jobId) {
        return repository.findByJobId(jobId);
    }

    @Override
    public Application save(Application application) {
        return repository.save(application);
    }

    @Override
    public void recordEvent(long applicationId, String fromStatus, String toStatus, Instant occurredAt) {
        // The driver cannot infer a type for java.time.Instant; timestamptz wants an offset type.
        jdbc.update("""
                insert into application_event (application_id, from_status, to_status, occurred_at)
                values (?, ?, ?, ?)
                """,
                applicationId, fromStatus, toStatus,
                OffsetDateTime.ofInstant(occurredAt, ZoneOffset.UTC));
    }
}
