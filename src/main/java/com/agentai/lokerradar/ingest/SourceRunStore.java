package com.agentai.lokerradar.ingest;

/** Persistence port for ingest runs: insert before work, close after it. */
public interface SourceRunStore {

    SourceRun start(SourceRun run);

    void finish(SourceRun run);
}
