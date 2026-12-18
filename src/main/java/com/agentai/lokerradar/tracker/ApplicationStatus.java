package com.agentai.lokerradar.tracker;

import java.util.EnumSet;
import java.util.Set;

/** Application states plus the moves the tracker allows. */
public enum ApplicationStatus {

    NEW,
    VIEWED,
    APPLIED,
    INTERVIEW,
    OFFER,
    REJECTED,
    SKIPPED;

    public boolean canMoveTo(ApplicationStatus next) {
        return allowedFrom(this).contains(next);
    }

    private static Set<ApplicationStatus> allowedFrom(ApplicationStatus status) {
        return switch (status) {
            case NEW -> EnumSet.of(VIEWED, APPLIED, SKIPPED);
            case VIEWED -> EnumSet.of(APPLIED, SKIPPED);
            case APPLIED -> EnumSet.of(INTERVIEW, REJECTED);
            case INTERVIEW -> EnumSet.of(OFFER, REJECTED);
            case OFFER, REJECTED, SKIPPED -> EnumSet.noneOf(ApplicationStatus.class);
        };
    }
}
