import gzip, json, sys
from datetime import datetime
ts = {'attack': [], 'victim': []}
for l in gzip.open(sys.argv[1], 'rt'):
    d = json.loads(l)
    if d.get('type') == 'Point' and d['metric'] == 'http_req_duration':
        a = d['data']['tags'].get('api')
        if a in ts:
            end = datetime.fromisoformat(d['data']['time']).timestamp()
            ts[a].append((end - d['data']['value'] / 1000, end))
t0 = min(s for s, _ in ts['attack'])
print('attack first start +0.0s, last end +%.1fs; victim first start +%.1fs' % (max(e for _, e in ts['attack']) - t0, min(s for s, _ in ts['victim']) - t0))
