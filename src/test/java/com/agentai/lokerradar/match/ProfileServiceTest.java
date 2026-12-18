package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProfileServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final InMemoryProfileStore store = new InMemoryProfileStore();
    private final ProfileProperties properties =
            new ProfileProperties("Backend engineer", List.of("java", "spring boot"), true, List.of(), null);
    private final ProfileService service =
            new ProfileService(store, properties, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void seedsVersionOneFromConfigurationWhenTheTableIsEmpty() {
        Profile profile = service.ensureProfile();

        assertThat(profile.version()).isEqualTo(1);
        assertThat(profile.headline()).isEqualTo("Backend engineer");
        assertThat(profile.skills()).containsExactly("java", "spring boot");
        assertThat(profile.remoteOk()).isTrue();
        assertThat(profile.updatedAt()).isEqualTo(NOW);
        assertThat(store.saves).isEqualTo(1);
    }

    @Test
    void updateStoresTheNextVersionAndKeepsTheSummary() {
        Profile first = service.ensureProfile();
        Profile next = service.update(
                new ProfileProperties("Backend Engineer", List.of("java", "go"), false, List.of("Jakarta"), null),
                "ringkasan baru");

        assertThat(next.version()).isEqualTo(first.version() + 1);
        assertThat(next.headline()).isEqualTo("Backend Engineer");
        assertThat(next.summary()).isEqualTo("ringkasan baru");
        assertThat(next.remoteOk()).isFalse();
        assertThat(store.saves).isEqualTo(2);
    }

    @Test
    void doesNotCreateASecondProfileOnEveryStartup() {
        Profile first = service.ensureProfile();
        Profile second = service.ensureProfile();

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(store.saves).isEqualTo(1);
    }

    private static final class InMemoryProfileStore implements ProfileStore {

        private Profile stored;
        private int saves;

        @Override
        public Optional<Profile> active() {
            return Optional.ofNullable(stored);
        }

        @Override
        public Profile save(Profile profile) {
            saves++;
            this.stored = profile;
            return profile;
        }
    }
}
