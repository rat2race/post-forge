'use strict';
const token  = () => localStorage.getItem('pf.token');
const meName = () => localStorage.getItem('pf.name');
const session = () => localStorage.getItem('pf.session');

const { api, post, login, logout } = (() => {
  const changed = () => window.dispatchEvent(new Event('pf-auth'));
  const bearer = t => t ? { Authorization: 'Bearer ' + t } : {};
  async function failure(res){
    let msg = res.status + ' 오류';
    try { msg = (await res.json()).message || msg; } catch(e){}
    return new Error(msg);
  }

  let queue = Promise.resolve();
  function withAuthLock(fn){
    if (navigator.locks) return navigator.locks.request('pf-auth', fn);
    const run = queue.then(fn, fn);
    queue = run.catch(() => {});
    return run;
  }

  let reissuing = null;
  function reissue(sess, sent){
    if (reissuing?.sess !== sess) {
      const p = withAuthLock(async () => {
        if (session() !== sess || token() !== sent) return;
        const res = await fetch('/api/auth/token/reissue', { method: 'POST' });
        const b = res.ok ? await res.json() : null;
        if (b?.accessToken && session() === sess) localStorage.setItem('pf.token', b.accessToken);
      }).catch(() => {})
        .finally(() => { if (reissuing?.p === p) reissuing = null; });
      reissuing = { sess, p };
    }
    return reissuing.p;
  }

  async function api(path, opt={}, retried=false){
    const headers = { ...(opt.headers||{}) };
    const sent = token(), sess = session();
    if (opt.body) headers['Content-Type'] = 'application/json';
    Object.assign(headers, bearer(sent));
    const res = await fetch(path, { ...opt, headers });
    if (res.status === 401 && sent) {
      if (session() !== sess) throw new Error('로그인이 바뀌어 이전 요청을 보내지 않았어요');
      if (!retried) {
        if (token() === sent) await reissue(sess, sent);
        if (session() === sess && token() !== sent) return api(path, opt, true);
      }
      if (session() === sess && token() === sent) { localStorage.removeItem('pf.token'); changed(); }
    }
    if (!res.ok) throw await failure(res);
    return res.status === 204 ? null : res.json();
  }

  async function login(username, password){
    await withAuthLock(async () => {
      const res = await fetch('/api/auth/login', { method:'POST', headers:{ 'Content-Type':'application/json' }, body: JSON.stringify({ username, password }) });
      if (!res.ok) throw await failure(res);
      const r = await res.json();
      localStorage.setItem('pf.token', r.accessToken);
      localStorage.setItem('pf.name', username);
      localStorage.setItem('pf.session', Date.now().toString(36) + Math.random().toString(36).slice(2));
    });
    changed();
  }

  async function logout(){
    await withAuthLock(async () => {
      const res = await fetch('/api/auth/logout', { method:'POST', headers: bearer(token()) }).catch(() => null);
      if (res?.status === 401) {
        const r = await fetch('/api/auth/token/reissue', { method:'POST' }).catch(() => null);
        const b = r?.ok ? await r.json() : null;
        if (b?.accessToken) await fetch('/api/auth/logout', { method:'POST', headers: bearer(b.accessToken) }).catch(() => {});
      }
      ['pf.token', 'pf.name', 'pf.session'].forEach(k => localStorage.removeItem(k));
    }).catch(() => {});
    changed();
  }

  window.addEventListener('storage', e => {
    if (e.key === 'pf.session' || e.key === null) changed();
  });

  return { api, post: (path, body) => api(path, { method:'POST', body: JSON.stringify(body) }), login, logout };
})();
