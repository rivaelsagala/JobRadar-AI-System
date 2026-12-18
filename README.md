# LokerRadar

Backend-only job watcher for one candidate. It polls **Glints Indonesia (DKI Jakarta, software roles)**, filters cheaply, scores with embeddings + an LLM, and alerts over **Telegram** within minutes. There is no web UI: Telegram is the client.

## How it works

```
Glints explore page (DKI Jakarta · keyword=developer)
        │  ingest every 15 minutes (fixed delay)
        ▼
IngestService ── dedupe by url, then content_hash ──► job_posting + source_run
        │
        ▼  (same scheduler tick, PIPELINE_ENABLED=true)
PipelineService
  1. Prefilter (free, deterministic)   skills · location · employment type
  2. Embedding (cached per content_hash)  text-embedding-3-small → pgvector
  3. Vector search top-K against the profile vector
  4. LLM rerank (cached by job+profile_version+prompt_version, daily budget hard-stop)
  5. Telegram notify (threshold, quiet hours, dedupe per job+chat)
        │
        ▼
telegram alert with Apply / Skip / Applied buttons
        │  (needs a public webhook URL + TELEGRAM_WEBHOOK_SECRET)
        ▼
Tracker: application state machine + application_event history
```

## Stack

- Java 21, Spring Boot 4.2 (Maven wrapper `./mvnw`)
- PostgreSQL 16 + pgvector (`pgvector/pgvector:pg16`), Flyway migrations V1–V4
- Spring AI 2.1 (OpenAI-compatible client through OpenRouter: chat + embeddings)
- Telegram Bot API
- JUnit 5 + Testcontainers (88 tests)
- Multi-stage Dockerfile (non-root, healthcheck) and docker compose (postgres + app)

## Run it

```bash
cp .env.example .env          # fill the values below
docker compose up -d --build  # postgres on 127.0.0.1:5434, app on 127.0.0.1:8080
curl http://localhost:8080/actuator/health
```

Without compose (image already built):

```bash
docker build -t lokerradar:dev .
docker run -d --name lokerradar-app --network lokerradar_default -p 127.0.0.1:8080:8080 \
  --env-file .env \
  -e DB_URL=jdbc:postgresql://lokerradar-postgres:5432/lokerradar \
  -e DB_USER=lokerradar -e DB_PASSWORD=root lokerradar:dev
```

Local run from an IDE works too: `application.yaml` imports `./.env` (`spring.config.import`), so Spring Boot and docker compose read the same file.

### Required `.env` keys

| Key | Meaning |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | JDBC connection (inside compose: `postgres:5432`) |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` | database container (host port default 5434) |
| `AI_BASE_URL`, `AI_API_KEY`, `AI_CHAT_MODEL`, `AI_EMBEDDING_MODEL` | OpenRouter (OpenAI-compatible) |
| `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID` | alert destination |
| `TELEGRAM_WEBHOOK_SECRET` | secret Telegram echoes back on webhook calls (needed for buttons) |
| `ADMIN_TOKEN` | bearer token for `/api/v1/**` (except the Telegram webhook) |
| `SCORE_THRESHOLD` | alert threshold (default 75) |
| `INGEST_ENABLED`, `INGEST_INTERVAL` | scheduler switch and fixed delay (`PT15M`) |
| `PIPELINE_ENABLED`, `PIPELINE_BATCH_SIZE` | automatic funnel switch and batch |
| `RERANK_DAILY_BUDGET`, `RERANK_TOP_K` | LLM budget cap and vector top-K |
| `SOURCES_ENABLED` | adapters polled by the scheduler (default `glints`) |
| `GLINTS_URL` | listing page URL; default DKI Jakarta + keyword=developer |
| `MIN_SKILL_HITS` | prefilter skill threshold (default 2) |

The **profile is stored in the database** (`profile` table, seeded from `docs/CV Rivael Sugianto Sagala.pdf` by migration V4). `PROFILE_*` env keys are only a fallback when the table is empty. Update it with `PUT /api/v1/admin/profile` (creates a new version).

## API

All `/api/v1/**` endpoints need `Authorization: Bearer <ADMIN_TOKEN>`; the Telegram webhook uses `X-Telegram-Bot-Api-Secret-Token` instead. Actuator is open.

| Method | Path | Purpose |
|---|---|---|
| GET | `/actuator/health` | liveness |
| GET | `/actuator/metrics/lokerradar.ingest.run` | ingest run count/duration per source |
| GET | `/actuator/metrics/lokerradar.ingest.postings` | fetched/inserted/duplicated/failed counters |
| POST | `/api/v1/admin/ingest?source=glints` | run one ingest now |
| GET | `/api/v1/admin/prefilter?limit=1000` | prefilter funnel stats + reasons per rule |
| POST | `/api/v1/admin/embed?limit=50` | embed postings (cache per content_hash) |
| POST | `/api/v1/admin/rerank?limit=5` | LLM rerank (cache + daily budget) |
| POST | `/api/v1/admin/notify?limit=20` | notify already-scored postings |
| POST | `/api/v1/admin/notify/test` | send one test Telegram message |
| POST | `/api/v1/admin/rescore` | clear prefilter marks + re-run pipeline for current profile version |
| GET | `/api/v1/admin/profile` | current profile |
| PUT | `/api/v1/admin/profile` | store next profile version |
| GET | `/api/v1/jobs?minScore=&status=&limit=` | scored postings (latest score) |
| GET | `/api/v1/applications/{jobId}` | tracker state |
| PATCH | `/api/v1/applications/{jobId}` | move state (`{"status":"APPLIED"}`) |
| POST | `/api/v1/telegram/webhook` | Telegram updates (callback buttons) |

States: `NEW → VIEWED/APPLIED/SKIPPED`, `APPLIED → INTERVIEW/REJECTED`, `INTERVIEW → OFFER/REJECTED`; illegal moves answer `409`.

## Data model

Flyway migrations in `src/main/resources/db/migration`:

- `V1__baseline_schema.sql` — `profile`, `job_posting`, `job_embedding (vector 1536, HNSW)`, `job_score`, `application`, `application_event`, `notification`, `source_run`
- `V2__prefilter_marks.sql` — `job_posting.prefilter_rejected`, `prefiltered_at` + partial index so rejected postings are not rescanned
- `V3__drop_legacy_sources.sql` — removes legacy global-source rows (remotive, arbeitnow)
- `V4__profile_from_cv.sql` — seeds the owner profile (version 2) from the CV

## Tests

```bash
./mvnw test          # 88 tests, Testcontainers for DB-backed tests
```
Integration tests force `lokerradar.ingest.enabled=false` so they never touch the network.

## Layout

```
com.agentai.lokerradar
├── api/       controllers + query service (admin, jobs, applications, telegram webhook)
├── common/    config properties, RestClient/Clock beans
├── ingest/    JobSource adapters wiring, dedupe, source_run, prefilter-rejection marks
├── match/     prefilter rules, embedding cache, vector search, rerank, budget, pipeline
├── notify/    Telegram client, quiet hours, dedupe, callback handler
├── source/    JobSource contract + glints/ (active), kalibrr/, remotive/, arbeitnow/ (dormant)
└── tracker/   application state machine + event history
```

## Known limitations

- Glints: only page 1 of the listing (no pagination yet); Kalibrr search cannot be filtered server-side and is disabled; JobStreet is excluded (robots.txt forbids it).
- Telegram buttons need a public HTTPS URL (tunnel/VPS) + `TELEGRAM_WEBHOOK_SECRET`; localhost cannot receive webhooks.
- Peak memory of the LLM funnel is bounded by `RERANK_DAILY_BUDGET`, but embeddings are not budgeted (only cached).
- Notifications currently depend on score ≥ `SCORE_THRESHOLD`; `recommend=false` from the model still alerts.
