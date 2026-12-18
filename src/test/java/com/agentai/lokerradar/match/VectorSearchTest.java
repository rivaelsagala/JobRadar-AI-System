package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPostingJpaRepository;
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
class VectorSearchTest {

    private static final int DIMENSIONS = 1536;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("pgvector/pgvector:pg16"));

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private VectorSearch vectorSearch;

    @Autowired
    private JobPostingJpaRepository postings;

    @Test
    void returnsTheNearestEmbeddingsInOrder() {
        insertPosting(1L, "hash-1");
        insertPosting(2L, "hash-2");
        insertPosting(3L, "hash-3");

        embed(1L, axis(0, 1.0f));
        embed(2L, axis(1, 1.0f));

        float[] almost = axis(0, 1.0f);
        almost[1] = 0.1f;
        embed(3L, almost);

        List<VectorHit> hits = vectorSearch.topK(axis(0, 1.0f), 2);

        assertThat(hits).extracting(VectorHit::jobId).containsExactly(1L, 3L);
        assertThat(hits.getFirst().similarity()).isGreaterThan(hits.getLast().similarity());
        assertThat(postings.count()).isEqualTo(3);
    }

    private void insertPosting(long id, String contentHash) {
        jdbc.update("""
                insert into job_posting (id, source, external_id, url, title, company, description,
                                         content_hash, status)
                values (?, 'test', ?, ?, 'Java Engineer', 'Acme', 'Spring Boot', ?, 'ACTIVE')
                """, id, "ext-" + id, "https://x.test/" + id, contentHash);
    }

    private void embed(long jobId, float[] vector) {
        jdbc.update("insert into job_embedding (job_id, embedding, model) values (?, cast(? as vector), 'test')",
                jobId, Vectors.format(vector));
    }

    private static float[] axis(int index, float value) {
        float[] vector = new float[DIMENSIONS];
        vector[index] = value;
        return vector;
    }
}
