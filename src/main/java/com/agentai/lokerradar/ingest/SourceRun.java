package com.agentai.lokerradar.ingest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Exactly one row per ingest attempt, failures included: the row is inserted
 * before the source is touched and closed afterwards.
 */
@Entity
@Table(name = "source_run")
public class SourceRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String source;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(nullable = false)
    private int fetched;

    @Column(nullable = false)
    private int inserted;

    @Column(nullable = false)
    private int duplicated;

    @Column(nullable = false)
    private int failed;

    private String error;

    protected SourceRun() {
        // for JPA
    }

    public static SourceRun start(String source, Instant startedAt) {
        SourceRun run = new SourceRun();
        run.source = source;
        run.startedAt = startedAt;
        return run;
    }

    public void finish(Instant finishedAt, IngestOutcome outcome, String error) {
        this.finishedAt = finishedAt;
        this.fetched = outcome.fetched();
        this.inserted = outcome.inserted();
        this.duplicated = outcome.duplicated();
        this.failed = outcome.failed();
        this.error = error;
    }

    public Long id() {
        return id;
    }

    public String source() {
        return source;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Instant finishedAt() {
        return finishedAt;
    }

    public int fetched() {
        return fetched;
    }

    public int inserted() {
        return inserted;
    }

    public int duplicated() {
        return duplicated;
    }

    public int failed() {
        return failed;
    }

    public String error() {
        return error;
    }
}
