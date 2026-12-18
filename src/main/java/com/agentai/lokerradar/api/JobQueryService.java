package com.agentai.lokerradar.api;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Read-only view over postings joined with their newest score. */
@Service
public class JobQueryService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public JobQueryService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public List<ScoredJob> search(Integer minScore, String status, int limit) {
        StringBuilder sql = new StringBuilder("""
                select p.id, p.title, p.company, p.location, p.remote, p.status, p.url, p.first_seen_at,
                       s.score, s.reasons::text as reasons
                from job_posting p
                left join lateral (
                    select score, reasons from job_score
                    where job_id = p.id
                    order by scored_at desc, id desc
                    limit 1
                ) s on true
                where 1 = 1
                """);

        List<Object> params = new ArrayList<>();
        if (minScore != null) {
            sql.append(" and s.score >= ?");
            params.add(minScore);
        }
        if (status != null) {
            sql.append(" and p.status = ?");
            params.add(status);
        }
        sql.append(" order by s.score desc nulls last, p.first_seen_at desc limit ?");
        params.add(Math.clamp(limit, 1, 200));

        return jdbc.query(sql.toString(),
                (rs, row) -> new ScoredJob(
                        rs.getLong("id"),
                        rs.getString("title"),
                        rs.getString("company"),
                        rs.getString("location"),
                        rs.getBoolean("remote"),
                        rs.getString("status"),
                        rs.getObject("score") == null ? null : rs.getInt("score"),
                        reasons(rs.getString("reasons")),
                        rs.getString("url"),
                        rs.getTimestamp("first_seen_at").toInstant()),
                params.toArray());
    }

    private List<String> reasons(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        JsonNode node = mapper.readTree(json);
        List<String> values = new ArrayList<>();
        if (node.isArray()) {
            node.forEach(item -> {
                if (item.isString()) {
                    values.add(item.asString());
                }
            });
        }
        return values;
    }
}
