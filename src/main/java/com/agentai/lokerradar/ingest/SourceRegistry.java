package com.agentai.lokerradar.ingest;

import com.agentai.lokerradar.source.JobSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Looks up the adapter for a configured source name; one place owns that mapping. */
@Component
public class SourceRegistry {

    private final Map<String, JobSource> byName;

    public SourceRegistry(List<JobSource> sources) {
        Map<String, JobSource> map = new LinkedHashMap<>();
        for (JobSource source : sources) {
            JobSource previous = map.put(source.name(), source);
            if (previous != null) {
                throw new IllegalStateException("two job sources claim the name '" + source.name() + "'");
            }
        }
        this.byName = Map.copyOf(map);
    }

    public JobSource byName(String name) {
        JobSource source = byName.get(name);
        if (source == null) {
            throw new UnknownSourceException(name, names());
        }
        return source;
    }

    public List<JobSource> all() {
        return List.copyOf(byName.values());
    }

    private Set<String> names() {
        return byName.keySet();
    }
}
