package com.agentai.lokerradar.match;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class JdbcScoreCache implements ScoreCache {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    JdbcScoreCache(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public Optional<ScoreResult> find(long jobId, int profileVersion, String promptVersion) {
        List<ScoreResult> rows = jdbc.query("""
                select score, reasons::text as reasons, red_flags::text as red_flags, seniority, recommend
                from job_score
                where job_id = ? and profile_version = ? and prompt_version = ?
                """,
                (rs, row) -> new ScoreResult(
                        rs.getInt("score"),
                        strings(rs.getString("reasons")),
                        strings(rs.getString("red_flags")),
                        rs.getString("seniority"),
                        rs.getBoolean("recommend")),
                jobId, profileVersion, promptVersion);

        return rows.stream().findFirst();
    }

    @Override
    public void store(long jobId, int profileVersion, String promptVersion, ScoreResult score, String model) {
        jdbc.update("""
                insert into job_score (job_id, profile_version, prompt_version, score, reasons, red_flags,
                                       seniority, recommend, model)
                values (?, ?, ?, ?, cast(? as jsonb), cast(? as jsonb), ?, ?, ?)
                on conflict (job_id, profile_version, prompt_version) do nothing
                """,
                jobId, profileVersion, promptVersion, score.score(),
                mapper.writeValueAsString(score.reasons()),
                mapper.writeValueAsString(score.redFlags()),
                score.seniority(), score.recommend(), model);
    }

    private List<String> strings(String json) {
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
