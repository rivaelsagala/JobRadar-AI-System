package com.agentai.lokerradar.ingest;

import org.springframework.stereotype.Component;

@Component
class JpaSourceRunStore implements SourceRunStore {

    private final SourceRunJpaRepository repository;

    JpaSourceRunStore(SourceRunJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public SourceRun start(SourceRun run) {
        return repository.save(run);
    }

    @Override
    public void finish(SourceRun run) {
        repository.save(run);
    }
}
