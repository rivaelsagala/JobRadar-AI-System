package com.agentai.lokerradar.match;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Hard daily ceiling on rerank calls. Resets at the UTC date boundary; an empty
 * budget means "stop calling the model", not "keep going slowly".
 */
public class AiBudget {

    private final int dailyLimit;
    private final Clock clock;
    private final AtomicInteger used = new AtomicInteger();
    private volatile LocalDate day;

    public AiBudget(int dailyLimit, Clock clock) {
        this.dailyLimit = Math.max(0, dailyLimit);
        this.clock = clock;
        this.day = today();
    }

    public boolean tryConsume() {
        LocalDate current = today();
        if (!current.equals(day)) {
            synchronized (this) {
                if (!current.equals(day)) {
                    day = current;
                    used.set(0);
                }
            }
        }
        while (true) {
            int currentUsed = used.get();
            if (currentUsed >= dailyLimit) {
                return false;
            }
            if (used.compareAndSet(currentUsed, currentUsed + 1)) {
                return true;
            }
        }
    }

    public int usedToday() {
        return used.get();
    }

    public int dailyLimit() {
        return dailyLimit;
    }

    private LocalDate today() {
        Instant now = clock.instant();
        return now.atZone(ZoneOffset.UTC).toLocalDate();
    }
}
