package com.agentai.lokerradar.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class LocationRuleTest {

    private final LocationRule rule = new LocationRule();

    @Test
    void acceptsRemotePostingsWhenTheProfileWantsRemote() {
        Profile profile = JobPostingTestData.profile(List.of("java"), true, List.of());

        assertThat(rule.rejection(
                JobPostingTestData.posting("Java Engineer", "x", "Acme", "Worldwide", true, "full_time"),
                profile)).isEmpty();
    }

    @Test
    void rejectsOnsitePostingsWhenTheProfileIsRemoteOnly() {
        Profile profile = JobPostingTestData.profile(List.of("java"), true, List.of());

        assertThat(rule.rejection(
                JobPostingTestData.posting("Java Engineer", "x", "Acme", "Berlin", false, "full_time"),
                profile)).hasValueSatisfying(reason -> assertThat(reason).contains("Berlin"));
    }

    @Test
    void acceptsOnsitePostingsInAPreferredLocation() {
        Profile profile = JobPostingTestData.profile(List.of("java"), false, List.of("Jakarta", "Bandung"));

        assertThat(rule.rejection(
                JobPostingTestData.posting("Java Engineer", "x", "Acme", "South Jakarta", false, "full_time"),
                profile)).isEmpty();
    }

    @Test
    void rejectsOnsitePostingsOutsideThePreferredLocations() {
        Profile profile = JobPostingTestData.profile(List.of("java"), false, List.of("Jakarta"));

        assertThat(rule.rejection(
                JobPostingTestData.posting("Java Engineer", "x", "Acme", "Berlin", false, "full_time"),
                profile)).hasValueSatisfying(reason -> assertThat(reason).contains("Berlin"));
    }
}
