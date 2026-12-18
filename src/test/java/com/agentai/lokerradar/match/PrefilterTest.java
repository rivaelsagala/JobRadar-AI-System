package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PrefilterTest {

    private final MatchProperties properties =
            new MatchProperties(2, List.of("intern", "internship", "werkstudent", "part_time", "freelance", "student", "casual"), true);
    private final Prefilter prefilter = new Prefilter(List.of(
            new SkillSignalRule(properties), new LocationRule(), new EmploymentTypeRule(properties)));

    private final Profile backend = JobPostingTestData.profile(
            List.of("java", "spring boot", "postgresql"), true, List.of());

    @Test
    void acceptsARemoteBackendPostingThatHitsEveryRule() {
        PrefilterDecision decision = prefilter.evaluate(JobPostingTestData.posting(
                "Senior Java Engineer",
                "Java, Spring Boot and PostgreSQL, fully remote",
                "Acme", "Worldwide", true, "full_time"), backend);

        assertThat(decision.accepted()).isTrue();
        assertThat(decision.reasons()).isEmpty();
    }

    @Test
    void rejectsAndExplainsEveryFailedRule() {
        PrefilterDecision decision = prefilter.evaluate(JobPostingTestData.posting(
                "Account Executive", "Sales quota, CRM, German market",
                "Acme", "Berlin", false, "internship"), backend);

        assertThat(decision.accepted()).isFalse();
        assertThat(decision.reasons()).hasSize(3);
        assertThat(decision.reasons()).anySatisfy(reason -> assertThat(reason).contains("0 of 3"));
        assertThat(decision.reasons()).anySatisfy(reason -> assertThat(reason).contains("Berlin"));
        assertThat(decision.reasons()).anySatisfy(reason -> assertThat(reason).contains("internship"));
    }
}
