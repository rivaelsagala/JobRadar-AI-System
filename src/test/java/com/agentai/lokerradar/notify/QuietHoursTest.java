package com.agentai.lokerradar.notify;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class QuietHoursTest {

    private final QuietHours quietHours = new QuietHours(
            ZoneId.of("Asia/Jakarta"), LocalTime.of(23, 0), LocalTime.of(7, 0));

    @Test
    void treatsLateEveningAsQuiet() {
        // 2026-12-15 23:30 Asia/Jakarta
        assertThat(quietHours.isQuiet(Instant.parse("2026-12-15T16:30:00Z"))).isTrue();
    }

    @Test
    void treatsEarlyMorningAsQuiet() {
        // 2026-12-16 03:00 Asia/Jakarta
        assertThat(quietHours.isQuiet(Instant.parse("2026-12-15T20:00:00Z"))).isTrue();
    }

    @Test
    void treatsMiddayAsOpen() {
        // 2026-12-15 12:00 Asia/Jakarta
        assertThat(quietHours.isQuiet(Instant.parse("2026-12-15T05:00:00Z"))).isFalse();
    }

    @Test
    void treatsTheBoundaryAsOpenAndTheStartAsQuiet() {
        // 07:00 exactly -> open, 23:00 exactly -> quiet
        assertThat(quietHours.isQuiet(Instant.parse("2026-12-15T00:00:00Z"))).isFalse();
        assertThat(quietHours.isQuiet(Instant.parse("2026-12-15T16:00:00Z"))).isTrue();
    }

    @Test
    void handlesAWindowThatDoesNotCrossMidnight() {
        QuietHours daytime = new QuietHours(
                ZoneId.of("Asia/Jakarta"), LocalTime.of(9, 0), LocalTime.of(17, 0));

        assertThat(daytime.isQuiet(Instant.parse("2026-12-15T03:00:00Z"))).isTrue();
        assertThat(daytime.isQuiet(Instant.parse("2026-12-15T14:00:00Z"))).isFalse();
    }
}
