package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPosting;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SkillSignalRuleTest {

    private final PrefilterRule rule = new SkillSignalRule(
            new MatchProperties(2, List.of(), true));

    @Test
    void acceptsWhenEnoughSkillsAppear() {
        Profile profile = profile(List.of("java", "spring boot", "postgresql"));
        JobPosting posting = posting("Senior Java Engineer",
                "We use Spring Boot and PostgreSQL on AWS");

        assertThat(rule.rejection(posting, profile)).isEmpty();
    }

    @Test
    void rejectsWhenTooFewSkillsAppear() {
        Profile profile = profile(List.of("java", "spring boot", "postgresql"));
        JobPosting posting = posting("Account Executive", "Sales quota, CRM, German market");

        assertThat(rule.rejection(posting, profile))
                .hasValueSatisfying(reason -> assertThat(reason).contains("0 of 3"));
    }

    @Test
    void doesNotMatchASkillInsideAnotherWord() {
        Profile profile = profile(List.of("java", "react"));
        JobPosting posting = posting("Javascript Developer", "javascript and react native");

        Optional<String> rejection = rule.rejection(posting, profile);

        assertThat(rejection).hasValueSatisfying(reason -> assertThat(reason).contains("1 of 2"));
    }

    private static Profile profile(List<String> skills) {
        return Profile.of(new ProfileProperties("Backend engineer", skills, true, List.of(), null),
                Instant.parse("2026-12-15T10:00:00Z"));
    }

    private static JobPosting posting(String title, String description) {
        return JobPostingTestData.posting(title, description, "Acme", "Remote", true, "full_time");
    }
}
