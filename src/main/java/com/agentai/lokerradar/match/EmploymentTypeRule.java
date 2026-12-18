package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Posting types are labelled inconsistently across boards ("Full Time",
 * "Permanent employment", "Werkstudent"). Only clearly unwanted labels are
 * rejected; anything unrecognised is let through and judged by other rules.
 */
@Component
public class EmploymentTypeRule implements PrefilterRule {

    private final List<String> blocked;

    public EmploymentTypeRule(MatchProperties properties) {
        this.blocked = properties.rejectedEmploymentKeywords().stream()
                .map(EmploymentTypeRule::words)
                .filter(word -> !word.isEmpty())
                .toList();
    }

    @Override
    public String name() {
        return "employment-type";
    }

    @Override
    public Optional<String> rejection(JobPosting posting, Profile profile) {
        String type = posting.employmentType();
        if (type == null || type.isBlank()) {
            return Optional.empty();
        }

        String normalized = words(type);
        for (String keyword : blocked) {
            if (normalized.contains(keyword)) {
                return Optional.of("employment type '" + type + "' is not accepted");
            }
        }
        return Optional.empty();
    }

    private static String words(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim();
    }
}
