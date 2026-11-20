-- Owner: board
-- Purpose: 제목·본문 검색(LIKE '%검색어%')이 테이블 전체를 읽지 않도록 trigram 인덱스를 둔다(ADR-014).
-- Tables: posts
-- Compatibility: 열과 데이터는 그대로다. pg_trgm 확장을 만든다(PostgreSQL 13부터 DB 소유자가 만들 수 있다).

CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_posts_title_trgm ON public.posts USING gin (lower(title) gin_trgm_ops);

CREATE INDEX idx_posts_content_trgm ON public.posts USING gin (lower(content) gin_trgm_ops);
