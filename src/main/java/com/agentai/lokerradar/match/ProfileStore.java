package com.agentai.lokerradar.match;

import java.util.Optional;

/** Persistence port for the single active profile. */
public interface ProfileStore {

    Optional<Profile> active();

    Profile save(Profile profile);
}
