# Async news jobs and administrator grants

> For agentic workers: use bounded subagent-driven implementation and targeted verification.

**Goal:** Return durable job acceptance for manual launch/digest and safely grant ADMIN to another active account.
**Architecture:** One PostgreSQL job row per request, one background worker instance, persisted partial post IDs. No external broker. LLM work runs outside database transactions. Article writes and progress commit together.
**Tech Stack:** Existing Spring Boot/JPA/Jackson/PostgreSQL, Java executors; no new dependencies.
**Spec:** User request and agreed API/security boundaries in this session.

## Constraints

- Preserve unrelated working changes. No production schema changes, service restart, commit, or push in this task.
- One enabled worker instance; QUEUED jobs survive restart; interrupted RUNNING jobs are marked INTERRUPTED, never blindly replayed.
- Manual requests accept optional Idempotency-Key scoped by requester and job type; same key with different payload returns 409.
- API and cron enqueue through the same application service. Collection-only endpoint remains synchronous.
- Existing partial publish/skip results are preserved. Status COMPLETED means processing finished; inspect result counts for publication outcome.
- Administrator endpoint requires authenticated ADMIN, verifies current DB role and account status, rejects self/bot/inactive targets.

## Implementation

- [x] Auth: PUT /api/admin/accounts/{accountId}/roles/admin; real route security and service tests.
- [x] Ingest: add progress callbacks inside launch/digest recorder transactions, preserve synchronous use-case signatures.
- [x] AI: publishing-specific 210s HTTP/1.1 client, no automatic retry; interactive chat remains unchanged.
- [x] Ingest: persistent job entity/repository/service/worker with submission, readback, recovery, and atomic progress tests.
- [x] Presentation/scheduling: return 202 + Location/job ID, add status GET, enqueue scheduled work.
- [x] App: Flyway migrations for job rows and digest uniqueness; worker disabled in test profile; publishing timeout binding.
- [x] Docs: API examples, job semantics, deployment prerequisites (existing prod Flyway is unmanaged), single-worker limit.
- [x] Verify auth/AI/ingest/app suites, architecture checks, real PostgreSQL migration constraints, and bootJar.

## Verification evidence

`./gradlew check -PexcludeTags=integration :app:bootJar --console=plain` passed: 577 tests, zero failures/errors. Real PostgreSQL 18/pgvector migration checks passed for V0000–V0004, job-key uniqueness, digest uniqueness, and partial-failure state. No production deployment or database mutation performed.
