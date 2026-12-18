package com.agentai.lokerradar.api;

import com.agentai.lokerradar.ingest.IngestService;
import com.agentai.lokerradar.ingest.IngestSummary;
import com.agentai.lokerradar.ingest.SourceRegistry;
import com.agentai.lokerradar.ingest.UnknownSourceException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

    private final SourceRegistry registry;
    private final IngestService ingestService;

    AdminController(SourceRegistry registry, IngestService ingestService) {
        this.registry = registry;
        this.ingestService = ingestService;
    }

    @PostMapping("/ingest")
    ResponseEntity<IngestSummary> ingest(@RequestParam("source") String source) {
        try {
            return ResponseEntity.ok(ingestService.run(registry.byName(source)));
        } catch (UnknownSourceException unknown) {
            return ResponseEntity.notFound().build();
        }
    }
}
