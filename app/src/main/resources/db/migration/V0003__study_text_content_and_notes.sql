-- Owner: study
-- Purpose: 파일 300쪽 분량까지 담도록 자료 본문을 text로 바꾸고, 변환하며 놓친 것을 남길 열을 더한다(ADR-009).
-- Tables: study_sources(content를 text로, extraction_notes 추가)
-- Compatibility: varchar에서 text로 바꿔도 데이터는 그대로다.
-- Rollback: extraction_notes를 지우고 content를 character varying(20000)으로 되돌린다. 2만 자를 넘는 행이 있으면 되돌릴 수 없다.
-- Verification: 빈 DB에 V0000~V0003을 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

ALTER TABLE public.study_sources
    ALTER COLUMN content TYPE text,
    ADD COLUMN extraction_notes character varying(1000);
