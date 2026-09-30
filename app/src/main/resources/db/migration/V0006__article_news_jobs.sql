-- Owner: ingest. Preserve source article snapshots and retryable article/embedding work.
-- Existing manual jobs keep their terminal failure behavior.
ALTER TABLE news_publish_jobs DROP CONSTRAINT news_publish_jobs_type_check;
ALTER TABLE news_publish_jobs ADD CONSTRAINT news_publish_jobs_type_check
    CHECK (type IN ('LAUNCH_NEWS', 'DAILY_DIGEST', 'NEWS_ARTICLE', 'NEWS_EMBEDDING'));
ALTER TABLE news_publish_jobs ADD COLUMN next_attempt_at timestamp with time zone;
CREATE INDEX idx_news_jobs_retry ON news_publish_jobs (next_attempt_at)
    WHERE next_attempt_at IS NOT NULL;
