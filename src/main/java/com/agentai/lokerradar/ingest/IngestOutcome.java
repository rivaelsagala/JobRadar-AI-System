package com.agentai.lokerradar.ingest;

public record IngestOutcome(int fetched, int inserted, int duplicated, int failed) {
}
