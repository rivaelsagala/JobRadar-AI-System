package com.agentai.lokerradar.ingest;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaJobPostingStore implements JobPostingStore {

    private final JobPostingJpaRepository repository;

    JpaJobPostingStore(JobPostingJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByUrl(String url) {
        return repository.existsByUrl(url);
    }

    @Override
    public boolean existsByContentHash(String contentHash) {
        return repository.existsByContentHash(contentHash);
    }

    @Override
    public List<JobPosting> recent(int limit) {
        return repository.findAllByOrderByIdDesc(PageRequest.of(0, Math.max(1, limit)));
    }

    @Override
    public List<JobPosting> unscored(int limit, int profileVersion, String promptVersion) {
        return repository.findUnscored(Math.clamp(limit, 1, 500), profileVersion, promptVersion);
    }

    @Override
    @Transactional
    public void resetPrefilterMarks() {
        repository.resetPrefilterMarks();
    }

    @Override
    @Transactional
    public void markPrefilterRejected(long jobId, Instant rejectedAt) {
        repository.markPrefilterRejected(jobId, OffsetDateTime.ofInstant(rejectedAt, ZoneOffset.UTC));
    }

    @Override
    public void save(JobPosting posting) {
        repository.save(posting);
    }

    @Override
    @Transactional
    public void touchLastSeen(String url, Instant seenAt) {
        repository.markSeen(url, seenAt);
    }
}
