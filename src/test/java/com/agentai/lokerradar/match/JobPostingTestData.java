package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.source.RawJob;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Shared fixture: real {@link JobPosting} instances, no persistence involved. */
final class JobPostingTestData {

    private JobPostingTestData() {
    }

    static JobPosting posting(
            String title, String description, String company, String location,
            boolean remote, String employmentType) {
        RawJob raw = new RawJob("test", "ext-1", "https://x.test/1", title, company, location,
                employmentType, remote, description, Instant.parse("2026-12-14T09:00:00Z"));
        return JobPosting.from(raw, "hash-1", Instant.parse("2026-12-15T10:00:00Z"));
    }

    static Profile profile(List<String> skills, boolean remoteOk, List<String> preferredLocations) {
        return Profile.of(new ProfileProperties("Backend engineer", skills, remoteOk, preferredLocations, null),
                Instant.parse("2026-12-15T10:00:00Z"));
    }
}
