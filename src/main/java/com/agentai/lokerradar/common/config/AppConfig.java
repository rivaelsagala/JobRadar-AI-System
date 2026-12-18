package com.agentai.lokerradar.common.config;

import com.agentai.lokerradar.api.AdminProperties;
import com.agentai.lokerradar.api.AdminToken;
import com.agentai.lokerradar.match.AiBudget;
import com.agentai.lokerradar.match.RerankProperties;
import com.agentai.lokerradar.notify.QuietHours;
import com.agentai.lokerradar.notify.TelegramProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

@Configuration
@EnableScheduling
public class AppConfig {

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(20);

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    QuietHours quietHours(TelegramProperties properties) {
        return new QuietHours(
                ZoneId.of(properties.timeZone()), properties.quietFrom(), properties.quietTo());
    }

    @Bean
    AiBudget aiBudget(RerankProperties properties, Clock clock) {
        return new AiBudget(properties.dailyBudget(), clock);
    }

    @Bean
    AdminToken adminToken(AdminProperties properties) {
        return new AdminToken(properties.token());
    }

    @Bean
    RestClient jobSourceRestClient(IngestProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);

        return RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent())
                .build();
    }
}
