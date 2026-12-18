package com.agentai.lokerradar.source.arbeitnow;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.JobSourceException;
import com.agentai.lokerradar.source.RawJob;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Arbeitnow job board API. First page only: the v1 volume does not justify
 * walking {@code links.next} on every poll, and the prefilter will thin this out
 * anyway.
 */
@Component
public class ArbeitnowSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(ArbeitnowSource.class);
    private static final String NAME = "arbeitnow";

    private final RestClient client;
    private final IngestProperties ingestProperties;
    private final ArbeitnowProperties arbeitnowProperties;

    public ArbeitnowSource(
            RestClient jobSourceRestClient,
            IngestProperties ingestProperties,
            ArbeitnowProperties arbeitnowProperties) {
        this.client = jobSourceRestClient;
        this.ingestProperties = ingestProperties;
        this.arbeitnowProperties = arbeitnowProperties;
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
                log.warn("arbeitnow attempt {} of {} failed: {}", attempt, attempts, failure.getMessage());
                if (attempt < attempts) {
                    sleep(ingestProperties.retryBackoff());
                }
            }
        }

        throw new JobSourceException(
                "arbeitnow fetch failed after " + attempts + " attempts", lastFailure);
    }

    private List<RawJob> requestJobs() {
        JsonNode root = client.get()
                .uri(arbeitnowProperties.url())
                .retrieve()
                .body(JsonNode.class);

        if (root == null) {
            return List.of();
        }

        JsonNode data = root.path("data");
        if (!data.isArray()) {
            return List.of();
        }

        List<RawJob> result = new ArrayList<>(data.size());
        for (JsonNode item : data) {
            RawJob raw = map(item);
            if (raw != null) {
                result.add(raw);
            }
        }
        return result;
    }

    private RawJob map(JsonNode item) {
        String url = text(item, "url");
        String title = text(item, "title");
        if (url == null || title == null) {
            return null;
        }

        String slug = text(item, "slug");
        String company = text(item, "company_name");
        String description = text(item, "description");

        return new RawJob(
                NAME,
                slug == null ? url : slug,
                url,
                title,
                company == null ? "" : company,
                text(item, "location"),
                firstJobType(item.path("job_types")),
                item.path("remote").asBoolean(false),
                description == null ? "" : description,
                createdAt(item));
    }

    private static String firstJobType(JsonNode types) {
        if (!types.isArray()) {
            return null;
        }
        for (JsonNode type : types) {
            String value = type.isString() ? type.asString() : null;
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static Instant createdAt(JsonNode item) {
        JsonNode value = item.path("created_at");
        if (!value.isNumber()) {
            return null;
        }
        return Instant.ofEpochSecond(value.asLong());
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString();
        return text == null || text.isBlank() ? null : text;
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
