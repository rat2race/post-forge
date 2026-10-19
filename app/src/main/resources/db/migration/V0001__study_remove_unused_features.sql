-- Owner: study
-- Purpose: 단순 흐름에 없는 학습 기능(빈 페이지 정리·가르치기·꼬리질문·직접 만든 문제·기록·잔디·게이트 지표·
--          규칙 문제·간격 반복)의 표와 열을 지운다(ADR-009).
-- Tables: study_records(삭제), study_sources(recall_box·recall_due_at 삭제), study_questions(origin·box·due_at 삭제)
-- Compatibility: 지운 표와 열의 데이터는 버린다. 운영 DB에는 학습 표가 아직 없고, 로컬 학습 데이터는 버려도 된다.
-- Rollback: V0000의 정의로 표와 열을 다시 만든다. 지운 데이터는 돌아오지 않는다.
-- Verification: 빈 DB에 V0000~V0001을 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

DROP TABLE public.study_records;

DROP INDEX public.idx_study_sources_owner_recall_due;
ALTER TABLE public.study_sources
    DROP COLUMN recall_box,
    DROP COLUMN recall_due_at;

DROP INDEX public.idx_study_questions_owner_due;
ALTER TABLE public.study_questions
    DROP CONSTRAINT study_questions_origin_check,
    DROP COLUMN origin,
    DROP COLUMN box,
    DROP COLUMN due_at;
