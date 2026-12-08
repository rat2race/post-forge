#!/bin/bash
# 사용: run.sh <라벨> <시나리오...>   (DRY=1 이면 작은 양으로 스크립트만 검증)
# 시나리오마다: 데이터 준비 → prep(토큰 10,000개) → 워밍업 → pgss reset → 측정 → pgss 덤프 → 사후 점검·기록
SRC=$(cd "$(dirname "$0")" && pwd); LABEL=$1; shift; SCNS="$*"
H=~/runs/$(date +%Y%m%d-%H%M)-view-$LABEL; mkdir -p $H
cp $SRC/{run.sh,bench.js,prep.js,seed-view.sql,analyze.py,PLAN.md} $H/
(cd $H && sha256sum run.sh bench.js prep.js seed-view.sql analyze.py PLAN.md > sha256.txt)
RUN=$(basename $H); B=http://lima-pf-target.internal:18080; L=$H/progress.log; P=$H/problems.log; REVIVED=$H/.revived
CT="postforge-bench-app-1 postforge-bench-postgres-1 postforge-bench-redis-1"
DRY=${DRY:-0}; touch $P
echo "label=$LABEL scenarios=$SCNS dry=$DRY" > $H/meta.txt

log() { echo "$(date '+%F %T') $*" | tee -a $L; }
prob() { echo "$(date '+%F %T') | 반복 $LABEL | $*" >> $P; }
psq() { ssh pf-target "cd ~/postforge && docker compose exec -T postgres sh -c 'psql -X -q -A -t -v ON_ERROR_STOP=1 -U \$POSTGRES_USER -d \$POSTGRES_DB'"; }
rcli() { ssh -n pf-target "cd ~/postforge && docker compose exec -T redis redis-cli $* </dev/null"; }
dstats() { ssh -n pf-target 'date "+%F %T"; docker stats --no-stream'; }
cstate() { ssh -n pf-target "docker inspect -f '{{.Name}} image={{.Image}} restarts={{.RestartCount}} oom={{.State.OOMKilled}} started={{.State.StartedAt}} status={{.State.Status}}' $CT"; }
alive() { [ "$(curl -s -m 5 -o /dev/null -w '%{http_code}' $B/actuator/health)" = 200 ]; }
ensure_app() {
  alive && return 0
  sleep 5; alive && return 0
  if [ -e $REVIVED ]; then prob "$1 | 앱 무응답($2). 이미 한 번 되살렸으므로 남은 시나리오 중단 | curl /actuator/health 실패"; return 1; fi
  touch $REVIVED; prob "$1 | 앱 무응답($2). docker compose up -d app 으로 한 번 되살림 | curl /actuator/health 실패"
  ssh -n pf-target 'cd ~/postforge && docker compose up -d app' >> $L 2>&1
  for i in $(seq 1 24); do sleep 5; alive && { prob "$1 | 앱 되살아남 | health 200"; return 0; }; done
  prob "$1 | 앱이 되살아나지 않음. 남은 시나리오 중단 | 120초 동안 health 실패"; return 1
}
k6r() { timeout -k 5 "$@"; }

cstate > $H/containers-start.txt 2>&1
for S in $SCNS; do
  D=$H/$S; mkdir -p $D
  log "===== $S"
  ensure_app $S "준비 전" || { log "STOP: app dead"; break; }

  psq < $H/seed-view.sql > $D/prepare.log 2>&1 || prob "$S | seed-view.sql 실패 | $S/prepare.log"
  rcli flushall >> $D/prepare.log 2>&1 || prob "$S | redis flushall 실패 | $S/prepare.log"
  printf 'VACUUM ANALYZE posts;\nVACUUM ANALYZE accounts;\nCHECKPOINT;\n' | psq >> $D/prepare.log 2>&1 || prob "$S | VACUUM/CHECKPOINT 실패 | $S/prepare.log"
  CNT=$(echo "select (select count(*) from accounts)||','||(select count(*) from posts)||','||(select coalesce(sum(views),0) from posts)" | psq 2>>$D/prepare.log)
  echo "accounts,posts,views_sum=$CNT" >> $D/prepare.log; log "$S data=$CNT"
  [ "$CNT" = "10000,1000,0" ] || { prob "$S | 준비 후 건수 '$CNT' 이 기대값 '10000,1000,0' 과 다름. 이 시나리오는 측정하지 않음 | $S/prepare.log"; continue; }
  sleep $([ "$DRY" = 1 ] && echo 3 || echo 30)

  ensure_app $S "측정 전" || { log "STOP: app dead"; break; }
  SINCE=$(date -u +%FT%TZ)
  cstate > $D/containers-before.txt 2>&1
  dstats > $D/docker-stats-before.txt 2>&1

  PREP_AT=$(date +%s)
  k6r 700 k6 run --no-color -e COUNT=$([ "$DRY" = 1 ] && echo 400 || echo 10000) -e OUT=$D/tokens.json $H/prep.js > $D/prep.txt 2>&1; EX=$?
  [ $EX = 0 ] || prob "$S | prep.js k6 종료 코드 $EX | $S/prep.txt"
  grep -q SETUP_LOGIN_FAIL $D/prep.txt && prob "$S | prep 로그인 실패: $(grep -o 'SETUP_LOGIN_FAIL [0-9]*' $D/prep.txt | head -1) | $S/prep.txt"
  [ -s $D/tokens.json ] || { prob "$S | tokens.json 없음. 이 시나리오는 측정하지 않음 | $S/prep.txt"; continue; }
  log "$S prep done in $(( $(date +%s) - PREP_AT ))s"

  k6r 200 k6 run --no-color -e SCN=$S -e WARM=1 -e DRY=$DRY -e TOKENS=$D/tokens.json $H/bench.js > $D/warmup.txt 2>&1; EX=$?
  [ $EX = 0 ] || prob "$S | 워밍업 k6 종료 코드 $EX | $S/warmup.txt"

  echo "select 'reset_at', now(), pg_stat_statements_reset()" | psq > $D/pgss-reset.txt 2>&1 || prob "$S | pg_stat_statements_reset 실패 | $S/pgss-reset.txt"
  ST=$(date +%s); log "$S measure start"
  ( . ~/k6/prom.env; k6r 300 k6 run --no-color -o experimental-prometheus-rw -o json=$D/points.json.gz \
      --tag testid=$RUN-$S -e SCN=$S -e DRY=$DRY -e TOKENS=$D/tokens.json \
      --summary-export=$D/summary.json $H/bench.js > $D/screen.txt 2>&1 ); EX=$?
  EN=$(date +%s)
  echo "COPY (select query, calls, rows, total_exec_time, mean_exec_time, shared_blks_hit, shared_blks_read, temp_blks_read, temp_blks_written, wal_records, wal_bytes from pg_stat_statements order by calls desc, total_exec_time desc) TO STDOUT WITH (FORMAT csv, HEADER)" | psq > $D/pgss.csv 2> $D/pgss.err || prob "$S | pgss csv 덤프 실패 | $S/pgss.err"
  log "$S measure end exit=$EX token_age=$((EN - PREP_AT))s"
  [ $EX = 0 ] || prob "$S | 측정 k6 종료 코드 $EX | $S/screen.txt"
  [ $((EN - PREP_AT)) -lt 900 ] || prob "$S | prep~측정 끝이 $((EN - PREP_AT))초로 접근 토큰 수명(900초)을 넘음 | progress.log"
  { echo "after_measure $(date '+%F %T')"
    echo "select 'db_views_post1', views from posts where id=1; select 'db_views_2_900', coalesce(sum(views),0) from posts where id between 2 and 900; select 'db_views_901_1000', coalesce(sum(views),0) from posts where id > 900;" | psq
    echo "redis_dbsize $(rcli dbsize)"; } > $D/after-counts.txt 2>&1

  dstats > $D/docker-stats-after.txt 2>&1
  cstate > $D/containers-after.txt 2>&1
  ssh -n pf-target "cd ~/postforge && docker compose logs --no-color --no-log-prefix --since $SINCE app" > $D/app.log 2>&1
  ssh -n pf-target "cd ~/postforge && docker compose logs --no-color --no-log-prefix --since $SINCE postgres" > $D/postgres.log 2>&1
  cmp -s <(sed 's/ status=.*//' $D/containers-before.txt) <(sed 's/ status=.*//' $D/containers-after.txt) || prob "$S | 컨테이너 재시작·OOM 상태 변화 | $S/containers-before.txt, containers-after.txt"
  echo "$S,$ST,$EN,$EX" >> $H/runs.csv
  ensure_app $S "측정 후" || { log "STOP: app dead"; break; }
done
python3 $H/analyze.py $H >> $L 2>&1 || prob "analyze | analyze.py 실패 | progress.log"
log "ALL DONE $H"
