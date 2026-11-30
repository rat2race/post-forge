INSERT INTO comments (account_id, created_at, modified_at, like_count, parent_id, post_id, nickname, created_by, modified_by, content)
SELECT a.id, now() - make_interval(secs => c.i), now() - make_interval(secs => c.i), 0, NULL, p.id,
       a.nickname, a.username, a.username, '측정용 댓글 ' || c.i
FROM posts p
CROSS JOIN LATERAL generate_series(1, CASE WHEN p.id <= 200 THEN 10000 ELSE 1000 END) c(i)
JOIN accounts a ON a.id = (p.id + c.i) % 2000 + 1
WHERE p.id <= 400;
