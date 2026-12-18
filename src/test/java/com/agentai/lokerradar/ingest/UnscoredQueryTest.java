package com.agentai.lokerradar.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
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
class UnscoredQueryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16"));

    @Autowired
    private JobPostingStore store;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void unscoredSkipsPostingsThePrefilterAlreadyRejected() {
        insertPosting(951L, "hash-951");
        insertPosting(952L, "hash-952");

        store.markPrefilterRejected(951L, Instant.parse("2026-12-15T10:00:00Z"));

        List<Long> unscoredIds = store.unscored(50, 1, "v1").stream().map(JobPosting::id).toList();

        assertThat(unscoredIds).contains(952L).doesNotContain(951L);
        Boolean rejected = jdbc.queryForObject(
                "select prefilter_rejected from job_posting where id = 951", Boolean.class);
        assertThat(rejected).isTrue();
    }

    private void insertPosting(long id, String hash) {
        jdbc.update("""
                insert into job_posting (id, source, external_id, url, title, company, description,
                                         content_hash, status)
                values (?, 'test', ?, ?, 'Java Engineer', 'Acme', 'Spring Boot', ?, 'ACTIVE')
                """, id, "ext-" + id, "https://x.test/" + id, hash);
    }
}
