-- Local/load-test DB only. Apply all Flyway migrations first, and stop the app.
-- psql -X -v ON_ERROR_STOP=1 -v rows=1000000 -f scripts/bulk-seed.sql
-- Each of 8 entities + 2 collection tables receives :rows rows.
-- vector_store receives :vector_rows rows (defaults to :rows; 0 skips vectors).
-- Append-only; one transaction. A rerun adds a new dataset, not an upsert.
\set ON_ERROR_STOP on
\timing on
\if :{?rows}
\else
  \set rows 1000000
\endif
\if :{?vector_rows}
\else
  \set vector_rows :rows
\endif

BEGIN;
SET LOCAL TIME ZONE 'Asia/Seoul';
SET LOCAL lock_timeout = '5s';
SET LOCAL search_path = public, pg_temp;
CREATE TEMP TABLE seed_options ON COMMIT DROP AS
SELECT :'rows'::integer AS rows, :'vector_rows'::integer AS vector_rows,
       replace(uuid_generate_v4()::text, '-', '') AS run;
DO $$
BEGIN
  IF EXISTS (SELECT FROM seed_options WHERE rows < 1 OR vector_rows < 0 OR vector_rows > rows) THEN
    RAISE EXCEPTION 'Require rows >= 1 and 0 <= vector_rows <= rows';
  END IF;
END $$;

-- Serialize inserts against other writers and repair sequences after explicit-ID demo seeds.
LOCK TABLE accounts, account_roles, posts, post_tags, comments, post_like,
    comment_like, post_file, post_reference_links, tracked_keywords, vector_store
    IN SHARE ROW EXCLUSIVE MODE;
DO $$
DECLARE t text; seq text; max_id bigint; last_id bigint;
BEGIN
  FOREACH t IN ARRAY ARRAY['accounts','posts','comments','post_like','comment_like',
                           'post_file','post_reference_links','tracked_keywords'] LOOP
    seq := pg_get_serial_sequence(t, 'id');
    EXECUTE format('SELECT coalesce(max(id), 1) FROM %I', t) INTO max_id;
    EXECUTE format('SELECT last_value FROM %s', seq) INTO last_id;
    PERFORM setval(seq, greatest(max_id, last_id), true);
  END LOOP;
END $$;

-- One bounded-size mapping per row; all data generation stays inside PostgreSQL.
CREATE TEMP TABLE seed_ids ON COMMIT DROP AS
SELECT n, nextval(pg_get_serial_sequence('accounts', 'id')) AS account_id,
       nextval(pg_get_serial_sequence('posts', 'id')) AS post_id,
       nextval(pg_get_serial_sequence('comments', 'id')) AS comment_id,
       nextval(pg_get_serial_sequence('tracked_keywords', 'id')) AS keyword_id,
       'seed_' || o.run || '_' || n AS label,
       localtimestamp - random() * interval '365 days' - interval '1 day' AS created_at,
       (ARRAY['GENERAL','DIGITAL','APPLIANCE','LIVING','HEALTH','BEAUTY','SPORTS'])
           [1 + floor(random() * 7)::integer] AS board_category
FROM seed_options o CROSS JOIN LATERAL generate_series(1, o.rows) AS n;
ALTER TABLE seed_ids ADD PRIMARY KEY (n);
ANALYZE seed_ids;

\echo 'Seeding accounts and roles'
INSERT INTO accounts (id, created_at, updated_at, version, provider, status, nickname, username, email, password)
SELECT account_id, created_at, created_at, 0, 'LOCAL', 'ACTIVE', label, label,
       label || '@example.invalid', NULL
FROM seed_ids;
INSERT INTO account_roles (account_id, role)
SELECT account_id, 'USER' FROM seed_ids;

\echo 'Seeding posts and tags'
INSERT INTO posts (id, account_id, created_at, modified_at, created_by, modified_by,
                   nickname, title, content, summary, category, board_category, publish_origin, views, like_count)
SELECT post_id, account_id, created_at, created_at, label, label, label,
       (ARRAY['새 제품 출시 소식 ', '오늘의 뉴스 요약 ', '사용 후기 및 질문 '])[1 + n % 3] || n,
       repeat('대량 조회 테스트용 합성 게시글입니다. ' || md5(label) || E'\n', 3 + n % 20),
       '테스트 요약 ' || n,
       (ARRAY['PRODUCT_LAUNCH_NEWS','DAILY_DIGEST','GENERAL'])[1 + n % 3],
       board_category, 'USER', floor(random() * 100000)::bigint, 1
FROM seed_ids;
INSERT INTO post_tags (post_id, tag)
SELECT post_id, '테스트태그-' || n % 100 FROM seed_ids;

\echo 'Seeding comments (root/reply pairs on the same post)'
INSERT INTO comments (id, post_id, parent_id, account_id, created_at, modified_at,
                      created_by, modified_by, nickname, content, like_count)
SELECT s.comment_id, root.post_id,
       CASE WHEN s.n % 2 = 0 THEN root.comment_id END,
       s.account_id, root.created_at + (3 - s.n % 2) * interval '1 hour',
       root.created_at + interval '4 hours', s.label, s.label, s.label,
       '테스트 댓글 ' || s.n || ' ' || md5(s.label), 1
FROM seed_ids s JOIN seed_ids root ON root.n = s.n - CASE WHEN s.n % 2 = 0 THEN 1 ELSE 0 END;

\echo 'Seeding likes'
INSERT INTO post_like (post_id, account_id, created_at, modified_at, created_by, modified_by)
SELECT post_id, account_id, created_at + interval '5 hours', created_at + interval '5 hours', label, label
FROM seed_ids;
INSERT INTO comment_like (comment_id, account_id, created_at, modified_at, created_by, modified_by)
SELECT s.comment_id, s.account_id, c.modified_at + interval '1 hour', c.modified_at + interval '1 hour', s.label, s.label
FROM seed_ids s JOIN comments c ON c.id = s.comment_id;

\echo 'Seeding file metadata, keywords, and reference links'
-- Metadata only: these objects do not exist in S3.
INSERT INTO post_file (post_id, created_at, file_size, file_type, file_path, original_file_name, saved_file_name)
SELECT post_id, created_at, (1024 + floor(random() * 1048576))::bigint, 'image/png',
       'synthetic/' || label || '.png', 'test-' || n || '.png', label || '.png'
FROM seed_ids;
-- Disabled so starting the scheduler does not trigger a million external searches.
INSERT INTO tracked_keywords (id, keyword, display_count, enabled, category, created_at, updated_at)
SELECT keyword_id, label, 1 + n % 100, false, board_category, created_at, created_at FROM seed_ids;
INSERT INTO post_reference_links (post_id, provider, publish_origin, keyword, source_name,
                                  title_snapshot, canonical_url, original_url, published_at)
SELECT s.post_id, 'NAVER_NEWS', 'USER', s.label, 'example.invalid', p.title,
       'https://example.invalid/news/' || s.label, 'https://example.invalid/news/' || s.label,
       s.created_at - interval '1 hour'
FROM seed_ids s JOIN posts p ON p.id = s.post_id;

\echo 'Seeding synthetic 1024-dimensional vectors (HNSW indexing can be slow)'
-- ponytail: random embeddings test storage/search load only; use real embeddings for relevance evaluation.
INSERT INTO vector_store (content, metadata, embedding)
SELECT p.content,
       json_build_object('source', 'bulk-seed', 'type', 'PRODUCT_NEWS', 'keyword', s.label,
                         'title', p.title, 'newsUrl', 'https://example.invalid/news/' || s.label,
                         'postId', s.post_id),
       ARRAY(SELECT (random() * 2 - 1 + s.n * 0)::real FROM generate_series(1, 1024))::vector(1024)
FROM seed_ids s JOIN posts p ON p.id = s.post_id
WHERE s.n <= (SELECT vector_rows FROM seed_options);

SELECT run AS dataset, rows AS rows_per_entity, vector_rows,
       rows::bigint * 10 + vector_rows AS total_inserted_rows FROM seed_options;
COMMIT;

ANALYZE accounts;
ANALYZE account_roles;
ANALYZE posts;
ANALYZE post_tags;
ANALYZE comments;
ANALYZE post_like;
ANALYZE comment_like;
ANALYZE post_file;
ANALYZE post_reference_links;
ANALYZE tracked_keywords;
ANALYZE vector_store;
