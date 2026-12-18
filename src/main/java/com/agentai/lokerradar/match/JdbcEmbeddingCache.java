package com.agentai.lokerradar.match;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcEmbeddingCache implements EmbeddingCache {

    private final JdbcTemplate jdbc;

    JdbcEmbeddingCache(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<float[]> find(String contentHash) {
        List<String> rows = jdbc.queryForList("""
                select e.embedding::text
                from job_embedding e
                join job_posting p on p.id = e.job_id
                where p.content_hash = ?
                limit 1
                """, String.class, contentHash);

        return rows.stream().findFirst().map(Vectors::parse);
    }

    @Override
    public void store(long jobId, String contentHash, float[] vector, String model) {
        jdbc.update("""
                insert into job_embedding (job_id, embedding, model)
                values (?, cast(? as vector), ?)
                on conflict (job_id) do nothing
                """, jobId, Vectors.format(vector), model);
    }
}
