package com.agentai.lokerradar.match;

import com.agentai.lokerradar.ingest.JobPosting;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Third stage of the funnel: ask the chat model for structured JSON, cache it by
 * {@code (job_id, profile_version, prompt_version)}, and stop at the daily cap.
 */
@Service
public class Reranker {

    private static final int MAX_DESCRIPTION_CHARS = 6_000;
    private static final String SYSTEM_PROMPT = """
            You score job postings for one candidate.
            Reply with JSON only, no prose and no markdown fence, using exactly this shape:
            {"score": 0, "reasons": ["..."], "redFlags": ["..."], "seniority": "junior|mid|senior|unknown", "recommend": true}
            score is 0-100. reasons are short, concrete, at most three. redFlags may be empty.
            """;

    private final ChatModel chatModel;
    private final ScoreCache cache;
    private final AiBudget budget;
    private final RerankProperties properties;
    private final ObjectMapper mapper;

    public Reranker(
            ChatModel chatModel,
            ScoreCache cache,
            AiBudget budget,
            RerankProperties properties,
            ObjectMapper mapper) {
        this.chatModel = chatModel;
        this.cache = cache;
        this.budget = budget;
        this.properties = properties;
        this.mapper = mapper;
    }

    public RerankOutcome score(JobPosting posting, Profile profile) {
        if (!properties.enabled()) {
            return RerankOutcome.skipped("rerank disabled");
        }
        if (posting.id() == null) {
            return RerankOutcome.skipped("posting not persisted");
        }

        Optional<ScoreResult> cached =
                cache.find(posting.id(), profile.version(), properties.promptVersion());
        if (cached.isPresent()) {
            return RerankOutcome.cached(cached.get());
        }

        if (!budget.tryConsume()) {
            return RerankOutcome.skipped("daily budget exhausted");
        }

        try {
            ScoreResult result = parse(ask(posting, profile));
            cache.store(posting.id(), profile.version(), properties.promptVersion(), result, properties.model());
            return RerankOutcome.scored(result);
        } catch (RuntimeException failure) {
            return RerankOutcome.failed(failure.getMessage() == null
                    ? failure.getClass().getSimpleName()
                    : failure.getMessage());
        }
    }

    private String ask(JobPosting posting, Profile profile) {
        ChatResponse response = chatModel.call(new Prompt(List.of(
                new SystemMessage(SYSTEM_PROMPT),
                new UserMessage(candidateAndPosting(profile, posting)))));

        if (response == null || response.getResult() == null) {
            throw new IllegalStateException("chat model returned no result");
        }
        return response.getResult().getOutput().getText();
    }

    private ScoreResult parse(String raw) {
        String json = stripFence(raw);
        JsonNode node = mapper.readTree(json);
        if (node.path("score").isMissingNode()) {
            throw new IllegalStateException("model reply has no score");
        }
        return new ScoreResult(
                Math.clamp(node.path("score").asInt(0), 0, 100),
                strings(node.path("reasons")),
                strings(node.path("redFlags")),
                node.path("seniority").asString("unknown"),
                node.path("recommend").asBoolean(false));
    }

    private static String stripFence(String raw) {
        if (raw == null) {
            throw new IllegalStateException("empty model reply");
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            text = firstNewline < 0 ? text.substring(3) : text.substring(firstNewline + 1);
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("model reply is not JSON");
        }
        return text.substring(start, end + 1);
    }

    private static List<String> strings(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node.isArray()) {
            node.forEach(item -> {
                if (item.isString()) {
                    values.add(item.asString());
                }
            });
        }
        return values;
    }

    private static String candidateAndPosting(Profile profile, JobPosting posting) {
        String description = posting.description() == null ? "" : posting.description();
        if (description.length() > MAX_DESCRIPTION_CHARS) {
            description = description.substring(0, MAX_DESCRIPTION_CHARS);
        }

        return """
                CANDIDATE
                headline: %s
                skills: %s
                remote_ok: %s
                preferred_locations: %s

                POSTING
                title: %s
                company: %s
                location: %s
                remote: %s
                employment_type: %s
                description:
                %s
                """.formatted(
                profile.headline(),
                String.join(", ", profile.skills()),
                profile.remoteOk(),
                String.join(", ", profile.preferredLocations()),
                posting.title(),
                posting.company(),
                posting.location(),
                posting.remote(),
                posting.employmentType(),
                description);
    }
}
