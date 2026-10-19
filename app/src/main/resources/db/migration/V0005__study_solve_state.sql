-- Owner: study
-- Purpose: 풀기 상태를 남긴다. 맞히면 solved, 틀릴 때마다 wrong_count를 올린다(ADR-009).
-- Tables: study_questions(solved, wrong_count 추가)
-- Compatibility: 기존 문제는 안 푼 상태(false, 0)로 시작한다.
-- Rollback: 두 열을 지운다.
-- Verification: 빈 DB에 V0000~V0005를 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

ALTER TABLE public.study_questions
    ADD COLUMN solved boolean DEFAULT false NOT NULL,
    ADD COLUMN wrong_count integer DEFAULT 0 NOT NULL;
