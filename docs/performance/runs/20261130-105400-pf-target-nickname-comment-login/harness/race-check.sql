SELECT 'changed_accounts', count(*) FROM accounts WHERE id BETWEEN 1001 AND 2000 AND nickname = 'r' || id || 'n';
SELECT 'posts', count(*), count(*) FILTER (WHERE p.nickname <> a.nickname), count(*) FILTER (WHERE p.nickname = a.username)
FROM posts p JOIN accounts a ON a.id = p.account_id WHERE a.id BETWEEN 1001 AND 2000;
SELECT 'comments', count(*), count(*) FILTER (WHERE c.nickname <> a.nickname), count(*) FILTER (WHERE c.nickname = a.username)
FROM comments c JOIN accounts a ON a.id = c.account_id WHERE a.id BETWEEN 1001 AND 2000;
SELECT 'accounts_with_stale', count(DISTINCT s.account_id) FROM (
  SELECT p.account_id FROM posts p JOIN accounts a ON a.id = p.account_id WHERE a.id BETWEEN 1001 AND 2000 AND p.nickname <> a.nickname
  UNION ALL
  SELECT c.account_id FROM comments c JOIN accounts a ON a.id = c.account_id WHERE a.id BETWEEN 1001 AND 2000 AND c.nickname <> a.nickname
) s;
