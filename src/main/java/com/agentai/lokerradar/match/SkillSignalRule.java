package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Counts profile skills that appear as whole words or phrases. Word boundaries
 * matter: "java" must not match "javascript".
 */
@Component
public class SkillSignalRule implements PrefilterRule {

    private final int minSkillHits;

    public SkillSignalRule(MatchProperties properties) {
        this.minSkillHits = properties.minSkillHits();
    }

    @Override
    public String name() {
        return "skills";
    }

    @Override
    public Optional<String> rejection(JobPosting posting, Profile profile) {
        String haystack = normalize(posting.title() + " " + posting.description());

        int hits = 0;
        for (String skill : profile.skills()) {
            if (containsSkill(haystack, skill)) {
                hits++;
            }
        }

        if (hits >= minSkillHits) {
            return Optional.empty();
        }
        return Optional.of("skill hits " + hits + " of " + profile.skills().size()
                + " < " + minSkillHits);
    }

    private static boolean containsSkill(String haystack, String skill) {
        String needle = normalize(skill);
        if (needle.isEmpty()) {
            return false;
        }
        Pattern pattern = Pattern.compile(
                "(?<![a-z0-9])" + Pattern.quote(needle) + "(?![a-z0-9])");
        return pattern.matcher(haystack).find();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
