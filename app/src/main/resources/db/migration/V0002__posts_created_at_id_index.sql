-- Owner: board
-- Purpose: 글 목록이 한 쪽의 id를 인덱스만 읽어 고르도록 최신순 인덱스에 id를 넣는다(ADR-013).
-- Tables: posts
-- Compatibility: 열과 데이터는 그대로다. 최신순 정렬은 새 인덱스가 그대로 받는다.

CREATE INDEX idx_posts_created_at_id ON public.posts USING btree (created_at DESC, id DESC);

DROP INDEX public.idx_posts_created_at;
