package com.agentai.lokerradar.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ApplicationStatusTest {

    @Test
    void allowsTheNormalApplicationFlow() {
        assertThat(ApplicationStatus.NEW.canMoveTo(ApplicationStatus.APPLIED)).isTrue();
        assertThat(ApplicationStatus.APPLIED.canMoveTo(ApplicationStatus.INTERVIEW)).isTrue();
        assertThat(ApplicationStatus.INTERVIEW.canMoveTo(ApplicationStatus.OFFER)).isTrue();
        assertThat(ApplicationStatus.APPLIED.canMoveTo(ApplicationStatus.REJECTED)).isTrue();
        assertThat(ApplicationStatus.NEW.canMoveTo(ApplicationStatus.SKIPPED)).isTrue();
        assertThat(ApplicationStatus.NEW.canMoveTo(ApplicationStatus.VIEWED)).isTrue();
        assertThat(ApplicationStatus.VIEWED.canMoveTo(ApplicationStatus.APPLIED)).isTrue();
    }

    @Test
    void refusesShortcutsAndDeadEnds() {
        assertThat(ApplicationStatus.NEW.canMoveTo(ApplicationStatus.INTERVIEW)).isFalse();
        assertThat(ApplicationStatus.NEW.canMoveTo(ApplicationStatus.OFFER)).isFalse();
        assertThat(ApplicationStatus.OFFER.canMoveTo(ApplicationStatus.APPLIED)).isFalse();
        assertThat(ApplicationStatus.REJECTED.canMoveTo(ApplicationStatus.APPLIED)).isFalse();
        assertThat(ApplicationStatus.SKIPPED.canMoveTo(ApplicationStatus.APPLIED)).isFalse();
        assertThat(ApplicationStatus.APPLIED.canMoveTo(ApplicationStatus.APPLIED)).isFalse();
    }

    @Test
    void rejectsAnIllegalMoveOnTheEntityWithAClearMessage() {
        Application application = Application.newFor(7L, java.time.Instant.EPOCH);

        assertThatThrownBy(() -> application.changeStatus(ApplicationStatus.OFFER, java.time.Instant.EPOCH))
                .isInstanceOf(IllegalApplicationTransition.class)
                .hasMessageContaining("NEW")
                .hasMessageContaining("OFFER");
    }
}
