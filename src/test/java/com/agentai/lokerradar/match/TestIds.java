package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.lang.reflect.Field;

/** Test-only helper: JPA generates ids, tests need a persisted-looking posting. */
final class TestIds {

    private TestIds() {
    }

    static void assign(JobPosting posting, Long id) {
        try {
            Field field = JobPosting.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(posting, id);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("could not assign id in test", failure);
        }
    }
}
