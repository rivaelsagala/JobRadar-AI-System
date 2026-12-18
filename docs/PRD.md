# LokerRadar — Product Requirements Document

Status: v1 implemented (synced 2026-12-17)
Owner: Rivael Sagala
Last updated: 2026-12-17

## 1. Problem

Applicant volume per posting is high and the useful window is short. Postings
are typically screened in the first 24–48 hours, so a candidate who discovers a
role on day three competes against a full shortlist. Manual searching across
several job boards costs 30–60 minutes per day, and most of what is found is a
poor fit.

The cost is not "not searching hard enough". It is detection latency plus poor
signal-to-noise.

## 2. Goal

Notify the owner within minutes of a relevant posting going live, with a match
score and a short reason, so the decision to apply (or skip) takes seconds.

### Success metrics

| Metric | Target |
| --- | --- |
| Median time from posting to notification | < 10 minutes |
| Alerts judged relevant by owner | > 70% |
| Daily time spent searching manually | < 5 minutes |
| Score precision (owner marks alert useful) | > 0.7 |

### Non-goals

- No web dashboard. The system is backend-only; Telegram is the client.
- No auto-apply. The human decides and applies.
- No CV generation or cover-letter writing in v1.
- No support for scraping sites that forbid it in their terms of service.

## 3. Users

Single-user system in v1 (the owner). Multi-user is explicitly out of scope, but
the data model keeps a `profile` table so the system is not hard-wired to one
person.

## 4. Scope — v1 (implemented)

1. Ingest postings from Glints Indonesia on a schedule (15 min fixed delay).
2. Normalize and deduplicate postings.
3. Prefilter, embed, vector-search and LLM-rerank each posting against the
   owner's profile (stored in the database).
4. Send a Telegram alert for postings above the threshold, respecting quiet
   hours and dedupe.
5. Track application status per posting, with history.

## 5. Sources

| Source | Access | Status |
| --- | --- | --- |
| Glints (glints.com/id, explore page) | Public listing page; robots.txt allows; data lives in `__NEXT_DATA__` | **active** |
| Kalibrr | Public listing page, robots allows | adapter exists, **disabled**: search is not applied server-side |
| JobStreet | robots.txt disallows `*/job/`, `/api/jobsearch/`, `*?` | **excluded** (rule: respect robots.txt) |
| Remotive, Arbeitnow | public APIs | adapters kept dormant, data removed by V3; not in `SOURCES_ENABLED` |

Glints URL default: `keyword=developer&country=ID&locationId=<DKI Jakarta province>&locationName=DKI+Jakarta&lowestLocationLevel=2`,
which returns all five Jakarta cities. Rows are filtered in the adapter:
`country.code = ID` and title matches a software/IT role keyword list
(`TechRoleTitles`). Location is stored as `"District, City"` (e.g.
`Setiabudi, Jakarta Selatan`) so the prefilter can match the city.

Rules:

- Respect `robots.txt` and published rate limits.
- Send an identifiable User-Agent (`INGEST_USER_AGENT`).
- Never authenticate as a user to scrape a logged-in surface.
- Every adapter is independently enable-able via `SOURCES_ENABLED`.

## 6. Functional requirements

### FR-1 Ingest

- Poll each enabled source on `INGEST_INTERVAL` (default `PT15M`, fixed delay;
  first run at startup).
- Produce one `job_posting` row per unique posting.
- Record every run in `source_run` with `fetched`, `inserted`, `duplicated`,
  `failed`, `started_at`, `finished_at`, `error` — failures included.
- Raw payload is not persisted (only mapped `RawJob` fields).

### FR-2 Normalize and dedupe

- Map source fields to `RawJob` → `job_posting`.
- Dedupe by `url` first, then by `content_hash` (SHA-256 over normalized
  `title|company|location|description`).
- Duplicates update `last_seen_at` only.

### FR-3 Score pipeline (automatic)

Run by `PipelineService` after every ingest tick when `PIPELINE_ENABLED=true`:

1. **Prefilter (no API cost).** Rules: `SkillSignalRule` (whole-word/phrase
   skills, ≥ `MIN_SKILL_HITS`), `LocationRule` (remote if `remote_ok`, else
   location contains a preferred location), `EmploymentTypeRule` (rejects only
   blocked keywords such as intern/werkstudent/part_time/freelance; unknown
   labels pass). Rejected postings are marked `prefilter_rejected=true` and
   never scanned again (reset by `POST /api/v1/admin/rescore`).
2. **Embedding.** `title + description` (8 000 chars) through the configured
   embedding model, cached per `content_hash` in `job_embedding` (vector 1536).
3. **Vector similarity.** Top K (`RERANK_TOP_K`, default 20) against the profile
   text vector (`headline + skills`) using pgvector cosine distance.
4. **LLM rerank.** Structured JSON `{score, reasons, redFlags, seniority,
   recommend}`. Cached by `(job_id, profile_version, prompt_version)`. Hard daily
   cap `RERANK_DAILY_BUDGET` (default 300) — the pipeline stops calling the model
   when exhausted.
5. **Notify.** Telegram alert when `score >= SCORE_THRESHOLD`.

### FR-4 Notify

- One message per posting: title, company, location, remote, score, seniority,
  up to three reasons, link, inline buttons `Apply / Skip / Applied`.
- Deduplicated by `(job_id, chat_id)` in `notification`; the claim is released
  if sending fails.
- Quiet hours `23:00–07:00` `Asia/Jakarta` (`NOTIFY_QUIET_FROM/TO/`…): normal
  scores are held (not claimed) and retried later; `score >= 90` bypasses.
- Inline buttons post to `/api/v1/telegram/webhook`, authenticated by
  `X-Telegram-Bot-Api-Secret-Token` (`TELEGRAM_WEBHOOK_SECRET`).

### FR-5 Profile

- The profile lives in the database (`profile`), seeded from
  `docs/CV Rivael Sugianto Sagala.pdf` by migration V4 (version 2).
- `PUT /api/v1/admin/profile` stores the next version; environment `PROFILE_*`
  is only a fallback when the table is empty.

### FR-6 Track

- Application states: `NEW`, `VIEWED`, `APPLIED`, `INTERVIEW`, `OFFER`,
  `REJECTED`, `SKIPPED`.
- Transitions validated on the entity: `NEW → VIEWED|APPLIED|SKIPPED`,
  `VIEWED → APPLIED|SKIPPED`, `APPLIED → INTERVIEW|REJECTED`,
  `INTERVIEW → OFFER|REJECTED`; anything else `409`.
- Every transition writes `application_event` (from, to, occurred_at).

## 7. Data model

```
profile(id, version, headline, summary, skills jsonb, preferred_locations jsonb,
        remote_ok boolean, min_salary bigint, updated_at)

job_posting(id, source, external_id, url unique, title, company, location,
            employment_type, remote boolean, description text,
            posted_at timestamptz, first_seen_at, last_seen_at,
            content_hash, status, canonical_id,
            prefilter_rejected boolean default false, prefiltered_at timestamptz)   -- V2

job_embedding(job_id pk, embedding vector(1536), model, created_at)   -- HNSW cosine

job_score(id, job_id, profile_version, prompt_version, score int,
          reasons jsonb, red_flags jsonb, seniority, recommend boolean,
          model, scored_at, unique(job_id, profile_version, prompt_version))

notice: notification(id, job_id, chat_id, score, telegram_message_id, sent_at,
          unique(job_id, chat_id))                                     -- FR-4 dedupe

application(id, job_id unique, status, applied_at, notes, next_action_at, updated_at)
application_event(id, application_id, from_status, to_status, occurred_at)   -- FR-6 history

source_run(id, source, started_at, finished_at, fetched, inserted, duplicated, failed, error)
```

Indexes: `job_posting(url)`, `content_hash`, `first_seen_at desc`,
partial index `first_seen_at desc WHERE prefilter_rejected = false`,
HNSW on `job_embedding.embedding`, `job_score(score desc)`.

Migrations (forward-only): `V1` baseline · `V2` prefilter marks · `V3` drop
legacy sources data · `V4` profile from CV.

## 8. Interfaces

Backend-only. `/api/v1/**` requires `Authorization: Bearer <ADMIN_TOKEN>` except
the Telegram webhook (its own secret header). Actuator is public on localhost.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/actuator/health` | Liveness |
| GET | `/actuator/metrics/lokerradar.ingest.run` | Run count/duration per source |
| GET | `/actuator/metrics/lokerradar.ingest.postings` | Counters by source/result |
| POST | `/api/v1/admin/ingest?source=` | Trigger one ingest run |
| GET | `/api/v1/admin/prefilter?limit=` | Funnel stats + rejections per rule |
| POST | `/api/v1/admin/embed?limit=` | Embed postings (cached) |
| POST | `/api/v1/admin/rerank?limit=` | LLM rerank (cached, budgeted) |
| POST | `/api/v1/admin/notify?limit=` | Notify scored postings |
| POST | `/api/v1/admin/notify/test` | Channel smoke test |
| POST | `/api/v1/admin/rescore` | Reset prefilter marks + re-run pipeline |
| GET | `/api/v1/admin/profile` | Current profile |
| PUT | `/api/v1/admin/profile` | Store next profile version |
| GET | `/api/v1/jobs?minScore=&status=&limit=` | Scored postings + latest score |
| GET | `/api/v1/applications/{jobId}` | Tracker state |
| PATCH | `/api/v1/applications/{jobId}` | Move tracker state |
| POST | `/api/v1/telegram/webhook` | Telegram callback updates |

Telegram bot commands (`/start`, `/threshold 80`, `/mute 2h`, `/stats`) are
**not implemented** yet.

## 9. Non-functional requirements

- **Idempotency:** re-running ingest produces no duplicate rows (proved).
- **Failure:** one failing source does not abort the others; errors land in
  `source_run`; retries 3× with backoff on `RestClientException`.
- **Secrets:** environment variables only; `.env` is gitignored; tokens never
  logged.
- **Observability:** metrics `lokerradar.ingest.postings`,
  `lokerradar.ingest.run`; logs are `key=value` lines including `runId`.
- **Cost ceiling:** prefilter before embeddings/LLM; embedding cache per
  `content_hash`; score cache; daily LLM cap; embedding calls are not budgeted.
- **Startup:** ~10 s in container; steady heap well under 512 MB.

## 10. Deployment

- Multi-stage `Dockerfile` (build with Maven, runtime `eclipse-temurin:21-jre-alpine`,
  non-root user, `HEALTHCHECK` on `/actuator/health`).
- `docker compose` with `postgres` (pgvector) + `app` (this image).
- Migrations via Flyway on startup, forward-only.
- HTTPS/Caddy and a public webhook URL are not set up yet (deployment step).

## 11. Risks

| Risk | Impact | Mitigation |
| --- | --- | --- |
| Glints page structure changes | Feed loss | `NextDataPage` failure is recorded in `source_run`; adapter isolated |
| Single source (Glints page 1 only) | Missed postings | planned: pagination; Kalibrr/JSearch alternatives |
| Rate limiting or blocking | Missed postings | 15-min fixed delay, identified UA, bounded retries |
| LLM cost creep | Budget overrun | prefilter, embedding cache, score cache, daily cap |
| Score drift after profile/prompt change | Bad alerts | score cache keyed by profile_version + prompt_version; `/admin/rescore` |
| Stale postings | Wasted applications | not implemented yet (status EXPIRED never set) |

## 12. Roadmap status

| Phase | Deliverable | State |
| --- | --- | --- |
| 1 | Skeleton, schema, one source, dedupe, health | done (Glints now the source) |
| 2 | Prefilter + embeddings + pgvector search | done |
| 3 | LLM rerank + Telegram + quiet hours | done (webhook needs public URL) |
| 4 | Tracker, `/stats`, response-rate | tracker done; bot commands pending |
| 5 | CI pipeline, container publish, VPS deploy, README | Dockerfile + compose + README done; CI/VPS pending |

## 13. Acceptance criteria (v1)

- [x] Enabled source ingests on schedule with a recorded run each (Glints, 15 min)
- [x] Re-running ingest produces zero duplicate rows (verified: `inserted=0, duplicated=N`)
- [x] A new posting reaches Telegram with a score and reasons automatically
- [x] Alerts respect the threshold and quiet hours
- [x] Application status can be moved through states and is persisted with history
- [x] `docker compose up` builds and starts app + postgres from `.env`
- [x] No secret appears in git history (repo not yet initialized; `.env` is gitignored)
- [ ] Three sources ingest on schedule — **only Glints is active by decision 2026-12-17**
