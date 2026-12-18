package com.agentai.lokerradar.source.kalibrr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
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

class KalibrrSourceTest {

    private static final String ENDPOINT = "https://kalibrr.test/job-board/te/1?search=programmer";

    private static final String PAYLOAD = """
            <html><body><script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":
            {"jobs":[
              {"id":276959,"name":"Backend Developer","slug":"backend-developer-jakarta",
               "companyName":"Ruangguru","company":{"code":"ruangguru"},
               "tenure":"Full time","isWorkFromHome":true,
               "createdAt":"2026-12-16T04:12:30.364672+00:00",
               "description":"<p>Spring Boot and PostgreSQL</p>",
               "googleLocation":{"addressComponents":{"city":"Jakarta",
                 "region":"Jakarta (Daerah Khusus Ibukota Jakarta)","country":"Indonesia"}}},
              {"id":276960,"name":"Backend Developer","slug":"backend-developer-sg",
               "companyName":"Acme SG","company":{"code":"acme"},
               "tenure":"Full time","isWorkFromHome":false,
               "createdAt":"2026-12-16T04:12:30.364672+00:00",
               "googleLocation":{"addressComponents":{"city":"Singapore","country":"Singapore"}}},
              {"id":276961,"name":"Part Time Pengajar Sempoa","slug":"pengajar",
               "companyName":"Ruangguru","company":{"code":"ruangguru"},
               "tenure":"Part time","isWorkFromHome":false,
               "createdAt":"2026-12-16T04:12:30.364672+00:00",
               "googleLocation":{"addressComponents":{"city":"Banjar","country":"Indonesia"}}}
            ]}}}</script></body></html>
            """;

    @Test
    void keepsOnlyIndonesianSoftwareRoles() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess(PAYLOAD, MediaType.TEXT_HTML));

        List<RawJob> jobs = source(builder.build(), 3).fetch();

        assertThat(jobs).hasSize(1);
        RawJob job = jobs.getFirst();
        assertThat(job.source()).isEqualTo("kalibrr");
        assertThat(job.externalId()).isEqualTo("276959");
        assertThat(job.url())
                .isEqualTo("https://www.kalibrr.com/c/ruangguru/jobs/276959/backend-developer-jakarta");
        assertThat(job.title()).isEqualTo("Backend Developer");
        assertThat(job.company()).isEqualTo("Ruangguru");
        assertThat(job.location()).startsWith("Jakarta,");
        assertThat(job.employmentType()).isEqualTo("full_time");
        assertThat(job.remote()).isTrue();
        assertThat(job.description()).contains("Spring Boot");
        assertThat(job.postedAt()).isEqualTo(Instant.parse("2026-12-16T04:12:30.364672Z"));
    }

    private KalibrrSource source(RestClient client, int attempts) {
        IngestProperties properties =
                new IngestProperties(true, Duration.ofMinutes(15), "LokerRadar/test", attempts, Duration.ZERO);
        return new KalibrrSource(client, properties, new KalibrrProperties(ENDPOINT));
    }
}
