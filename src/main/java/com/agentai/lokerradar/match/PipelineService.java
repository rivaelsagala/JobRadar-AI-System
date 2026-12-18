package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.ingest.JobPostingStore;
import com.agentai.lokerradar.match.RerankProperties;
import com.agentai.lokerradar.notify.Notifier;
import com.agentai.lokerradar.notify.NotifyOutcome;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

/**
 * The funnel as one automatic pass: prefilter (free) → embed survivors (cached)
 * → nearest neighbours of the profile → rerank the top K (budget-capped,
 * cached) → notify. Every stage can reject, and rejections are free.
 */
@Service
public class PipelineService implements Pipeline {

    private static final Logger log = LoggerFactory.getLogger(PipelineService.class);

    private final JobPostingStore postings;
    private final ProfileStore profiles;
    private final Prefilter prefilter;
    private final EmbeddingService embeddingService;
    private final VectorSearch vectorSearch;
    private final Reranker reranker;
    private final Notifier notifier;
    private final PipelineProperties properties;
    private final EmbeddingModel embeddingModel;
    private final RerankProperties rerankProperties;
    private final Clock clock;

    public PipelineService(
            JobPostingStore postings,
            ProfileStore profiles,
            Prefilter prefilter,
            EmbeddingService embeddingService,
            VectorSearch vectorSearch,
            Reranker reranker,
            Notifier notifier,
            PipelineProperties properties,
            EmbeddingModel embeddingModel,
            RerankProperties rerankProperties,
            Clock clock) {
        this.postings = postings;
        this.profiles = profiles;
        this.prefilter = prefilter;
        this.embeddingService = embeddingService;
        this.vectorSearch = vectorSearch;
        this.reranker = reranker;
        this.notifier = notifier;
        this.properties = properties;
        this.embeddingModel = embeddingModel;
        this.rerankProperties = rerankProperties;
        this.clock = clock;
    }

    @Override
    public PipelineStats run() {
        Optional<Profile> maybeProfile = profiles.active();
        if (maybeProfile.isEmpty()) {
            log.warn("pipeline skipped: no active profile");
            return PipelineStats.empty();
        }
        Profile profile = maybeProfile.get();

        List<JobPosting> candidates = postings.unscored(
                properties.batchSize(), profile.version(), rerankProperties.promptVersion());
        Map<Long, JobPosting> survivors = new LinkedHashMap<>();
        int rejected = 0;

        for (JobPosting posting : candidates) {
            if (prefilter.evaluate(posting, profile).accepted()) {
                survivors.put(posting.id(), posting);
            } else {
                postings.markPrefilterRejected(posting.id(), clock.instant());
                rejected++;
            }
        }

        if (survivors.isEmpty()) {
            log.info("pipeline scanned={} prefilterRejected={} survivors=0", candidates.size(), rejected);
            return new PipelineStats(candidates.size(), rejected, 0, 0, 0, 0, 0);
        }

        int embedded = 0;
        for (JobPosting posting : survivors.values()) {
            EmbeddingOutcome outcome = embeddingService.embed(posting);
            embedded += outcome.embedded();
        }

        float[] profileVector = embeddingModel.embed(profileText(profile));
        List<VectorHit> ranked = vectorSearch.topK(profileVector, properties.topK());

        int reranked = 0;
        int cached = 0;
        int skippedBudget = 0;
        int notified = 0;

        for (VectorHit hit : ranked) {
            JobPosting posting = survivors.get(hit.jobId());
            if (posting == null) {
                continue;
            }

            RerankOutcome outcome = reranker.score(posting, profile);
            switch (outcome.status()) {
                case SCORED -> reranked++;
                case CACHED -> cached++;
                case SKIPPED -> skippedBudget++;
                case FAILED -> {
                    // counted through the reranker log; nothing more to leak here
                }
            }

            if (outcome.result() != null) {
                NotifyOutcome sent = notifier.notify(posting, outcome.result());
                if (sent.status() == NotifyOutcome.Status.SENT) {
                    notified++;
                }
            }
        }

        PipelineStats stats = new PipelineStats(
                candidates.size(), rejected, embedded, reranked, cached, skippedBudget, notified);
        log.info("pipeline scanned={} prefilterRejected={} embedded={} reranked={} cached={} "
                        + "skippedBudget={} notified={}",
                stats.scanned(), stats.prefilterRejected(), stats.embedded(), stats.reranked(),
                stats.cached(), stats.skippedBudget(), stats.notified());
        return stats;
    }

    private static String profileText(Profile profile) {
        return profile.headline() + "\n" + String.join(", ", profile.skills());
    }

    static List<Long> rankedIds(List<VectorHit> hits) {
        List<Long> ids = new ArrayList<>(hits.size());
        for (VectorHit hit : hits) {
            ids.add(hit.jobId());
        }
        return ids;
    }
}
