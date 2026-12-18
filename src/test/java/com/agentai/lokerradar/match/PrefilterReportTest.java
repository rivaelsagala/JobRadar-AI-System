package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PrefilterReportTest {

    private final MatchProperties properties =
            new MatchProperties(2, List.of("intern", "internship", "werkstudent", "part_time", "freelance", "student", "casual"), true);
    private final Prefilter prefilter = new Prefilter(List.of(
            new SkillSignalRule(properties), new LocationRule(), new EmploymentTypeRule(properties)));
    private final PrefilterReport report = new PrefilterReport(prefilter);

    private final Profile backend = JobPostingTestData.profile(
            List.of("java", "spring boot", "postgresql"), true, List.of());

    @Test
    void countsWhatSurvivesTheFunnel() {
        List<JobPosting> postings = List.of(
                JobPostingTestData.posting("Senior Java Engineer", "java spring boot postgres",
                        "Acme", "Worldwide", true, "full_time"),
                JobPostingTestData.posting("Account Executive", "sales crm",
                        "Globex", "Berlin", false, "internship"),
                JobPostingTestData.posting("Java Developer", "java",
                        "Initech", "Europe", true, "full_time"));

        PrefilterStats stats = report.summarize(postings, backend);

        assertThat(stats.scanned()).isEqualTo(3);
        assertThat(stats.accepted()).isEqualTo(1);
        assertThat(stats.rejected()).isEqualTo(2);
        assertThat(stats.rejectionsByRule())
                .containsEntry("skills", 2)
                .containsEntry("location", 1)
                .containsEntry("employment-type", 1);
    }
}
