package com.agentai.lokerradar.tracker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** The tracker row for one posting; transitions are validated on this object. */
@Entity
@Table(name = "application")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true)
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationStatus status;

    @Column(name = "applied_at")
    private Instant appliedAt;

    private String notes;

    @Column(name = "next_action_at")
    private Instant nextActionAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Application() {
        // for JPA
    }

    public static Application newFor(long jobId, Instant now) {
        Application application = new Application();
        application.jobId = jobId;
        application.status = ApplicationStatus.NEW;
        application.updatedAt = now;
        return application;
    }

    public void changeStatus(ApplicationStatus next, Instant now) {
        if (!status.canMoveTo(next)) {
            throw new IllegalApplicationTransition(status, next);
        }
        this.status = next;
        this.updatedAt = now;
        if (next == ApplicationStatus.APPLIED && appliedAt == null) {
            this.appliedAt = now;
        }
    }

    public Long id() {
        return id;
    }

    public Long jobId() {
        return jobId;
    }

    public ApplicationStatus status() {
        return status;
    }

    public Instant appliedAt() {
        return appliedAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public String notes() {
        return notes;
    }

    public Instant nextActionAt() {
        return nextActionAt;
    }
}
