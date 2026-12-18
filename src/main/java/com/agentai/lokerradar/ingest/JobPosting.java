package com.agentai.lokerradar.ingest;

import com.agentai.lokerradar.source.RawJob;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "job_posting")
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String source;

    @Column(name = "external_id", nullable = false)
    private String externalId;

    @Column(nullable = false, unique = true)
    private String url;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String company;

    private String location;

    @Column(name = "employment_type")
    private String employmentType;

    @Column(nullable = false)
    private boolean remote;

    @Column(nullable = false)
    private String description;

    @Column(name = "posted_at")
    private Instant postedAt;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "content_hash", nullable = false)
    private String contentHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private JobPostingStatus status;

    @Column(name = "canonical_id")
    private Long canonicalId;

    protected JobPosting() {
        // for JPA
    }

    public static JobPosting from(RawJob raw, String contentHash, Instant seenAt) {
        JobPosting posting = new JobPosting();
        posting.source = raw.source();
        posting.externalId = raw.externalId();
        posting.url = raw.url();
        posting.title = raw.title();
        posting.company = raw.company();
        posting.location = raw.location();
        posting.employmentType = raw.employmentType();
        posting.remote = raw.remote();
        posting.description = raw.description();
        posting.postedAt = raw.postedAt();
        posting.firstSeenAt = seenAt;
        posting.lastSeenAt = seenAt;
        posting.contentHash = contentHash;
        posting.status = JobPostingStatus.ACTIVE;
        return posting;
    }

    /** Same posting seen again: only the liveness marker moves. */
    public void markSeen(Instant seenAt) {
        this.lastSeenAt = seenAt;
    }

    public Long id() {
        return id;
    }

    public String source() {
        return source;
    }

    public String externalId() {
        return externalId;
    }

    public String url() {
        return url;
    }

    public String title() {
        return title;
    }

    public String company() {
        return company;
    }

    public String location() {
        return location;
    }

    public String employmentType() {
        return employmentType;
    }

    public boolean remote() {
        return remote;
    }

    public String description() {
        return description;
    }

    public Instant postedAt() {
        return postedAt;
    }

    public Instant firstSeenAt() {
        return firstSeenAt;
    }

    public Instant lastSeenAt() {
        return lastSeenAt;
    }

    public String contentHash() {
        return contentHash;
    }

    public JobPostingStatus status() {
        return status;
    }

    public Long canonicalId() {
        return canonicalId;
    }
}
