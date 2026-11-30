import gzip, json, sys, statistics
from datetime import datetime
f, api = sys.argv[1], sys.argv[2]
pts = []
for l in gzip.open(f, 'rt'):
    d = json.loads(l)
    if d.get('type') == 'Point' and d['metric'] == 'http_req_duration' and d['data']['tags'].get('api') == api:
        t = datetime.fromisoformat(d['data']['time']).timestamp()
        pts.append((t, d['data']['value']))
pts.sort(); t0 = pts[0][0]
B = {}
for t, v in pts: B.setdefault(int((t - t0) // 30), []).append(v)
print(api, ' '.join(f"{k*30}s:{statistics.median(v):.1f}(n={len(v)})" for k, v in sorted(B.items())))
