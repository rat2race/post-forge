#!/usr/bin/env bash
# Runs only in a disposable PostgreSQL container; never touches the application DB.
set -euo pipefail
cd "$(dirname "$0")/.."
container="postforge-seed-test-$$"
trap 'docker rm -f "$container" >/dev/null 2>&1 || true' EXIT
docker run -d --name "$container" -e POSTGRES_HOST_AUTH_METHOD=trust pgvector/pgvector:0.8.2-pg18-trixie >/dev/null
for ((i=0; i<60; i++)); do
  if docker exec "$container" pg_isready -U postgres >/dev/null 2>&1; then break; fi
  sleep 1
done
psql_test() { docker exec -i "$container" psql -X -v ON_ERROR_STOP=1 -U postgres "$@"; }
for migration in app/src/main/resources/db/migration/*.sql; do
  psql_test < "$migration" >/dev/null
done
psql_test <<'SQL'
INSERT INTO accounts (id, created_at, version, provider, status, nickname, username, email)
VALUES (1000, now(), 0, 'LOCAL', 'ACTIVE', 'existing', 'existing', 'existing@example.invalid');
SELECT setval('posts_id_seq', 1000);
SQL
# Missing inserts, lost relationships, duplicate reruns, or stale counters must fail.
for pass in 1 2; do
  psql_test -v rows=17 -v vector_rows=3 < scripts/bulk-seed.sql >/dev/null
done
psql_test <<'SQL'
DO $$
DECLARE t text; actual bigint;
BEGIN
  FOREACH t IN ARRAY ARRAY['accounts','account_roles','posts','post_tags','comments',
      'post_like','comment_like','post_file','post_reference_links','tracked_keywords'] LOOP
    EXECUTE format('SELECT count(*) FROM %I', t) INTO actual;
    IF actual <> 34 + (CASE WHEN t = 'accounts' THEN 2 ELSE 0 END) THEN
      RAISE EXCEPTION 'Unexpected row count for %: %', t, actual;
    END IF;
  END LOOP;
  ASSERT (SELECT nickname = 'existing' FROM accounts WHERE id = 1000);
  ASSERT (SELECT min(id) > 1000 FROM accounts WHERE username LIKE 'seed_%');
  ASSERT (SELECT min(id) > 1000 FROM posts);
  ASSERT nextval('accounts_id_seq') > (SELECT max(id) FROM accounts);
  ASSERT nextval('posts_id_seq') > (SELECT max(id) FROM posts);
  ASSERT (SELECT count(*) = 6 FROM vector_store);
  ASSERT (SELECT count(DISTINCT embedding::text) = 6 FROM vector_store);
  ASSERT NOT EXISTS (SELECT FROM vector_store WHERE vector_dims(embedding) <> 1024 OR vector_norm(embedding) = 0);
  ASSERT NOT EXISTS (SELECT FROM comments c JOIN comments p ON p.id = c.parent_id
                     WHERE c.post_id <> p.post_id OR p.parent_id IS NOT NULL OR c.created_at < p.created_at);
  ASSERT EXISTS (SELECT FROM comments WHERE parent_id IS NOT NULL);
  ASSERT NOT EXISTS (SELECT FROM posts p WHERE like_count <> (SELECT count(*) FROM post_like l WHERE l.post_id = p.id));
  ASSERT NOT EXISTS (SELECT FROM comments c WHERE like_count <> (SELECT count(*) FROM comment_like l WHERE l.comment_id = c.id));
  ASSERT NOT EXISTS (SELECT FROM tracked_keywords WHERE enabled);
  ASSERT NOT EXISTS (SELECT FROM posts p JOIN accounts a ON a.id = p.account_id WHERE p.nickname <> a.nickname);
END $$;
SQL
if psql_test -v rows=0 < scripts/bulk-seed.sql >/dev/null 2>&1; then
  echo 'FAIL: rows=0 accepted' >&2; exit 1
fi
if psql_test -v rows="1; SELECT 1" < scripts/bulk-seed.sql >/dev/null 2>&1; then
  echo 'FAIL: invalid rows accepted' >&2; exit 1
fi
for vector_rows in -1 2; do
  if psql_test -v rows=1 -v vector_rows="$vector_rows" < scripts/bulk-seed.sql >/dev/null 2>&1; then
    echo 'FAIL: invalid vector_rows accepted' >&2; exit 1
  fi
done
psql_test -v rows=1 -v vector_rows=0 < scripts/bulk-seed.sql >/dev/null
echo 'PASS: all tables, rerun, replies, counts, vectors, and input validation'
