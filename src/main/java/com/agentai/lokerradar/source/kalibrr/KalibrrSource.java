package com.agentai.lokerradar.source.kalibrr;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.source.JobSource;
import com.agentai.lokerradar.source.JobSourceException;
import com.agentai.lokerradar.source.NextDataPage;
import com.agentai.lokerradar.source.RawJob;
import com.agentai.lokerradar.source.TechRoleTitles;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** Kalibrr job board; keyword search is client-side, so filtering happens here. */
@Component
public class KalibrrSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(KalibrrSource.class);
    private static final String NAME = "kalibrr";

    private final RestClient client;
    private final IngestProperties ingestProperties;
    private final KalibrrProperties kalibrrProperties;

    public KalibrrSource(
            RestClient jobSourceRestClient,
            IngestProperties ingestProperties,
            KalibrrProperties kalibrrProperties) {
        this.client = jobSourceRestClient;
        this.ingestProperties = ingestProperties;
        this.kalibrrProperties = kalibrrProperties;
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
                log.warn("kalibrr attempt {} of {} failed: {}", attempt, attempts, failure.getMessage());
                if (attempt < attempts) {
                    sleep(ingestProperties.retryBackoff());
                }
                if (failure instanceof IllegalStateException) {
                    throw new JobSourceException("kalibrr payload unreadable: " + failure.getMessage(), failure);
                }
            }
        }

        throw new JobSourceException("kalibrr fetch failed after " + attempts + " attempts", lastFailure);
    }

    private List<RawJob> requestJobs() {
        String html = client.get().uri(kalibrrProperties.url()).retrieve().body(String.class);
        JsonNode root = NextDataPage.read(html);
        JsonNode jobs = root.path("props").path("pageProps").path("jobs");
        if (!jobs.isArray()) {
            return List.of();
        }

        List<RawJob> result = new ArrayList<>();
        for (JsonNode job : jobs) {
            JsonNode address = job.path("googleLocation").path("addressComponents");
            if (!"Indonesia".equalsIgnoreCase(text(address, "country"))) {
                continue;
            }
            if (!TechRoleTitles.isTechRole(text(job, "name"))) {
                continue;
            }
            RawJob raw = map(job, address);
            if (raw != null) {
                result.add(raw);
            }
        }
        return result;
    }

    private RawJob map(JsonNode job, JsonNode address) {
        String id = text(job, "id");
        String title = text(job, "name");
        if (id == null || title == null) {
            return null;
        }

        String company = text(job, "companyName");
        String location = location(address);
        String tenure = text(job, "tenure");
        String slug = text(job, "slug");
        String companyCode = text(job.path("company"), "code");

        String url = slug == null || companyCode == null
                ? "https://www.kalibrr.com/job-board/te/1"
                : "https://www.kalibrr.com/c/" + companyCode + "/jobs/" + id + "/" + slug;

        return new RawJob(
                NAME,
                id,
                url,
                title,
                company == null ? "" : company,
                location,
                tenure == null ? null : tenure.toLowerCase(Locale.ROOT).replace(' ', '_'),
                job.path("isWorkFromHome").asBoolean(false),
                textOrEmpty(job, "description"),
                parseInstant(text(job, "createdAt")));
    }

    private static String location(JsonNode address) {
        String city = text(address, "city");
        String region = text(address, "region");
        if (city != null && region != null) {
            return city + ", " + region;
        }
        return city != null ? city : region;
    }

    private static Instant parseInstant(String value) {
        if (value == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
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

    private static String textOrEmpty(JsonNode node, String field) {
        String value = text(node, field);
        return value == null ? "" : value;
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
