package com.agentai.lokerradar.match;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.match")
public record MatchProperties(
        int minSkillHits,
        List<String> rejectedEmploymentKeywords,
        boolean prefilterEnabled) {

    public MatchProperties {
        minSkillHits = Math.max(1, minSkillHits);
        rejectedEmploymentKeywords = rejectedEmploymentKeywords == null
                ? List.of("intern", "internship", "werkstudent", "part_time", "freelance", "student", "casual")
                : List.copyOf(rejectedEmploymentKeywords);
    }
}
