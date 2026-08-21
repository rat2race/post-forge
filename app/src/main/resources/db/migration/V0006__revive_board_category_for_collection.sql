-- Owner: app
-- Purpose: V0004가 드롭한 board category 축의 부활. 역할이 게시판 분류에서 수집 정책 단위로 바뀌어
--          tracked_keywords의 분야(category)가 자동 게시글의 board_category로 흐른다. 근거: ADR-005.
-- Tables: posts, tracked_keywords
-- Compatibility: 기존 행은 GENERAL로 백필한 뒤 NOT NULL을 강제하므로 안전하다.
-- Rollback: DROP INDEX IF EXISTS idx_posts_board_category;
--           ALTER TABLE posts DROP COLUMN IF EXISTS board_category;
--           ALTER TABLE tracked_keywords DROP COLUMN IF EXISTS category;
--           V0004 이전의 per-row 값은 복구되지 않는다.
-- Verification: Flyway 적용 후 Hibernate ddl-auto=validate가 Post.boardCategory, TrackedKeyword.category를 통과한다.

ALTER TABLE posts
    ADD COLUMN IF NOT EXISTS board_category varchar(30);

UPDATE posts
SET board_category = 'GENERAL'
WHERE board_category IS NULL;

ALTER TABLE posts
    ALTER COLUMN board_category SET DEFAULT 'GENERAL',
    ALTER COLUMN board_category SET NOT NULL;

ALTER TABLE posts
    DROP CONSTRAINT IF EXISTS posts_board_category_check;

ALTER TABLE posts
    ADD CONSTRAINT posts_board_category_check
        CHECK (board_category IN ('GENERAL', 'DIGITAL', 'APPLIANCE', 'LIVING', 'HEALTH', 'BEAUTY', 'SPORTS'));

CREATE INDEX IF NOT EXISTS idx_posts_board_category
    ON posts (board_category);

ALTER TABLE tracked_keywords
    ADD COLUMN IF NOT EXISTS category varchar(30);

UPDATE tracked_keywords
SET category = 'GENERAL'
WHERE category IS NULL;

ALTER TABLE tracked_keywords
    ALTER COLUMN category SET DEFAULT 'GENERAL',
    ALTER COLUMN category SET NOT NULL;

ALTER TABLE tracked_keywords
    DROP CONSTRAINT IF EXISTS tracked_keywords_category_check;

ALTER TABLE tracked_keywords
    ADD CONSTRAINT tracked_keywords_category_check
        CHECK (category IN ('GENERAL', 'DIGITAL', 'APPLIANCE', 'LIVING', 'HEALTH', 'BEAUTY', 'SPORTS'));
