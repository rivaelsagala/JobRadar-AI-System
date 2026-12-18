package com.agentai.lokerradar.source;

import java.util.List;
import java.util.Locale;

/**
 * Title-level filter shared by the Indonesian boards, which do not apply the
 * keyword server-side. Only software/IT roles should survive.
 */
public final class TechRoleTitles {

    private static final List<String> KEYWORDS = List.of(
            "programmer", "developer", "software", "backend", "back end", "back-end",
            "frontend", "front end", "front-end", "fullstack", "full stack", "full-stack",
            "mobile", "android", "ios", "devops", "dev ops", "site reliability", "sre",
            "qa", "quality assurance", "tester", "test engineer", "data engineer",
            "system analyst", "systems analyst", "it support", "it staff", "software engineer",
            "web developer", "application developer", "engineer, software");

    private TechRoleTitles() {
    }

    public static boolean isTechRole(String title) {
        if (title == null || title.isBlank()) {
            return false;
        }
        String normalized = title.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
        for (String keyword : KEYWORDS) {
            if (normalized.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
