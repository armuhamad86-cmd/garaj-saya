/* Garaj Saya — Google Drive sync (shared logic with android/.../sync/SyncMerge.kt).
 * Data lives in one JSON file in the user's hidden Drive app folder (appDataFolder).
 * Merge rule: per record, newest updatedAt wins (tie -> remote); a deletion tombstone removes
 * any copy not edited after it; records whose vehicle is gone are dropped. */
(function (root) {
  'use strict';
  const KINDS = ['vehicles', 'maintenance', 'fuel', 'reminders'];
  const FILE = 'garajsaya-sync.json';
  const SCOPE = 'https://www.googleapis.com/auth/drive.appdata';
  const API = 'https://www.googleapis.com';

  /* ------------------------------ Merge ------------------------------ */
  const upd = r => r.updatedAt || 0;

  function merge(L, R) {
    const del = new Map();
    for (const d of [...(L.deletions || []), ...(R.deletions || [])]) {
      const k = d.kind + ':' + d.id, e = del.get(k);
      if (!e || d.deletedAt > e.deletedAt) del.set(k, { kind: d.kind, id: d.id, deletedAt: d.deletedAt });
    }
    const out = {};
    for (const kind of KINDS) {
      const m = new Map();
      for (const r of L[kind] || []) m.set(r.id, r);
      for (const r of R[kind] || []) { const l = m.get(r.id); if (!l || upd(r) >= upd(l)) m.set(r.id, r); }
      out[kind] = [...m.values()].filter(r => { const d = del.get(kind + ':' + r.id); return !d || upd(r) > d.deletedAt; })
        .sort((a, b) => a.id - b.id);
    }
    const vids = new Set(out.vehicles.map(v => v.id));
    out.maintenance = out.maintenance.filter(r => vids.has(r.vehicleId));
    out.fuel = out.fuel.filter(r => vids.has(r.vehicleId));
    out.reminders = out.reminders.filter(r => r.vehicleId == null || vids.has(r.vehicleId));
    out.deletions = [...del.values()].sort((a, b) => a.kind < b.kind ? -1 : a.kind > b.kind ? 1 : a.id - b.id);
    return out;
  }

  /** Before the very first sync of a device: a local record whose id is already used remotely by a
   *  *different* record (e.g. both phones started counting at 1) gets a new id, so nothing is overwritten. */
  function reconcileIds(L, R, newId) {
    const norm = s => String(s || '').replace(/\s+/g, '').toUpperCase();
    const byId = k => new Map((R[k] || []).map(r => [r.id, r]));
    const rv = byId('vehicles'), rm = byId('maintenance'), rf = byId('fuel'), rr = byId('reminders');
    const vmap = new Map();
    const vehicles = (L.vehicles || []).map(v => { const r = rv.get(v.id);
      if (r && norm(r.plateNumber) !== norm(v.plateNumber)) { const n = newId(); vmap.set(v.id, n); return { ...v, id: n }; } return v; });
    const fixV = r => vmap.has(r.vehicleId) ? { ...r, vehicleId: vmap.get(r.vehicleId) } : r;
    const same = (a, b, keys) => b && keys.every(k => a[k] === b[k]);
    const rekey = (list, remote, keys) => (list || []).map(fixV).map(r => remote.has(r.id) && !same(r, remote.get(r.id), keys) ? { ...r, id: newId() } : r);
    return {
      vehicles,
      maintenance: rekey(L.maintenance, rm, ['vehicleId', 'date', 'category', 'cost']),
      fuel: rekey(L.fuel, rf, ['vehicleId', 'date', 'liters', 'cost']),
      reminders: rekey(L.reminders, rr, ['title', 'date']),
      deletions: (L.deletions || []).filter(d => !(d.kind === 'vehicles' && vmap.has(d.id))),
    };
  }

  /** Compact form used by the shared test vectors. */
  function compact(d, names) {
    const o = {};
    for (const k of KINDS) o[k] = (d[k] || []).map(r => names && k === 'vehicles' ? [r.id, upd(r), r.name] : [r.id, upd(r)]);
    o.deletions = (d.deletions || []).map(x => [x.kind, x.id, x.deletedAt]);
    return o;
  }

  const same = (a, b) => JSON.stringify(compact(a, true)) === JSON.stringify(compact(b, true)) &&
    JSON.stringify(a) === JSON.stringify(b);

  function randomId() {
    const a = new Uint32Array(2); (root.crypto || require('crypto').webcrypto).getRandomValues(a);
    const id = (a[0] & 0x1fffff) * 2 ** 32 + a[1]; // 53 bits
    return id || randomId();
  }

  /* ------------------------------ Drive REST ------------------------------ */
  class AuthError extends Error {}
  async function call(token, method, url, body, type) {
    const res = await fetch(API + url, { method, headers: { Authorization: 'Bearer ' + token, ...(type ? { 'Content-Type': type } : {}) }, body });
    if (res.status === 401 || res.status === 403) throw new AuthError('auth ' + res.status);
    if (!res.ok) throw new Error('Drive ' + res.status);
    return res;
  }
  const drive = {
    async email(token) { return (await (await call(token, 'GET', '/drive/v3/about?fields=user(emailAddress)')).json()).user.emailAddress; },
    async find(token) {
      const q = encodeURIComponent(`name='${FILE}'`);
      const j = await (await call(token, 'GET', `/drive/v3/files?spaces=appDataFolder&q=${q}&fields=files(id)&pageSize=10`)).json();
      return j.files && j.files[0] ? j.files[0].id : null;
    },
    async download(token, id) { return JSON.parse(await (await call(token, 'GET', `/drive/v3/files/${id}?alt=media`)).text()); },
    async upload(token, id, data) {
      const body = JSON.stringify(data);
      if (id) { await call(token, 'PATCH', `/upload/drive/v3/files/${id}?uploadType=media`, body, 'application/json'); return id; }
      const b = 'garajsaya' + Date.now();
      const multi = `--${b}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify({ name: FILE, parents: ['appDataFolder'] })}\r\n` +
        `--${b}\r\nContent-Type: application/json\r\n\r\n${body}\r\n--${b}--`;
      return (await (await call(token, 'POST', '/upload/drive/v3/files?uploadType=multipart&fields=id', multi, `multipart/related; boundary=${b}`)).json()).id;
    },
  };

  /* ------------------------------ Google sign-in (OAuth implicit redirect) ------------------------------ */
  function authUrl(clientId, redirectUri, state, loginHint) {
    const p = new URLSearchParams({ client_id: clientId, redirect_uri: redirectUri, response_type: 'token', scope: SCOPE,
      state, include_granted_scopes: 'true', ...(loginHint ? { login_hint: loginHint } : { prompt: 'select_account' }) });
    return 'https://accounts.google.com/o/oauth2/v2/auth?' + p;
  }
  function parseRedirect(hash) {
    const h = String(hash || '').replace(/^#/, '');
    if (!/(^|&)(access_token|error)=/.test(h)) return null;
    const p = new URLSearchParams(h);
    return { token: p.get('access_token'), expiresIn: +p.get('expires_in') || 3600, state: p.get('state'), error: p.get('error') };
  }

  const api = { KINDS, FILE, SCOPE, merge, reconcileIds, compact, same, randomId, drive, AuthError, authUrl, parseRedirect };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.GSync = api;
})(typeof self !== 'undefined' ? self : globalThis);
