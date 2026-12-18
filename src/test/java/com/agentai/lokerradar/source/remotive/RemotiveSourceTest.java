package com.agentai.lokerradar.source.remotive;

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

class RemotiveSourceTest {

    private static final String ENDPOINT = "https://remotive.test/api/remote-jobs?limit=2";

    private static final String TWO_JOBS = """
            {"jobs": [
              {"id": 101, "url": "https://remotive.test/jobs/101", "title": "Senior Backend Engineer",
               "company_name": "Acme", "candidate_required_location": "Worldwide",
               "job_type": "full_time", "description": "<p>Java and Spring</p>",
               "publication_date": "2026-12-14T09:00:00"},
              {"id": 102, "url": "https://remotive.test/jobs/102", "title": "Platform Engineer",
               "company_name": "Globex", "candidate_required_location": "Europe",
               "job_type": "contract", "description": "<p>Kubernetes</p>",
               "publication_date": "2026-12-13T15:30:00"}
            ]}
            """;

    @Test
    void mapsApiFieldsToRawJobs() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(TWO_JOBS, MediaType.APPLICATION_JSON));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs).hasSize(2);
        RawJob first = jobs.getFirst();
        assertThat(first.source()).isEqualTo("remotive");
        assertThat(first.externalId()).isEqualTo("101");
        assertThat(first.url()).isEqualTo("https://remotive.test/jobs/101");
        assertThat(first.title()).isEqualTo("Senior Backend Engineer");
        assertThat(first.company()).isEqualTo("Acme");
        assertThat(first.location()).isEqualTo("Worldwide");
        assertThat(first.employmentType()).isEqualTo("full_time");
        assertThat(first.remote()).isTrue();
        assertThat(first.postedAt()).isEqualTo(Instant.parse("2026-12-14T09:00:00Z"));
        server.verify();
    }

    @Test
    void skipsEntriesWithoutUrlOrTitle() {
        String payload = """
                {"jobs": [
                  {"id": 1, "title": "No URL", "company_name": "Acme"},
                  {"id": 2, "url": "https://remotive.test/jobs/2", "company_name": "Acme"},
                  {"id": 3, "url": "https://remotive.test/jobs/3", "title": "Kept", "company_name": "Acme"}
                ]}
                """;
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs).extracting(RawJob::externalId).containsExactly("3");
    }

    @Test
    void retriesAfterAServerError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(TWO_JOBS, MediaType.APPLICATION_JSON));

        List<RawJob> jobs = source(builder.build(), 2).fetch();

        assertThat(jobs).hasSize(2);
        server.verify();
    }

    @Test
    void givesUpAfterTheConfiguredAttempts() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());

        RemotiveSource source = source(builder.build(), 2);

        assertThatThrownBy(source::fetch)
                .isInstanceOf(JobSourceException.class)
                .hasMessageContaining("2 attempts");
        server.verify();
    }

    private RemotiveSource source(RestClient client, int attempts) {
        IngestProperties properties =
                new IngestProperties(true, Duration.ofMinutes(15), "LokerRadar/test", attempts, Duration.ZERO);
        return new RemotiveSource(client, properties, new RemotiveProperties(ENDPOINT));
    }
}
