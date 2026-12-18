package com.agentai.lokerradar.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TrackerServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    private final InMemoryApplicationStore store = new InMemoryApplicationStore();
    private final TrackerService tracker =
            new TrackerService(store, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void createsTheApplicationOnFirstTouchAndRecordsTheTransition() {
        Application application = tracker.moveTo(42L, ApplicationStatus.APPLIED);

        assertThat(application.jobId()).isEqualTo(42L);
        assertThat(application.status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(application.appliedAt()).isEqualTo(NOW);
        assertThat(store.events).containsExactly("42:null->APPLIED");
    }

    @Test
    void walksTheTrackerForwardAndKeepsHistory() {
        tracker.moveTo(42L, ApplicationStatus.VIEWED);
        tracker.moveTo(42L, ApplicationStatus.APPLIED);
        Application application = tracker.moveTo(42L, ApplicationStatus.INTERVIEW);

        assertThat(application.status()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(store.events).containsExactly(
                "42:null->VIEWED", "42:VIEWED->APPLIED", "42:APPLIED->INTERVIEW");
    }

    @Test
    void refusesToSkipAStage() {
        tracker.moveTo(42L, ApplicationStatus.VIEWED);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> tracker.moveTo(42L, ApplicationStatus.OFFER))
                .isInstanceOf(IllegalApplicationTransition.class);
        assertThat(store.events).hasSize(1);
    }

    private static final class InMemoryApplicationStore implements ApplicationStore {

        private final Map<Long, Application> byJobId = new HashMap<>();
        private final List<String> events = new ArrayList<>();

        @Override
        public Optional<Application> findByJobId(long jobId) {
            return Optional.ofNullable(byJobId.get(jobId));
        }

        @Override
        public Application save(Application application) {
            if (application.id() == null) {
                try {
                    var field = Application.class.getDeclaredField("id");
                    field.setAccessible(true);
                    field.set(application, application.jobId());
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException(failure);
                }
            }
            byJobId.put(application.jobId(), application);
            return application;
        }

        @Override
        public void recordEvent(long applicationId, String from, String to, Instant at) {
            events.add(applicationId + ":" + from + "->" + to);
        }
    }
}
