package com.agentai.lokerradar.notify;

public record NotifyOutcome(Status status, String detail) {

    public enum Status {
        SENT,
        BELOW_THRESHOLD,
        QUIET_HOURS,
        DUPLICATE,
        FAILED
    }

    public static NotifyOutcome sent() {
        return new NotifyOutcome(Status.SENT, null);
    }

    public static NotifyOutcome belowThreshold() {
        return new NotifyOutcome(Status.BELOW_THRESHOLD, "score under threshold");
    }

    public static NotifyOutcome quietHours() {
        return new NotifyOutcome(Status.QUIET_HOURS, "quiet hours");
    }

    public static NotifyOutcome duplicate() {
        return new NotifyOutcome(Status.DUPLICATE, "already notified");
    }

    public static NotifyOutcome failed(String detail) {
        return new NotifyOutcome(Status.FAILED, detail);
    }
}
