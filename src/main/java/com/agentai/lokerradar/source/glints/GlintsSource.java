package com.agentai.lokerradar.source.glints;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.JobSourceException;
import com.agentai.lokerradar.source.NextDataPage;
import com.agentai.lokerradar.source.RawJob;
import com.agentai.lokerradar.source.TechRoleTitles;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Glints Indonesia. The site ignores the keyword in the URL when rendering, so
 * the Indonesia + software-role filter is applied here on the parsed payload.
 */
@Component
public class GlintsSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(GlintsSource.class);
    private static final String NAME = "glints";

    private final RestClient client;
    private final IngestProperties ingestProperties;
    private final GlintsProperties glintsProperties;

    public GlintsSource(
            RestClient jobSourceRestClient,
            IngestProperties ingestProperties,
            GlintsProperties glintsProperties) {
        this.client = jobSourceRestClient;
        this.ingestProperties = ingestProperties;
        this.glintsProperties = glintsProperties;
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
            } catch (RestClientException | IllegalStateException failure) {
                lastFailure = failure instanceof RestClientException rest ? rest : null;
                log.warn("glints attempt {} of {} failed: {}", attempt, attempts, failure.getMessage());
                if (attempt < attempts) {
                    sleep(ingestProperties.retryBackoff());
                }
                if (failure instanceof IllegalStateException) {
                    throw new JobSourceException("glints payload unreadable: " + failure.getMessage(), failure);
                }
            }
        }

        throw new JobSourceException("glints fetch failed after " + attempts + " attempts", lastFailure);
    }

    private List<RawJob> requestJobs() {
        String html = client.get().uri(glintsProperties.url()).retrieve().body(String.class);
        JsonNode root = NextDataPage.read(html);
        JsonNode jobs = root.path("props").path("pageProps").path("initialJobs").path("jobsInPage");
        if (!jobs.isArray()) {
            return List.of();
        }

        List<RawJob> result = new ArrayList<>();
        for (JsonNode job : jobs) {
            if (!"ID".equalsIgnoreCase(text(job.path("country"), "code"))) {
                continue;
            }
            if (!TechRoleTitles.isTechRole(text(job, "title"))) {
                continue;
            }
            RawJob raw = map(job);
            if (raw != null) {
                result.add(raw);
            }
        }
        return result;
    }

    private RawJob map(JsonNode job) {
        String id = text(job, "id");
        String title = text(job, "title");
        if (id == null || title == null) {
            return null;
        }

        String company = text(job.path("company"), "name");
        String location = location(job.path("location"));
        String type = text(job, "type");
        String arrangement = text(job, "workArrangementOption");

        return new RawJob(
                NAME,
                id,
                "https://glints.com/id/opportunities/jobs/" + id,
                title,
                company == null ? "" : company,
                location,
                type == null ? null : type.toLowerCase(Locale.ROOT),
                "REMOTE".equalsIgnoreCase(arrangement),
                description(job, title),
                parseInstant(text(job, "createdAt")));
    }

    /** "Setiabudi, Jakarta Selatan": district plus its city, so location rules can match the city. */
    private static String location(JsonNode loc) {
        String district = text(loc, "formattedName");
        JsonNode parents = loc.path("parents");
        String city = parents.isArray() && parents.size() > 0
                ? text(parents.get(0), "formattedName")
                : null;
        if (district != null && city != null) {
            return district + ", " + city;
        }
        return district != null ? district : city;
    }

    private static String description(JsonNode job, String title) {
        StringBuilder text = new StringBuilder(title);
        String category = text(job.path("hierarchicalJobCategory"), "name");
        if (category != null) {
            text.append(' ').append(category);
        }
        JsonNode skills = job.path("skills");
        if (skills.isArray()) {
            for (JsonNode skill : skills) {
                String name = text(skill.path("skill"), "name");
                if (name != null) {
                    text.append(' ').append(name);
                }
            }
        }
        return text.toString();
    }

    private static Instant parseInstant(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (RuntimeException notParseable) {
            return null;
        }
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
