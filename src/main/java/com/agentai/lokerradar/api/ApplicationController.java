package com.agentai.lokerradar.api;

import com.agentai.lokerradar.tracker.Application;
import com.agentai.lokerradar.tracker.ApplicationStatus;
import com.agentai.lokerradar.tracker.ApplicationStore;
import com.agentai.lokerradar.tracker.IllegalApplicationTransition;
import com.agentai.lokerradar.tracker.TrackerService;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/applications")
class ApplicationController {

    private final TrackerService tracker;
    private final ApplicationStore store;

    ApplicationController(TrackerService tracker, ApplicationStore store) {
        this.tracker = tracker;
        this.store = store;
    }

    @PatchMapping("/{jobId}")
    ResponseEntity<Object> move(@PathVariable("jobId") long jobId, @RequestBody MoveRequest request) {
        try {
            return ResponseEntity.ok(ApplicationView.of(tracker.moveTo(jobId, request.status())));
        } catch (IllegalApplicationTransition refused) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(refused.getMessage());
        }
    }

    @GetMapping("/{jobId}")
    ResponseEntity<Object> status(@PathVariable("jobId") long jobId) {
        Optional<Application> application = store.findByJobId(jobId);
        return application
                .<ResponseEntity<Object>>map(found -> ResponseEntity.ok(ApplicationView.of(found)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    record MoveRequest(ApplicationStatus status) {
    }

    record ApplicationView(Long jobId, String status, String appliedAt) {
        static ApplicationView of(Application application) {
            return new ApplicationView(
                    application.jobId(),
                    application.status().name(),
                    application.appliedAt() == null ? null : application.appliedAt().toString());
        }
    }
}
