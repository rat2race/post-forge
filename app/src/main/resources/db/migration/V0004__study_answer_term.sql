-- Owner: study
-- Purpose: 문제에 정답 용어를 붙인다. 채점은 이 용어와 비교한다(ADR-009). 문서를 지우면 문제도 함께 지워지게 외래 키를 바꾼다.
-- Tables: study_questions(answer 추가, source_id 외래 키에 ON DELETE CASCADE), study_sources(옛 행 삭제)
-- Compatibility: 정답 용어가 없는 옛 문제는 채점할 수 없어 옛 자료와 함께 지운다. 운영 DB에는 학습 데이터가 없다.
-- Rollback: answer 열을 지우고 외래 키를 CASCADE 없이 다시 건다. 지운 행은 돌아오지 않는다.
-- Verification: 빈 DB에 V0000~V0004를 적용한 뒤 Hibernate ddl-auto=validate가 통과한다.

DELETE FROM public.study_questions;
DELETE FROM public.study_sources;

ALTER TABLE public.study_questions
    ADD COLUMN answer character varying(100) NOT NULL;

ALTER TABLE public.study_questions
    DROP CONSTRAINT study_questions_source_id_fkey,
    ADD CONSTRAINT study_questions_source_id_fkey
        FOREIGN KEY (source_id) REFERENCES public.study_sources(id) ON DELETE CASCADE;
