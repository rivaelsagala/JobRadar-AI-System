package com.agentai.lokerradar.ingest;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.common.config.SourceSelectionProperties;
import com.agentai.lokerradar.match.Pipeline;
import com.agentai.lokerradar.match.PipelineProperties;
import com.agentai.lokerradar.source.JobSource;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls every configured source on a fixed delay. The interval comes from
 * {@code lokerradar.ingest.interval}, so turning ingest off is a config change,
 * not a code change.
 */
@Component
public class IngestScheduler {

    private final IngestService ingestService;
    private final IngestProperties properties;
    private final List<JobSource> sources;
    private final Pipeline pipeline;
    private final PipelineProperties pipelineProperties;

    public IngestScheduler(
            IngestService ingestService,
            IngestProperties properties,
            List<JobSource> sources,
            Pipeline pipeline,
            PipelineProperties pipelineProperties,
            SourceSelectionProperties selection) {
        this.ingestService = ingestService;
        this.properties = properties;
        this.sources = sources.stream().filter(source -> selection.allows(source.name())).toList();
        this.pipeline = pipeline;
        this.pipelineProperties = pipelineProperties;
    }

    @Scheduled(fixedDelayString = "${lokerradar.ingest.interval:PT15M}")
    public void poll() {
        if (!properties.enabled()) {
            return;
        }
        for (JobSource source : sources) {
            ingestService.run(source);
        }

        if (pipelineProperties.enabled()) {
            pipeline.run();
        }
    }
}
