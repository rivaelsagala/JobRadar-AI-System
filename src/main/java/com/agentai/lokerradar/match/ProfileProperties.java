package com.agentai.lokerradar.match;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("lokerradar.profile")
public record ProfileProperties(
        String headline,
        List<String> skills,
        boolean remoteOk,
        List<String> preferredLocations,
        Long minSalary) {

    public ProfileProperties {
        headline = headline == null ? "" : headline;
        skills = skills == null ? List.of() : List.copyOf(skills);
        preferredLocations = preferredLocations == null ? List.of() : List.copyOf(preferredLocations);
    }
}
