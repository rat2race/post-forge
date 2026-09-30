-- 운영 DB 정리 — 마이그레이션(V0000~V0004)이 만들지 않은 public 객체를 찾고, 검토 후 지운다.
-- 예전 ddl-auto=create 시절 Hibernate는 자기가 아는 엔티티 테이블만 지우고 다시 만들었으므로
-- 그 전 엔티티 세트의 테이블·시퀀스·타입이 남아 있다. 앱은 남는 객체를 검사하지 않아 동작에는 영향이 없다.
--
-- 기본은 조회만 한다. -v apply=1 을 주면 아래 DROP 문을 한 트랜잭션으로 실행한다.
-- 예상 테이블이 예상 밖 테이블을 FK 로 참조하면 실행 전에 중단한다.
--
-- 사용법 (백업 먼저):
--   docker exec postforge-db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > postforge-$(date +%F).dump
--   docker exec -i postforge-db sh -c 'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < scripts/prune-unexpected-tables.sql
--   docker exec -i postforge-db sh -c 'exec psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v apply=1' < scripts/prune-unexpected-tables.sql
--
-- 새 마이그레이션이 테이블을 추가하면 아래 expected 목록도 갱신한다.
\set ON_ERROR_STOP on
\set QUIET on

CREATE TEMP TABLE expected (name text PRIMARY KEY);
INSERT INTO expected VALUES
    ('flyway_schema_history'), ('accounts'), ('account_roles'), ('posts'), ('post_tags'),
    ('comments'), ('post_like'), ('comment_like'), ('post_file'), ('post_reference_links'),
    ('tracked_keywords'), ('vector_store'), ('news_publish_jobs');

CREATE TEMP TABLE todo (ord int, stmt text);

-- 뷰 (마이그레이션은 뷰를 만들지 않는다)
INSERT INTO todo
SELECT 1, format('DROP VIEW public.%I CASCADE;', viewname)
FROM pg_views WHERE schemaname = 'public';

-- 테이블
INSERT INTO todo
SELECT 2, format('DROP TABLE public.%I CASCADE;', tablename)
FROM pg_tables
WHERE schemaname = 'public' AND tablename NOT IN (SELECT name FROM expected);

-- 테이블에 귀속되지 않은 시퀀스 (귀속된 것은 테이블과 함께 지워진다)
INSERT INTO todo
SELECT 3, format('DROP SEQUENCE public.%I;', s.relname)
FROM pg_class s
JOIN pg_namespace n ON n.oid = s.relnamespace
WHERE s.relkind = 'S' AND n.nspname = 'public'
  AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = s.oid AND d.deptype IN ('a', 'i'));

-- 사용자 타입 (enum·domain·독립 composite). 확장 소유와 예상 테이블이 쓰는 타입은 제외
INSERT INTO todo
SELECT 4, format('DROP TYPE public.%I CASCADE;', t.typname)
FROM pg_type t
JOIN pg_namespace n ON n.oid = t.typnamespace
WHERE n.nspname = 'public'
  AND (t.typtype IN ('e', 'd')
       OR (t.typtype = 'c' AND EXISTS (SELECT 1 FROM pg_class c WHERE c.oid = t.typrelid AND c.relkind = 'c')))
  AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = t.oid AND d.deptype = 'e')
  AND NOT EXISTS (SELECT 1 FROM pg_attribute a
                  JOIN pg_class c ON c.oid = a.attrelid
                  JOIN expected e ON e.name = c.relname
                  WHERE a.atttypid = t.oid AND NOT a.attisdropped);

CREATE TEMP TABLE danger AS
SELECT con.conname, src.relname AS from_table, dst.relname AS to_table
FROM pg_constraint con
JOIN pg_class src ON src.oid = con.conrelid
JOIN pg_class dst ON dst.oid = con.confrelid
JOIN pg_namespace n ON n.oid = src.relnamespace
WHERE con.contype = 'f' AND n.nspname = 'public'
  AND src.relname IN (SELECT name FROM expected)
  AND dst.relname NOT IN (SELECT name FROM expected);

\echo '== 지울 대상 (apply=1 일 때 이 순서로 실행)'
SELECT stmt FROM todo ORDER BY ord, stmt;

\echo '== 위험: 예상 테이블이 예상 밖 테이블을 참조하는 FK — 비어 있어야 한다. 있으면 그 컬럼·FK 를 먼저 정리한다'
SELECT * FROM danger ORDER BY 1;

\if :{?apply}
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM danger) THEN
        RAISE EXCEPTION '예상 테이블이 예상 밖 테이블을 참조한다. 위 FK 를 먼저 정리한 뒤 다시 실행한다';
    END IF;
END $$;
BEGIN;
SELECT stmt FROM todo ORDER BY ord, stmt \gexec
COMMIT;
\echo '== 완료. 남은 public 테이블'
SELECT string_agg(tablename, ' ' ORDER BY tablename) FROM pg_tables WHERE schemaname = 'public';
\endif
