package com.agentai.lokerradar.notify;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

/** A quiet window may cross midnight (23:00-07:00) or not (09:00-17:00). */
public class QuietHours {

    private final ZoneId zone;
    private final LocalTime from;
    private final LocalTime to;

    public QuietHours(ZoneId zone, LocalTime from, LocalTime to) {
        this.zone = zone;
        this.from = from;
        this.to = to;
    }

    public boolean isQuiet(Instant instant) {
        LocalTime local = instant.atZone(zone).toLocalTime();

        if (from.isBefore(to)) {
            return !local.isBefore(from) && local.isBefore(to);
        }
        return !local.isBefore(from) || local.isBefore(to);
    }
}
