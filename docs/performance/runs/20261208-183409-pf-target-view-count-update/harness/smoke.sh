#!/bin/bash
# Mac에서 배포 직후 실행: 데이터를 넣고 999번 글을 로그인 조회한 뒤 DB views를 출력한다. A=1, B=0 기대.
H=$(cd "$(dirname "$0")" && pwd)
psq() { limactl shell --workdir / pf-target -- bash -lc "cd ~/postforge && docker compose exec -T postgres sh -c 'psql -X -q -A -t -v ON_ERROR_STOP=1 -U \$POSTGRES_USER -d \$POSTGRES_DB'"; }
psq < $H/seed-view.sql > /dev/null || exit 1
limactl shell --workdir / pf-target -- bash -lc 'cd ~/postforge && docker compose exec -T redis redis-cli flushall' > /dev/null
TOK=$(curl -s -H 'Content-Type: application/json' -H 'X-Forwarded-For: 10.99.0.1' -d '{"username":"bench0001","password":"bench-pass"}' localhost:18080/api/auth/login | python3 -c 'import json,sys; d=json.load(sys.stdin); print(d.get("accessToken") or d["data"]["accessToken"])')
echo "GET 999: $(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $TOK" -H 'X-Forwarded-For: 10.99.0.1' localhost:18080/api/posts/999)"
echo "select 'views_999', views from posts where id=999" | psq
