-- Owner: ingest
-- Purpose: durable asynchronous launch-news/digest work and partial publication progress.
-- Compatibility: requires existing V0000-V0002 schema; no existing data is removed.
-- Rollback: stop the worker and archive jobs before dropping this table.
-- Verification: queue claim, idempotent submission, restart recovery, and progress rollback tests.
CREATE TABLE news_publish_jobs (
    id uuid PRIMARY KEY,
    type varchar(30) NOT NULL CHECK (type IN ('LAUNCH_NEWS', 'DAILY_DIGEST')),
    status varchar(30) NOT NULL CHECK (status IN ('QUEUED', 'RUNNING', 'COMPLETED', 'COMPLETED_WITH_ERRORS', 'FAILED', 'INTERRUPTED')),
    request_key varchar(200) NOT NULL UNIQUE,
    requested_by bigint NOT NULL,
    payload text NOT NULL,
    created_post_ids text NOT NULL,
    result text,
    error_code varchar(60),
    created_at timestamp with time zone NOT NULL,
    started_at timestamp with time zone,
    finished_at timestamp with time zone
);
CREATE INDEX idx_news_jobs_queue ON news_publish_jobs (status, created_at);
