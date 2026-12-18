# AGENTS.md — LokerRadar

Conventions for anyone (human or agent) changing this repository.
Read this before the first edit, and keep it current when a decision changes.

## What this is

Backend-only job watcher. It polls job sources, scores postings against one
profile, and sends Telegram alerts. There is no web UI by design — Telegram is
the client. See `docs/PRD.md` for scope. Do not add a frontend without a written
decision in `docs/adr/`.

## Stack

- Java 21, Spring Boot 4.2.0 (Maven, `./mvnw`)
- PostgreSQL 16 with pgvector
- Spring AI 2.1.0 (OpenAI-compatible client pointed at OpenRouter)
- Flyway for schema, Testcontainers for integration tests
- Docker Compose for local and production

## Layout

```
com.agentai.lokerradar
├── source/     # one class per job source; implements JobSource
├── ingest/     # scheduling, normalization, dedupe
├── match/      # prefilter, embeddings, LLM rerank
├── notify/     # Telegram delivery, quiet hours
├── tracker/    # application states
└── common/     # config, errors, shared types
```

Rules:

- A new source is one class plus one config entry. Never edit existing adapters.
- `source/` and `notify/` never touch the database directly; they return values.
- `match/` never performs HTTP calls itself; it goes through the AI client bean.

## Commands

```
./mvnw -q compile          # must pass before any commit
./mvnw test                # unit + Testcontainers
./mvnw -q spotless:apply   # formatting (if configured)
docker compose up -d       # local postgres + app
```

## Code rules

- Constructor injection only. No field injection.
- No `@Autowired` on fields, no `new` for beans.
- Configuration via `@ConfigurationProperties` records, not scattered `@Value`.
- All external calls need a timeout and a bounded retry. No unbounded loops.
- Log with structured key-value pairs, never string concatenation of secrets.
- Any new public method gets a test. Bug fixes get a regression test first.
- Money, scores, and counts are never `double` where an integer is exact.

## Data rules

- Migrations are forward-only. Never edit an applied migration.
- `job_posting.url` is unique; `content_hash` is the dedupe key across sources.
- Every ingest run writes exactly one `source_run` row, including failures.
- Deleting data is not allowed outside a migration. Mark `status` instead.

## Secrets

- Environment variables only. `.env` is gitignored; `.env.example` documents keys with empty values.
- Never log a token or a full Authorization header.
- Test fixtures use fake keys.

## Cost discipline

- The prefilter must run before any LLM call. A pull request that calls the model
  for every posting is rejected.
- Embeddings are cached per `content_hash`. Re-embedding unchanged text is a bug.
- Respect the daily LLM budget cap in configuration.

## Git

- Conventional commits: `feat:`, `fix:`, `refactor:`, `docs:`, `test:`, `chore:`.
- One concern per commit. Do not mix formatting with behaviour.
- Branch per feature; no direct pushes to `main` after the first deploy.
- No `git push --force`, no `reset --hard` on shared branches.

## Definition of done

1. `./mvnw -q compile` passes.
2. `./mvnw test` passes.
3. New behaviour is documented in `docs/PRD.md` or an ADR.
4. No secret, no TODO without an issue reference.
5. The change is described in one sentence a non-developer understands.
