package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Runs every rule; a posting survives only when no rule objects. */
@Component
public class Prefilter {

    private final List<PrefilterRule> rules;

    public Prefilter(List<PrefilterRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public List<PrefilterRule> rules() {
        return rules;
    }

    public PrefilterDecision evaluate(JobPosting posting, Profile profile) {
        List<PrefilterDecision.Rejection> rejections = new ArrayList<>();

        for (PrefilterRule rule : rules) {
            Optional<String> rejection = rule.rejection(posting, profile);
            rejection.ifPresent(reason -> rejections.add(
                    new PrefilterDecision.Rejection(rule.name(), reason)));
        }

        return new PrefilterDecision(rejections.isEmpty(), rejections);
    }
}
