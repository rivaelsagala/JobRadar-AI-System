package com.agentai.lokerradar.source;

/** Raised when a source could not be read after its retries were exhausted. */
public class JobSourceException extends RuntimeException {

    public JobSourceException(String message, Throwable cause) {
        super(message, cause);
    }

    public JobSourceException(String message) {
        super(message);
    }
}
