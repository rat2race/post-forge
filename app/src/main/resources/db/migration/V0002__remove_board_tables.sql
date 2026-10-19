-- Owner: app
-- Purpose: 게시판을 release/postforge의 기술 블로그로 분리하면서 이 앱의 게시판 표를 지운다(ADR-009).
-- Tables: posts, post_tags, comments, post_like, comment_like (모두 삭제)
-- Compatibility: 게시판 데이터는 버린다. 기술 블로그 앱과 같은 DB를 쓰면 그 앱의 데이터가 지워지므로 DB를 나눈다.
-- Rollback: V0000의 게시판 표 정의로 다시 만든다. 지운 데이터는 돌아오지 않는다.
-- Verification: 빈 DB에 V0000~V0002를 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

DROP TABLE public.comment_like, public.post_like, public.post_tags, public.comments, public.posts;
