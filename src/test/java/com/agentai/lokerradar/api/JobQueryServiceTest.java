package com.agentai.lokerradar.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
class JobQueryServiceTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16"));

    @Autowired
    private JobQueryService query;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void filtersByScoreAndStatusAndKeepsTheLatestScore() {
        insertPosting(801L, "Senior Java Engineer", "ACTIVE");
        insertPosting(802L, "Marketing Manager", "ACTIVE");
        insertPosting(803L, "Backend Engineer", "EXPIRED");

        insertScore(801L, 88, "old");
        insertScore(801L, 42, "new");
        insertScore(802L, 10, "only");
        insertScore(803L, 91, "high");

        List<ScoredJob> all = mine(query.search(null, null, 200));
        assertThat(all).hasSize(3);

        List<ScoredJob> above75 = mine(query.search(75, null, 200));
        assertThat(above75).extracting(ScoredJob::id).containsExactly(803L);

        List<ScoredJob> activeOnly = mine(query.search(null, "ACTIVE", 200));
        assertThat(activeOnly).extracting(ScoredJob::id).containsExactly(801L, 802L);

        ScoredJob newest = all.stream().filter(job -> job.id() == 801L).findFirst().orElseThrow();
        assertThat(newest.score()).isEqualTo(42);
        assertThat(newest.reasons()).containsExactly("new");
    }

    /** The context is shared between integration classes, so only trust our own ids. */
    private static List<ScoredJob> mine(List<ScoredJob> jobs) {
        return jobs.stream().filter(job -> job.id() >= 801 && job.id() <= 803).toList();
    }

    private void insertPosting(long id, String title, String status) {
        jdbc.update("""
                insert into job_posting (id, source, external_id, url, title, company, description,
                                         content_hash, status)
                values (?, 'test', ?, ?, ?, 'Acme', 'Spring Boot', ?, ?)
                """, id, "ext-" + id, "https://x.test/" + id, title, "hash-" + id, status);
    }

    private void insertScore(long jobId, int score, String reason) {
        jdbc.update("""
                insert into job_score (job_id, profile_version, prompt_version, score, reasons,
                                       red_flags, seniority, recommend, model, scored_at)
                values (?, 1, ?, ?, cast(? as jsonb), '[]'::jsonb, 'senior', true, 'test', ?)
                """, jobId, "v-" + reason, score, "[\"" + reason + "\"]",
                OffsetDateTime.now(ZoneOffset.UTC));
    }
}
