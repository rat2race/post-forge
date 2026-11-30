#!/usr/bin/env python3
import csv, json, os, re, sys, datetime, collections
H = sys.argv[1]
KST = datetime.timezone(datetime.timedelta(hours=9))
ts = lambda e: datetime.datetime.fromtimestamp(int(e), KST).strftime('%F %T')
MARK = '[사후집계]'
APIS = {'race': ['race_post', 'race_comment', 'race_nick'], 'login_attack': ['attack', 'victim']}
P = os.path.join(H, 'problems.log')
old = [l.rstrip('\n') for l in open(P) if MARK not in l] if os.path.exists(P) else []
label = open(os.path.join(H, 'meta.txt')).read().split()[0].split('=')[1]
new, out = [], [f'# {os.path.basename(H)}\n', open(os.path.join(H, 'meta.txt')).read()]
runs = list(csv.reader(open(os.path.join(H, 'runs.csv')))) if os.path.exists(os.path.join(H, 'runs.csv')) else []
f2 = lambda x: '-' if x is None else f'{x:.2f}'
out += ['\n## 응답 시간 (ms, k6 summary-export)\n', 'n<2,000이면 p95, n<10,000이면 p99 뒤에 (표본 부족).\n',
        '| 시나리오 | api | 요청 수 | 실패율(2xx·3xx 외) | 평균 | p50 | p90 | p95 | p99 | 최대 | 보내지 못한 요청 | 시작 | 종료 | k6 exit | 오류 |',
        '|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---:|---|']
ST_ROWS, EXTRA = [], []
for S, st, en, ex in runs:
    D = os.path.join(H, S)
    try: m = json.load(open(os.path.join(D, 'summary.json')))['metrics']
    except Exception as e:
        new.append(f'{S} | summary.json 읽기 오류: {e} | {S}/summary.json'); m = {}
    dropped = int(m.get('dropped_iterations', {}).get('count', 0))
    if dropped: new.append(f'{S} | 보내지 못한 요청 {dropped} | {S}/summary.json')
    for name, v in sorted(m.items()):
        if name.startswith('st_') and v.get('count'): ST_ROWS.append((S, name[3:], int(v['count'])))
    def cnt(fn, pat):
        try: return sum(1 for l in open(os.path.join(D, fn), errors='replace') if re.search(pat, l))
        except FileNotFoundError: return 0
    ae, aw, pe = cnt('app.log', r'\bERROR\b'), cnt('app.log', r'\bWARN\b'), cnt('postgres.log', r'(ERROR|FATAL|PANIC):')
    if ae: new.append(f'{S} | 앱 ERROR 로그 {ae}줄 | {S}/app.log')
    if aw: new.append(f'{S} | 앱 WARN 로그 {aw}줄 | {S}/app.log')
    if pe: new.append(f'{S} | PostgreSQL ERROR/FATAL 로그 {pe}줄 | {S}/postgres.log')
    for a in APIS.get(S, [S]):
        d = m.get(f'http_req_duration{{api:{a}}}', {}); fl = m.get(f'http_req_failed{{api:{a}}}', {}); n = int(m.get(f'http_reqs{{api:{a}}}', {}).get('count', 0))
        failed = int(fl.get('passes', 0))
        if failed and S != 'login_attack': new.append(f'{S} | {a} 실패 요청 {failed}/{n} | {S}/summary.json')
        nerr = sum(1 for l in old + new if f'| {S} |' in l or l.startswith(f'{S} |'))
        p95 = f2(d.get('p(95)')) + (' (표본 부족)' if n < 2000 else ''); p99 = f2(d.get('p(99)')) + (' (표본 부족)' if n < 10000 else '')
        out.append(f"| {S} | {a} | {n} | {(failed / n * 100 if n else 0):.2f}% | {f2(d.get('avg'))} | {f2(d.get('med'))} | {f2(d.get('p(90)'))} | {p95} | {p99} | {f2(d.get('max'))} | {dropped} | {ts(st)} | {ts(en)} | {ex} | {'오류 없음' if nerr == 0 else str(nerr) + '건'} |")
    try:
        rows = list(csv.DictReader(open(os.path.join(D, 'pgss.csv'))))
        rows = [r for r in rows if 'pg_stat_statements' not in r['query']]
        rows.sort(key=lambda r: -float(r['calls']))
        EXTRA += [f'\n### {S} pg_stat_statements (측정 구간, 호출 수 상위 6)\n', f'전체 호출 {int(sum(float(r["calls"]) for r in rows))}회\n',
                  '| calls | mean(ms) | total(ms) | rows | 쿼리 |', '|---:|---:|---:|---:|---|']
        for r in rows[:6]:
            q = re.sub(r'\s+', ' ', r['query']).replace('|', '\\|'); q = q if len(q) <= 200 else q[:200] + ' …'
            EXTRA.append(f"| {int(float(r['calls']))} | {float(r['mean_exec_time']):.3f} | {float(r['total_exec_time']):.1f} | {int(float(r['rows']))} | `{q}` |")
    except Exception as e: new.append(f'{S} | pgss.csv 읽기 오류: {e} | {S}/pgss.csv')
    if S == 'race':
        EXTRA += ['\n### race 사후 DB 대조 (`race/race-check.txt`)\n', 'posts·comments 행: 항목|전체|현재 닉네임과 다름(stale)|옛 닉네임(=username)\n', '```', open(os.path.join(D, 'race-check.txt')).read().strip() if os.path.exists(os.path.join(D, 'race-check.txt')) else '없음', '```']
    if S == 'login_attack':
        keys = collections.Counter()
        try:
            for l in open(os.path.join(D, 'login-keys.txt')):
                k = l.split()[0] if l.strip() else ''
                keys[re.sub(r'bench\d{4}', '{u}', re.sub(r'10\.\d+\.\d+\.\d+', '{ip}', k))] += 1
        except FileNotFoundError: pass
        EXTRA += ['\n### login_attack 측정 직후 Redis 키 종류별 개수 (`login_attack/login-keys.txt`에 값·TTL 원본)\n', '| 키 모양 | 개수 |', '|---|---:|'] + [f'| `{k}` | {v} |' for k, v in sorted(keys.items())]
out += ['\n## 역할별 상태 코드 (st_<역할>_<코드> 카운터)\n', '| 시나리오 | 역할_코드 | 개수 |', '|---|---|---:|'] + [f'| {s} | {k} | {v} |' for s, k, v in ST_ROWS]
out += EXTRA
out += ['\n## 데이터 준비 건수 (accounts,posts,comments,posts_10k,posts_1k)\n']
for S, *_ in runs:
    try: out.append(f"- {S}: " + next(l.strip() for l in open(os.path.join(H, S, 'prepare.log')) if l.startswith('accounts,')))
    except Exception: out.append(f'- {S}: 읽지 못함')
now = datetime.datetime.now(KST).strftime('%F %T')
with open(P, 'w') as f:
    for l in old: f.write(l + '\n')
    for l in new: f.write(f'{now} | 반복 {label} | {l} {MARK}\n')
out += ['\n## problems.log\n', '```', '\n'.join(old + [f'{l} {MARK}' for l in new]) or '오류 없음', '```']
open(os.path.join(H, 'result.md'), 'w').write('\n'.join(out) + '\n')
print('result.md written;', len(new), 'problem lines')
