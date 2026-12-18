package com.agentai.lokerradar.match;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Seeds version 1 of the profile from configuration, once. Restarts are no-ops. */
@Component
public class ProfileService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);

    private final ProfileStore store;
    private final ProfileProperties properties;
    private final Clock clock;

    public ProfileService(ProfileStore store, ProfileProperties properties, Clock clock) {
        this.store = store;
        this.properties = properties;
        this.clock = clock;
    }

    public Profile ensureProfile() {
        return store.active().orElseGet(this::seed);
    }

    /** Stores the next version; cached scores keyed by the old version stop matching. */
    public Profile update(ProfileProperties properties, String summary) {
        Profile current = ensureProfile();
        Profile next = Profile.of(properties, summary, current.version() + 1, clock.instant());
        return store.save(next);
    }

    @Override
    public void run(ApplicationArguments args) {
        Profile profile = ensureProfile();
        log.info("profile ready version={} skills={} remoteOk={}",
                profile.version(), profile.skills().size(), profile.remoteOk());
    }

    private Profile seed() {
        Profile seeded = store.save(Profile.of(properties, clock.instant()));
        log.info("seeded profile version=1 headline='{}'", seeded.headline());
        return seeded;
    }
}
