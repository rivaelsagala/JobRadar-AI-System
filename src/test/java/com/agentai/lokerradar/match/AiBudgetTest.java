package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

class AiBudgetTest {

    private static final Instant START = Instant.parse("2026-12-15T01:00:00Z");

    private MutableClock clock = new MutableClock(START);

    @AfterEach
    void tearDown() {
        clock = null;
    }

    @Test
    void allowsCallsUpToTheConfiguredLimit() {
        AiBudget budget = new AiBudget(2, clock);

        assertThat(budget.tryConsume()).isTrue();
        assertThat(budget.tryConsume()).isTrue();
        assertThat(budget.tryConsume()).isFalse();
        assertThat(budget.usedToday()).isEqualTo(2);
    }

    @Test
    void startsAgainAtTheNextUtcDay() {
        AiBudget budget = new AiBudget(1, clock);
        assertThat(budget.tryConsume()).isTrue();
        assertThat(budget.tryConsume()).isFalse();

        clock.advance(Duration.ofDays(1));

        assertThat(budget.tryConsume()).isTrue();
        assertThat(budget.usedToday()).isEqualTo(1);
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
