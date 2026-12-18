package com.agentai.lokerradar.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = "lokerradar.ingest.enabled=false")
@Testcontainers
class TrackerIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16"));

    @Autowired
    private TrackerService tracker;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void writesAHistoryRowForEveryTransition() {
        jdbc.update("""
                insert into job_posting (id, source, external_id, url, title, company, description,
                                         content_hash, status)
                values (900, 'test', 'ext-900', 'https://x.test/900', 'Java Engineer', 'Acme',
                        'Spring Boot', 'hash-900', 'ACTIVE')
                """);

        tracker.moveTo(900L, ApplicationStatus.APPLIED);
        tracker.moveTo(900L, ApplicationStatus.INTERVIEW);

        List<String> history = jdbc.queryForList("""
                select coalesce(from_status, '') || '->' || to_status
                from application_event
                where application_id = (select id from application where job_id = 900)
                order by id
                """, String.class);

        assertThat(history).containsExactly("->APPLIED", "APPLIED->INTERVIEW");
    }
}
