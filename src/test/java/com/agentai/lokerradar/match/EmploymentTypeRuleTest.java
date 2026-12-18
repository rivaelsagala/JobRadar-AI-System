package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmploymentTypeRuleTest {

    private final EmploymentTypeRule rule = new EmploymentTypeRule(new MatchProperties(
            2, List.of("intern", "internship", "werkstudent", "part_time", "freelance", "student", "casual"), true));

    @Test
    void acceptsFullTimeAndContractLabelsHoweverTheyAreWritten() {
        assertThat(rule.rejection(posting("full_time"), profile())).isEmpty();
        assertThat(rule.rejection(posting("contract"), profile())).isEmpty();
        assertThat(rule.rejection(posting("Full Time"), profile())).isEmpty();
        assertThat(rule.rejection(posting("Full-time permanent"), profile())).isEmpty();
        assertThat(rule.rejection(posting("Permanent employment (unbefristeter arbeitsvertrag)"), profile()))
                .isEmpty();
    }

    @Test
    void acceptsLabelsItDoesNotRecognise() {
        assertThat(rule.rejection(posting("Experienced"), profile())).isEmpty();
        assertThat(rule.rejection(posting("Mid"), profile())).isEmpty();
    }

    @Test
    void rejectsTypesTheProfileDoesNotWant() {
        assertThat(rule.rejection(posting("internship"), profile()))
                .hasValueSatisfying(reason -> assertThat(reason).contains("internship"));
        assertThat(rule.rejection(posting("part_time"), profile()))
                .hasValueSatisfying(reason -> assertThat(reason).contains("part_time"));
        assertThat(rule.rejection(posting("Werkstudent"), profile()))
                .hasValueSatisfying(reason -> assertThat(reason).contains("Werkstudent"));
        assertThat(rule.rejection(posting("Freelance"), profile()))
                .hasValueSatisfying(reason -> assertThat(reason).contains("Freelance"));
    }

    @Test
    void acceptsAPostingWithNoTypeAtAll() {
        assertThat(rule.rejection(posting(null), profile())).isEmpty();
    }

    private static JobPosting posting(String employmentType) {
        return JobPostingTestData.posting("Java Engineer", "x", "Acme", "Remote", true, employmentType);
    }

    private static Profile profile() {
        return JobPostingTestData.profile(List.of("java"), true, List.of());
    }
}
