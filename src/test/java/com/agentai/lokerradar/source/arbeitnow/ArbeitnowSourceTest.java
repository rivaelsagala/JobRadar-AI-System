package com.agentai.lokerradar.source.arbeitnow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.source.JobSourceException;
import com.agentai.lokerradar.source.RawJob;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ArbeitnowSourceTest {

    private static final String ENDPOINT = "https://arbeitnow.test/api/job-board-api";

    private static final String TWO_JOBS = """
            {"data": [
              {"slug": "senior-backend-berlin", "company_name": "Acme GmbH",
               "title": "Senior Backend Engineer", "description": "<p>Java and Spring</p>",
               "remote": true, "url": "https://arbeitnow.test/view/senior-backend-berlin",
               "tags": ["java"], "job_types": ["full_time"], "location": "Berlin",
               "created_at": 1765000000},
              {"slug": "platform-remote", "company_name": "Globex",
               "title": "Platform Engineer", "description": "<p>Kubernetes</p>",
               "remote": true, "url": "https://arbeitnow.test/view/platform-remote",
               "tags": [], "job_types": ["contract", "part_time"], "location": "Remote",
               "created_at": 1764900000}
            ], "links": {"next": null}, "meta": {}}
            """;

    @Test
    void mapsApiFieldsToRawJobs() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(TWO_JOBS, MediaType.APPLICATION_JSON));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs).hasSize(2);
        RawJob first = jobs.getFirst();
        assertThat(first.source()).isEqualTo("arbeitnow");
        assertThat(first.externalId()).isEqualTo("senior-backend-berlin");
        assertThat(first.url()).isEqualTo("https://arbeitnow.test/view/senior-backend-berlin");
        assertThat(first.title()).isEqualTo("Senior Backend Engineer");
        assertThat(first.company()).isEqualTo("Acme GmbH");
        assertThat(first.location()).isEqualTo("Berlin");
        assertThat(first.employmentType()).isEqualTo("full_time");
        assertThat(first.remote()).isTrue();
        assertThat(first.postedAt()).isEqualTo(Instant.ofEpochSecond(1765000000));
        server.verify();
    }

    @Test
    void usesTheFirstJobTypeWhenSeveralAreListed() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(TWO_JOBS, MediaType.APPLICATION_JSON));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs.get(1).employmentType()).isEqualTo("contract");
    }

    @Test
    void skipsEntriesWithoutUrlOrTitleAndDefaultsMissingCompany() {
        String payload = """
                {"data": [
                  {"slug": "a", "title": "No URL", "company_name": "Acme"},
                  {"slug": "b", "url": "https://arbeitnow.test/view/b"},
                  {"slug": "c", "url": "https://arbeitnow.test/view/c", "title": "Kept"}
                ]}
                """;
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs).extracting(RawJob::externalId).containsExactly("c");
        assertThat(jobs.getFirst().company()).isEmpty();
        assertThat(jobs.getFirst().remote()).isFalse();
        assertThat(jobs.getFirst().postedAt()).isNull();
    }

    @Test
    void retriesAfterAServerError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(TWO_JOBS, MediaType.APPLICATION_JSON));

        assertThat(source(builder.build(), 2).fetch()).hasSize(2);
        server.verify();
    }

    @Test
    void givesUpAfterTheConfiguredAttempts() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());

        ArbeitnowSource source = source(builder.build(), 2);

        assertThatThrownBy(source::fetch)
                .isInstanceOf(JobSourceException.class)
                .hasMessageContaining("2 attempts");
        server.verify();
    }

    private ArbeitnowSource source(RestClient client, int attempts) {
        IngestProperties properties =
                new IngestProperties(true, Duration.ofMinutes(15), "LokerRadar/test", attempts, Duration.ZERO);
        return new ArbeitnowSource(client, properties, new ArbeitnowProperties(ENDPOINT));
    }
}
