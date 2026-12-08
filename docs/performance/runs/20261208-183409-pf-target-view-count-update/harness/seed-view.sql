-- 조회수 측정용 데이터. 계정 bench0001~bench10000(비밀번호 bench-pass), 글 1000건.
-- 글은 pf-target의 seed.sql과 같고 계정만 10,000개로 늘렸다. 계정마다 첫 조회를 한 번씩 만들기 위해서다.
TRUNCATE accounts, account_roles, posts, post_tags, post_like, comments, comment_like RESTART IDENTITY CASCADE;

INSERT INTO accounts (created_at, updated_at, version, provider, status, nickname, username, email, password)
SELECT now(), now(), 0, 'LOCAL', 'ACTIVE', u, u, u || '@example.invalid',
       '{bcrypt}$2a$10$SDrs51FkqMNCqOUmm7/AfeBuz35eOXuh.18T3GKVEqyvXwbUKdZ32'
FROM (SELECT 'bench' || CASE WHEN i < 10000 THEN lpad(i::text, 4, '0') ELSE i::text END AS u
      FROM generate_series(1, 10000) i) s;

INSERT INTO account_roles (account_id, role)
SELECT id, 'USER' FROM accounts;

INSERT INTO posts (account_id, created_at, modified_at, like_count, views, nickname, created_by, modified_by, title, content)
SELECT a.id, now() - make_interval(mins => p.i), now() - make_interval(mins => p.i), 0, 0,
       a.nickname, a.username, a.username, '측정용 글 ' || p.i, repeat('본문 ', 200)
FROM generate_series(1, 1000) p(i)
JOIN accounts a ON a.id = (p.i - 1) % 2000 + 1;

ANALYZE;
