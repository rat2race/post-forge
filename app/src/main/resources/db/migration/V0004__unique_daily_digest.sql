-- Owner: board
-- Purpose: prevent duplicate category/date digest posts on retries or competing publishers.
-- Compatibility: fails if historical duplicate digest titles exist; investigate instead of deleting them automatically.
-- Rollback: DROP INDEX uk_posts_daily_digest_category_title;
-- Verification: duplicate DAILY_DIGEST rejected; ordinary posts may share a title.
CREATE UNIQUE INDEX uk_posts_daily_digest_category_title
    ON posts (board_category, title) WHERE category = 'DAILY_DIGEST';
