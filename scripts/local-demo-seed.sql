-- 로컬 데모 시드 — 학습 화면(/)에 로그인해 보기 위한 계정.
-- 사용법:  docker exec -i postforge-db sh -c 'psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < scripts/local-demo-seed.sql
-- 계정:    demouser / Demo1234  (USER + ADMIN — 관리자 API까지 확인 가능)
-- 재실행 안전: ON CONFLICT DO NOTHING. prod에는 절대 넣지 말 것.

INSERT INTO accounts (id, created_at, version, provider, status, nickname, username, email, password)
VALUES (100, now(), 0, 'LOCAL', 'ACTIVE', '데모유저', 'demouser', 'demo@test.local',
        '{bcrypt}$2a$10$s0jfEF7P0Uuhxa.B0JjyvuohsfZ5GdXWqbjcTDeZ5lkppwYAQ3qve')
ON CONFLICT (id) DO NOTHING;
INSERT INTO account_roles (account_id, role) VALUES (100,'USER'), (100,'ADMIN')
ON CONFLICT DO NOTHING;

-- 시퀀스를 시드 id 위로 올려 신규 가입과 충돌 방지
SELECT setval('accounts_id_seq', GREATEST((SELECT COALESCE(MAX(id),1) FROM accounts), 200));
