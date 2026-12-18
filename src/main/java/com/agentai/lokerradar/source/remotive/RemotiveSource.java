package com.agentai.lokerradar.source.remotive;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.JobSourceException;
import com.agentai.lokerradar.source.RawJob;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Remotive public JSON API. No key, no pagination cursor needed for the v1
 * volume: one request per poll, bounded retries, entries without a URL or title
 * are dropped rather than stored as garbage.
 */
@Component
public class RemotiveSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(RemotiveSource.class);
    private static final String NAME = "remotive";

    private final RestClient client;
    private final IngestProperties ingestProperties;
    private final RemotiveProperties remotiveProperties;

    public RemotiveSource(
            RestClient jobSourceRestClient,
            IngestProperties ingestProperties,
            RemotiveProperties remotiveProperties) {
        this.client = jobSourceRestClient;
        this.ingestProperties = ingestProperties;
        this.remotiveProperties = remotiveProperties;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<RawJob> fetch() {
        RestClientException lastFailure = null;
        int attempts = ingestProperties.retryAttempts();

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return requestJobs();
            } catch (RestClientException failure) {
                lastFailure = failure;
                log.warn("remotive attempt {} of {} failed: {}", attempt, attempts, failure.getMessage());
                if (attempt < attempts) {
                    sleep(ingestProperties.retryBackoff());
                }
            }
        }

        throw new JobSourceException(
                "remotive fetch failed after " + attempts + " attempts", lastFailure);
    }

    private List<RawJob> requestJobs() {
        JsonNode root = client.get()
                .uri(remotiveProperties.url())
                .retrieve()
                .body(JsonNode.class);

        if (root == null) {
            return List.of();
        }

        JsonNode jobs = root.path("jobs");
        if (!jobs.isArray()) {
            return List.of();
        }

        List<RawJob> result = new ArrayList<>(jobs.size());
        for (JsonNode job : jobs) {
            RawJob raw = map(job);
            if (raw != null) {
                result.add(raw);
            }
        }
        return result;
    }

    private RawJob map(JsonNode job) {
        String url = text(job, "url");
        String title = text(job, "title");
        if (url == null || title == null) {
            return null;
        }

        return new RawJob(
                NAME,
                text(job, "id"),
                url,
                title,
                text(job, "company_name"),
                text(job, "candidate_required_location"),
                text(job, "job_type"),
                true,
                text(job, "description"),
                publicationDate(text(job, "publication_date")));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString();
        return text == null || text.isBlank() ? null : text;
    }

    private static Instant publicationDate(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException notLocal) {
            return null;
        }
    }

    private static void sleep(Duration backoff) {
        if (backoff.isZero() || backoff.isNegative()) {
            return;
        }
        try {
            Thread.sleep(backoff.toMillis());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new JobSourceException("interrupted while backing off", interrupted);
        }
    }
}
