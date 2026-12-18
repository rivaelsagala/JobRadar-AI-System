# ADR 0001 — Three-stage job matching

- Status: Accepted
- Date: 2025-12-15
- Deciders: Rivael Sagala

## Context

The system must decide, for every ingested posting, whether it is worth an
alert. Posting volume per day is in the hundreds; the owner reads every alert on
a phone, so a false positive costs attention and a false negative costs an
opportunity.

Three constraints shape the decision:

1. **Cost.** Every LLM call is metered. Scoring every posting with a chat model
   multiplies cost by the prefilter's discard ratio.
2. **Latency.** The product is a notification within minutes. A serial pipeline
   of hundreds of model calls cannot meet that on a 2 vCPU VPS.
3. **Explainability.** The owner must see *why* a posting scored high. A bare
   number is not actionable, and an unexplained score is not debuggable.

## Decision

Match in three stages, each cheaper than the next and each able to reject:

1. **Deterministic prefilter.** Skill-keyword overlap, title match, location,
   employment type. No external calls. Configurable minimum hit count.
2. **Vector similarity.** Embed the posting and the profile with
   `openai/text-embedding-3-small` through OpenRouter; keep the top K by cosine
   distance in pgvector.
3. **LLM rerank.** Send the surviving top K to a chat model with the profile and
   require structured JSON: `score`, `reasons[]`, `redFlags[]`, `seniority`,
   `recommend`.

Scores are cached by `(job_id, profile_version, prompt_version)`.

## Alternatives considered

**A. LLM-only scoring.** Simplest to build, best quality per posting. Rejected:
cost scales with total volume, latency fails the minutes-level target, and a
prompt change forces a full re-score of the archive.

**B. Embeddings-only.** Cheap and fast. Rejected as the sole signal: cosine
similarity cannot reason about seniority, "5+ years required", or a stack the
owner has never used. It ranks related text, not fit.

**C. Keyword rules with hand-written weights.** Fully deterministic and free.
Rejected: it cannot distinguish "React developer" from "React Native intern", and
every new source needs manual tuning.

**D. Hosted matching service.** Rejected: adds a vendor, a cost, and a data
export of the owner's profile for a small personal tool.

## Consequences

Positive:

- Cost is bounded by the prefilter ratio and the daily cap, not by total volume.
- The top-K stage keeps latency predictable.
- Reasons and red flags give the owner something to act on.
- Each stage is testable in isolation; the prefilter and the cosine ranking need
  no network at all.

Negative:

- Three moving parts instead of one. A bug in the prefilter silently removes
  good postings, and nothing alerts on a false negative.
- Embedding drift: changing the embedding model invalidates stored vectors and
  requires a backfill.
- Prompt changes need a version bump, otherwise cached scores lie.

Mitigations:

- Log prefilter discard counts per run; review weekly for a week after any rule
  change.
- Treat the embedding model name as part of the vector row's identity.
- Bump `prompt-version` whenever the rerank prompt changes; the cache key makes
  the old scores unreachable rather than wrong.

## Follow-ups

- Measure prefilter recall on a hand-labelled sample of 100 postings before
  trusting it.
- Revisit if the daily volume exceeds ~2,000 postings: at that point a local
  embedding model may beat per-token pricing.
