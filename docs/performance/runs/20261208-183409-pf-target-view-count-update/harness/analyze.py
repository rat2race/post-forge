#!/usr/bin/env python3
import csv, json, os, re, sys, datetime, collections
H = sys.argv[1]
KST = datetime.timezone(datetime.timedelta(hours=9))
ts = lambda e: datetime.datetime.fromtimestamp(int(e), KST).strftime('%F %T')
MARK = '[사후집계]'
APIS = {}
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
        if failed: new.append(f'{S} | {a} 실패 요청 {failed}/{n} | {S}/summary.json')
        nerr = sum(1 for l in old + new if f'| {S} |' in l or l.startswith(f'{S} |'))
        p95 = f2(d.get('p(95)')) + (' (표본 부족)' if n < 2000 else ''); p99 = f2(d.get('p(99)')) + (' (표본 부족)' if n < 10000 else '')
        out.append(f"| {S} | {a} | {n} | {(failed / n * 100 if n else 0):.2f}% | {f2(d.get('avg'))} | {f2(d.get('med'))} | {f2(d.get('p(90)'))} | {p95} | {p99} | {f2(d.get('max'))} | {dropped} | {ts(st)} | {ts(en)} | {ex} | {'오류 없음' if nerr == 0 else str(nerr) + '건'} |")
    rows = []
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
    try:
        sync = [r for r in rows if 'views' in r['query'].lower() and 'update' in r['query'].lower()]
        EXTRA += [f'\n### {S} 조회수 UPDATE 쿼리 (측정 구간)\n'] + [f"- calls {int(float(r['calls']))}, rows {int(float(r['rows']))}, mean {float(r['mean_exec_time']):.3f}ms: `{re.sub(chr(92)+'s+', ' ', r['query'])[:160]}`" for r in sync] + ([] if sync else ['- 없음'])
    except Exception: pass
    try: EXTRA += [f'\n### {S} 측정 직후 DB 조회수·Redis 키 (`{S}/after-counts.txt`)\n', '```', open(os.path.join(D, 'after-counts.txt')).read().strip(), '```']
    except FileNotFoundError: pass
out += ['\n## 역할별 상태 코드 (st_<역할>_<코드> 카운터)\n', '| 시나리오 | 역할_코드 | 개수 |', '|---|---|---:|'] + [f'| {s} | {k} | {v} |' for s, k, v in ST_ROWS]
out += EXTRA
out += ['\n## 데이터 준비 건수 (accounts,posts,views 합)\n']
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
