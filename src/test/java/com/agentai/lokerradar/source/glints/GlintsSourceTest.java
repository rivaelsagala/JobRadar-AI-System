package com.agentai.lokerradar.source.glints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.agentai.lokerradar.common.config.IngestProperties;
import com.agentai.lokerradar.source.RawJob;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GlintsSourceTest {

    private static final String ENDPOINT = "https://glints.test/explore?keyword=programmer&countryId=ID";

    private static final String PAYLOAD = """
            <html><body><script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":
            {"initialJobs":{"jobsInPage":[
              {"id":"g-1","title":"Backend Developer","workArrangementOption":"REMOTE","type":"FULL_TIME",
               "createdAt":"2026-12-11T10:35:23.794416Z","company":{"name":"Acme ID"},
               "location":{"formattedName":"Setiabudi","parents":[{"formattedName":"Jakarta Selatan"}]},"country":{"code":"ID"},
               "skills":[{"skill":{"name":"Java"}}],
               "hierarchicalJobCategory":{"name":"Software Engineer"}},
              {"id":"g-2","title":"Backend Developer","workArrangementOption":"ONSITE","type":"FULL_TIME",
               "createdAt":"2026-12-11T10:35:23.794416Z","company":{"name":"Acme MY"},
               "location":{"formattedName":"Kuala Lumpur"},"country":{"code":"MY"}},
              {"id":"g-3","title":"Project Engineer","workArrangementOption":"ONSITE","type":"FULL_TIME",
               "createdAt":"2026-12-11T10:35:23.794416Z","company":{"name":"Elektro"},"location":{"formattedName":"Jakarta"},
               "country":{"code":"ID"}}
            ]}}}}</script></body></html>
            """;

    @Test
    void keepsOnlyIndonesianSoftwareRoles() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(PAYLOAD, MediaType.TEXT_HTML));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs).hasSize(1);
        RawJob job = jobs.getFirst();
        assertThat(job.source()).isEqualTo("glints");
        assertThat(job.externalId()).isEqualTo("g-1");
        assertThat(job.url()).isEqualTo("https://glints.com/id/opportunities/jobs/g-1");
        assertThat(job.title()).isEqualTo("Backend Developer");
        assertThat(job.company()).isEqualTo("Acme ID");
        assertThat(job.location()).isEqualTo("Setiabudi, Jakarta Selatan");
        assertThat(job.employmentType()).isEqualTo("full_time");
        assertThat(job.remote()).isTrue();
        assertThat(job.description()).contains("Java").contains("Software Engineer");
        assertThat(job.postedAt()).isEqualTo(Instant.parse("2026-12-11T10:35:23.794416Z"));
    }

    @Test
    void retriesAfterAServerError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(PAYLOAD, MediaType.TEXT_HTML));

        assertThat(source(builder.build(), 2).fetch()).hasSize(1);
        server.verify();
    }

    private GlintsSource source(RestClient client, int attempts) {
        IngestProperties properties =
                new IngestProperties(true, Duration.ofMinutes(15), "LokerRadar/test", attempts, Duration.ZERO);
        return new GlintsSource(client, properties, new GlintsProperties(ENDPOINT));
    }
}
