package com.agentai.lokerradar.source;

import java.util.List;

/**
 * Contract every job source implements. Adapters in this package return values
 * and never touch the database; persistence belongs to the ingest package.
 */
public interface JobSource {

    /** Stable name used for configuration, logging and {@code source_run.source}. */
    String name();

    /** Current postings, or a {@link JobSourceException} when the source is unusable. */
    List<RawJob> fetch();
}
