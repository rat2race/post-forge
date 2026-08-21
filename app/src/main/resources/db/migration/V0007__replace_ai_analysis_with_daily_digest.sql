-- Owner: app
-- Purpose: PostCategory.AI_ANALYSIS를 DAILY_DIGEST로 교체. 제품 방향이 데일리 뉴스 브리핑 우선으로
--          바뀌면서 enum 이름도 실제 용도를 따라간다. production 참조 0건이라 추가가 아닌 rename이다.
-- Tables: posts
-- Compatibility: 방어용 UPDATE를 의도적으로 넣지 않는다. AI_ANALYSIS 행이 실존한다면 제약 추가가
--                시끄럽게 실패하는 것이 올바른 동작이다 — 조용한 데이터 재작성 금지.
-- Rollback: ALTER TABLE posts DROP CONSTRAINT IF EXISTS posts_category_check;
--           ALTER TABLE posts ADD CONSTRAINT posts_category_check
--               CHECK (category IN ('GENERAL', 'AI_ANALYSIS', 'PRODUCT_LAUNCH_NEWS'));
-- Verification: Flyway 적용 후 Hibernate ddl-auto=validate가 Post.category(PostCategory)를 통과한다.

ALTER TABLE posts
    DROP CONSTRAINT IF EXISTS posts_category_check;

ALTER TABLE posts
    ADD CONSTRAINT posts_category_check
        CHECK (category IN ('GENERAL', 'DAILY_DIGEST', 'PRODUCT_LAUNCH_NEWS'));
