package com.agentai.lokerradar.match;

import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class JpaProfileStore implements ProfileStore {

    private final ProfileRepository repository;

    JpaProfileStore(ProfileRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Profile> active() {
        return repository.findFirstByOrderByVersionDesc();
    }

    @Override
    public Profile save(Profile profile) {
        return repository.save(profile);
    }
}
