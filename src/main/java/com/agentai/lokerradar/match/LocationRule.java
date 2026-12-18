package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Remote postings are fine when the profile allows them; otherwise the location must match. */
@Component
public class LocationRule implements PrefilterRule {

    @Override
    public String name() {
        return "location";
    }

    @Override
    public Optional<String> rejection(JobPosting posting, Profile profile) {
        if (posting.remote() && profile.remoteOk()) {
            return Optional.empty();
        }

        String postingLocation = posting.location();
        if (postingLocation != null) {
            String haystack = postingLocation.toLowerCase(Locale.ROOT);
            for (String preferred : profile.preferredLocations()) {
                String needle = preferred.toLowerCase(Locale.ROOT).trim();
                if (!needle.isEmpty() && haystack.contains(needle)) {
                    return Optional.empty();
                }
            }
        }

        return Optional.of("location '" + (postingLocation == null ? "unknown" : postingLocation)
                + "' is outside the accepted set");
    }
}
