package com.agentai.lokerradar.api;

import com.agentai.lokerradar.match.Profile;
import com.agentai.lokerradar.match.ProfileProperties;
import com.agentai.lokerradar.match.ProfileService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The profile lives in the database; updates create a new version so old scores stop matching. */
@RestController
@RequestMapping("/api/v1/admin")
class ProfileController {

    private final ProfileService profileService;

    ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    ResponseEntity<ProfileView> current() {
        return ResponseEntity.ok(ProfileView.of(profileService.ensureProfile()));
    }

    @PutMapping("/profile")
    ResponseEntity<?> update(@RequestBody ProfileRequest request) {
        if (request.headline() == null || request.headline().isBlank()) {
            return ResponseEntity.badRequest().body("headline is required");
        }
        if (request.skills() == null || request.skills().isEmpty()) {
            return ResponseEntity.badRequest().body("skills must not be empty");
        }

        ProfileProperties properties = new ProfileProperties(
                request.headline(),
                request.skills(),
                Boolean.TRUE.equals(request.remoteOk()),
                request.preferredLocations() == null ? List.of() : request.preferredLocations(),
                request.minSalary());
        Profile updated = profileService.update(properties, request.summary());
        return ResponseEntity.ok(ProfileView.of(updated));
    }

    record ProfileRequest(
            String headline,
            String summary,
            List<String> skills,
            List<String> preferredLocations,
            Boolean remoteOk,
            Long minSalary) {
    }

    record ProfileView(
            Long id,
            int version,
            String headline,
            String summary,
            List<String> skills,
            List<String> preferredLocations,
            boolean remoteOk,
            Long minSalary,
            String updatedAt) {

        static ProfileView of(Profile profile) {
            return new ProfileView(
                    profile.id(),
                    profile.version(),
                    profile.headline(),
                    profile.summary(),
                    profile.skills(),
                    profile.preferredLocations(),
                    profile.remoteOk(),
                    profile.minSalary(),
                    profile.updatedAt() == null ? null : profile.updatedAt().toString());
        }
    }
}
