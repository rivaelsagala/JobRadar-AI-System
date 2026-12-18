package com.agentai.lokerradar.ingest;

/** Raised when an admin asks for a source name that is not configured. */
public class UnknownSourceException extends RuntimeException {

    public UnknownSourceException(String requested, Iterable<String> known) {
        super("unknown source '" + requested + "'; configured sources: " + String.join(", ", names(known)));
    }

    private static java.util.List<String> names(Iterable<String> known) {
        java.util.List<String> result = new java.util.ArrayList<>();
        known.forEach(result::add);
        return result;
    }
}
