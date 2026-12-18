package com.agentai.lokerradar.match;

import java.util.Optional;

/** Scores are cached by {@code (job_id, profile_version, prompt_version)}. */
public interface ScoreCache {

    Optional<ScoreResult> find(long jobId, int profileVersion, String promptVersion);

    void store(long jobId, int profileVersion, String promptVersion, ScoreResult score, String model);
}
