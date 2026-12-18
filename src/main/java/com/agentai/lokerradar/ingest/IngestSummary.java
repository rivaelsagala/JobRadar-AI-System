package com.agentai.lokerradar.ingest;

public record IngestSummary(String source, IngestOutcome outcome, String error) {
}
