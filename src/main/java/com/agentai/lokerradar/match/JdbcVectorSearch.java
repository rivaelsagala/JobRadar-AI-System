package com.agentai.lokerradar.match;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcVectorSearch implements VectorSearch {

    private static final int MAX_LIMIT = 100;

    private final JdbcTemplate jdbc;

    JdbcVectorSearch(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VectorHit> topK(float[] vector, int limit) {
        int bounded = Math.clamp(limit, 1, MAX_LIMIT);
        String literal = Vectors.format(vector);

        return jdbc.query("""
                select e.job_id, 1 - (e.embedding <=> cast(? as vector)) as similarity
                from job_embedding e
                order by e.embedding <=> cast(? as vector)
                limit ?
                """,
                (rs, row) -> new VectorHit(rs.getLong("job_id"), rs.getDouble("similarity")),
                literal, literal, bounded);
    }
}
