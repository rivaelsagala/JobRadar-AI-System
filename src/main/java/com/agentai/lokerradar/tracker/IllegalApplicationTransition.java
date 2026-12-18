package com.agentai.lokerradar.tracker;

/** Raised when a status change is not allowed by the tracker state machine. */
public class IllegalApplicationTransition extends RuntimeException {

    public IllegalApplicationTransition(ApplicationStatus from, ApplicationStatus to) {
        super("cannot move application from " + from + " to " + to);
    }
}
