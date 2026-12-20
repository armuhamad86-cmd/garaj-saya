/* Garaj Saya — iPhone web app (PWA). Same screens, data model and backup format as the Android app. */
{
'use strict';

/* ============================== Storage ============================== */
const KEY = 'garajsaya.data.v1', SKEY = 'garajsaya.settings.v1';
const blank = () => ({ vehicles: [], maintenance: [], fuel: [], reminders: [], deletions: [], nextId: 1 });
const KINDS = ['vehicles', 'maintenance', 'fuel', 'reminders'];
let db, settings;
try { db = JSON.parse(localStorage.getItem(KEY)) || blank(); } catch { db = blank(); }
try { settings = JSON.parse(localStorage.getItem(SKEY)) || {}; } catch { settings = {}; }
if (!db.deletions) db.deletions = [];
if (!settings.lang) settings.lang = (navigator.language || '').toLowerCase().startsWith('en') ? 'en' : 'ms';
const persist = () => { try { localStorage.setItem(KEY, JSON.stringify(db)); } catch (e) { toast(t('Gagal menyimpan data', 'Could not save data')); } };
/* Every change goes through save(): records that changed since the last save get updatedAt = now, records that
 * disappeared get a deletion tombstone. That is all the sync merge needs, wherever the change was made. */
let snap = new Map();
const sig = r => JSON.stringify({ ...r, updatedAt: 0 });
const snapshot = () => { snap = new Map(); for (const k of KINDS) for (const r of db[k]) snap.set(k + ':' + r.id, { sig: sig(r), upd: r.updatedAt || 0, kind: k, id: r.id }); };
function stamp() {
  const now = Date.now(), seen = new Set();
  for (const k of KINDS) for (const r of db[k]) {
    const key = k + ':' + r.id, old = snap.get(key); seen.add(key);
    r.updatedAt = old && old.sig === sig(r) ? (r.updatedAt || old.upd) : now;
  }
  for (const [key, o] of snap) if (!seen.has(key)) {
    db.deletions = db.deletions.filter(d => !(d.kind === o.kind && d.id === o.id));
    db.deletions.push({ kind: o.kind, id: o.id, deletedAt: now });
  }
  snapshot();
}
const save = () => { stamp(); persist(); scheduleSync(); };
const saveSettings = () => { try { localStorage.setItem(SKEY, JSON.stringify(settings)); } catch {} };
navigator.storage?.persist?.().catch(() => {});
snapshot();
const newId = () => GSync.randomId();

/* ============================== i18n ============================== */
const t = (ms, en) => settings.lang === 'en' ? en : ms;
const loc = () => settings.lang === 'en' ? 'en-GB' : 'ms-MY';

/* ============================== Formatting ============================== */
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const pad = n => String(n).padStart(2, '0');
const iso = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const today = () => iso(new Date());
const utc = s => { const [y, m, d] = s.split('-').map(Number); return Date.UTC(y, m - 1, d); };
const daysLeft = s => Math.round((utc(s) - utc(today())) / 864e5);
const addMonths = (s, n) => { const [y, m, d] = s.split('-').map(Number); const x = new Date(y, m - 1 + n, d); return iso(x); };
const addYears = (s, n) => addMonths(s, 12 * n);
const fmtDate = s => s ? new Intl.DateTimeFormat(loc(), { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' }).format(utc(s)) : '—';
const fmtMonth = (y, m) => { const s = new Intl.DateTimeFormat(loc(), { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(Date.UTC(y, m, 1)); return s[0].toUpperCase() + s.slice(1); };
const nf2 = () => new Intl.NumberFormat('ms-MY', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const rm = x => 'RM ' + nf2().format(x || 0);
const grouped = n => new Intl.NumberFormat('ms-MY').format(n);
const km = n => grouped(n) + ' km';
const f1 = x => x.toFixed(1), f2 = x => x.toFixed(2);
const plural = (n, one, many) => n === 1 ? one : many;

function relative(days) {
  if (days < 0) return t(`Tamat ${-days} hari lalu`, `Expired ${-days} ${plural(-days, 'day', 'days')} ago`);
  if (days === 0) return t('Tamat hari ini', 'Expires today');
  if (days === 1) return t('Esok', 'Tomorrow');
  if (days < 60) return t(`${days} hari lagi`, `${days} days left`);
  if (days < 365) { const m = Math.floor(days / 30); return t(`${m} bulan lagi`, `${m} ${plural(m, 'month', 'months')} left`); }
  const y = Math.floor(days / 365); return t(`${y} tahun lagi`, `${y} ${plural(y, 'year', 'years')} left`);
}

/* ============================== Theme constants (same as Android) ============================== */
const ACCENTS = [['#4F46E5', '#0EA5E9'], ['#DB2777', '#F97316'], ['#059669', '#14B8A6'], ['#7C3AED', '#EC4899'],
  ['#1F2937', '#4B5563'], ['#EA580C', '#EAB308'], ['#0284C7', '#22D3EE'], ['#B91C1C', '#F43F5E'],
  ['#FFFFFF', '#E5E7EB'], ['#E5E7EB', '#9CA3AF'], ['#6B7280', '#374151'], ['#111827', '#000000']]; // + white, silver, grey, black
const accIdx = i => (((i | 0) % ACCENTS.length) + ACCENTS.length) % ACCENTS.length;
const accentLight = i => accIdx(i) === 8 || accIdx(i) === 9;   // white & silver need dark text
const accent = i => `background:linear-gradient(135deg,${ACCENTS[accIdx(i)].join(',')})` + (accentLight(i) ? ';--on:#1B1D26;--plate:#111;--plate-ink:#fff;box-shadow:inset 0 0 0 1px rgba(0,0,0,.08)' : '');
const statusColor = d => d == null ? 'var(--none)' : d < 0 ? 'var(--overdue)' : d <= 7 ? 'var(--critical)' : d <= 30 ? 'var(--warning)' : 'var(--ok)';

const VTYPES = {
  CAR: { ms: 'Kereta', en: 'Car', icon: 'directions_car' },
  SUV: { ms: 'SUV / MPV', en: 'SUV / MPV', icon: 'airport_shuttle' },
  MOTORCYCLE: { ms: 'Motosikal', en: 'Motorcycle', icon: 'two_wheeler' },
  VAN: { ms: 'Van / Lori', en: 'Van / Truck', icon: 'local_shipping' },
};
const vtype = k => VTYPES[k] || VTYPES.CAR;
const CATS = {
  SERVICE: { ms: 'Servis Berkala', en: 'Routine Service', icon: 'build', c: '#4F46E5' },
  OIL: { ms: 'Minyak Hitam', en: 'Engine Oil', icon: 'water_drop', c: '#0F172A' },
  TYRE: { ms: 'Tayar', en: 'Tyres', icon: 'tire_repair', c: '#64748B' },
  BATTERY: { ms: 'Bateri', en: 'Battery', icon: 'battery_charging_full', c: '#16A34A' },
  BRAKE: { ms: 'Brek', en: 'Brakes', icon: 'adjust', c: '#DC2626' },
  AIRCOND: { ms: 'Aircond', en: 'Air-cond', icon: 'ac_unit', c: '#0EA5E9' },
  ENGINE: { ms: 'Enjin', en: 'Engine', icon: 'construction', c: '#EA580C' },
  BODY: { ms: 'Badan / Cat', en: 'Body / Paint', icon: 'format_paint', c: '#DB2777' },
  OTHER: { ms: 'Lain-lain', en: 'Others', icon: 'more_horiz', c: '#8B5CF6' },
};
const cat = k => CATS[k] || CATS.OTHER;
const lbl = o => t(o.ms, o.en);
const DUE = {
  ROAD_TAX: { ms: 'Cukai Jalan', en: 'Road Tax', icon: 'receipt_long' },
  INSURANCE: { ms: 'Insurans', en: 'Insurance', icon: 'shield' },
  SERVICE: { ms: 'Servis Seterusnya', en: 'Next Service', icon: 'build' },
  REMINDER: { ms: 'Peringatan', en: 'Reminder', icon: 'notifications_active' },
};

/* ============================== Domain ============================== */
const byId = () => Object.fromEntries(db.vehicles.map(v => [v.id, v]));
const vehiclesSorted = () => [...db.vehicles].sort((a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base' }));
const byDateDesc = (a, b) => b.date.localeCompare(a.date) || b.id - a.id;

function dueItems() {
  const items = [], vs = byId();
  for (const v of db.vehicles) {
    if (v.roadTaxExpiry) items.push({ type: 'ROAD_TAX', v, date: v.roadTaxExpiry });
    if (v.insuranceExpiry) items.push({ type: 'INSURANCE', v, date: v.insuranceExpiry });
    if (v.nextServiceDate) items.push({ type: 'SERVICE', v, date: v.nextServiceDate });
  }
  for (const r of db.reminders) if (!r.done) items.push({ type: 'REMINDER', v: vs[r.vehicleId] || null, date: r.date, r });
  items.forEach(i => { i.days = daysLeft(i.date); i.title = i.r ? i.r.title : lbl(DUE[i.type]); });
  return items.sort((a, b) => a.date.localeCompare(b.date));
}

function fuelEfficiency(records) {
  const w = records.filter(r => r.mileage != null).sort((a, b) => a.mileage - b.mileage);
  if (w.length < 2) return null;
  const dist = w[w.length - 1].mileage - w[0].mileage, lit = w.slice(1).reduce((s, r) => s + r.liters, 0);
  return dist > 0 && lit > 0 ? dist / lit : null;
}

const bumpMileage = (vid, m) => { const v = db.vehicles.find(x => x.id === vid); if (v && m != null && m > v.mileage) v.mileage = m; };
function upsert(list, obj) { const i = db[list].findIndex(x => x.id === obj.id); if (i >= 0) db[list][i] = obj; else db[list].push(obj); }
function deleteVehicle(id) {
  db.vehicles = db.vehicles.filter(v => v.id !== id);
  for (const k of ['maintenance', 'fuel', 'reminders']) db[k] = db[k].filter(r => r.vehicleId !== id);
  save();
}

/* ============================== Google Drive sync ============================== */
const CLIENT_ID = (window.GARAJ_CONFIG || {}).googleClientId || '';
const sync = () => settings.sync || null;                 // { email, token, exp, fileId, last, reconciled }
const tokenOk = () => !!(sync()?.token && sync().exp > Date.now());
const dataOf = d => ({ vehicles: d.vehicles, maintenance: d.maintenance, fuel: d.fuel, reminders: d.reminders, deletions: d.deletions });
let syncing = false, syncAgain = false, syncTimer = 0, syncError = '';
function scheduleSync(ms = 2500) { if (!sync() || !tokenOk()) return; clearTimeout(syncTimer); syncTimer = setTimeout(() => syncNow(), ms); }
function applyData(d) { db = { ...d, nextId: db.nextId }; persist(); snapshot(); }

async function syncNow(manual) {
  if (!sync()) return;
  if (!tokenOk()) { if (manual) signIn(); else render(); return; }
  if (syncing) { syncAgain = true; return; }
  syncing = true; syncError = ''; if (manual) render();
  const s = sync(), token = s.token;
  try {
    let fileId = s.fileId || await GSync.drive.find(token);
    let remote = { vehicles: [], maintenance: [], fuel: [], reminders: [], deletions: [] };
    if (fileId) {
      try { remote = await GSync.drive.download(token, fileId); }
      catch (e) { if (e instanceof GSync.AuthError) throw e; fileId = await GSync.drive.find(token); if (fileId) remote = await GSync.drive.download(token, fileId); }
      if (!remote || remote.app !== 'GarajSaya') throw new Error('bad file');
      if ((remote.format | 0) > 2) throw new Error(t('Data sync daripada versi app yang lebih baharu. Sila kemas kini.', 'Sync data is from a newer app version. Please update.'));
    }
    if (!s.reconciled) { stamp(); applyData(GSync.reconcileIds(dataOf(db), remote, GSync.randomId)); }
    stamp();
    const merged = GSync.merge(dataOf(db), remote);
    if (!fileId || !GSync.same(merged, GSync.merge(remote, remote)))
      fileId = await GSync.drive.upload(token, fileId, { app: 'GarajSaya', format: 2, kind: 'sync', updatedAt: Date.now(), ...merged });
    stamp();                                    // keep edits made while we were waiting on the network
    const final = GSync.merge(dataOf(db), merged);
    if (!GSync.same(final, merged)) syncAgain = true;
    applyData(final);
    Object.assign(s, { fileId, last: Date.now(), reconciled: true }); saveSettings();
    if (manual) toast(t('Sync selesai', 'Sync complete'));
  } catch (e) {
    if (e instanceof GSync.AuthError) { s.token = null; s.exp = 0; saveSettings(); syncError = ''; if (manual) signIn(); }
    else { syncError = navigator.onLine === false ? t('Tiada sambungan internet', 'No internet connection') : (e.message || String(e)); if (manual) toast(t('Sync gagal: ', 'Sync failed: ') + syncError); }
  } finally {
    syncing = false;
    if (!form) render();
    if (syncAgain) { syncAgain = false; scheduleSync(500); }
  }
}

function signIn() {
  if (!CLIENT_ID) { toast(t('Sync belum dikonfigurasi (tiada Google Client ID).', 'Sync is not configured yet (no Google Client ID).')); return; }
  const state = GSync.randomId().toString(36);
  sessionStorage.setItem('garajsaya.oauth', JSON.stringify({ state, back: location.hash || '#/' }));
  location.assign(GSync.authUrl(CLIENT_ID, location.origin + location.pathname, state, sync()?.email));
}
/** Coming back from Google: the token arrives in the URL hash. */
function handleRedirect() {
  const r = GSync.parseRedirect(location.hash); if (!r) return;
  let saved = {}; try { saved = JSON.parse(sessionStorage.getItem('garajsaya.oauth')) || {}; } catch {}
  sessionStorage.removeItem('garajsaya.oauth');
  history.replaceState(null, '', location.pathname + location.search + (saved.back || '#/settings'));
  if (r.error || !r.token || r.state !== saved.state) { if (r.error !== 'access_denied') setTimeout(() => toast(t('Log masuk Google gagal', 'Google sign-in failed')), 300); return; }
  settings.sync = { ...(settings.sync || {}), token: r.token, exp: Date.now() + (r.expiresIn - 60) * 1000 };
  saveSettings();
  GSync.drive.email(r.token).then(email => {
    const s = sync(); if (s.email && s.email !== email) { s.fileId = null; s.reconciled = false; }
    s.email = email; saveSettings(); syncNow();
  }).catch(() => syncNow());
}
function signOut() {
  const tok = sync()?.token;
  if (tok) fetch('https://oauth2.googleapis.com/revoke?token=' + encodeURIComponent(tok), { method: 'POST' }).catch(() => {});
  delete settings.sync; saveSettings(); render();
}
const ago = ms => { const m = Math.round((Date.now() - ms) / 60000);
  return m < 1 ? t('baru sahaja', 'just now') : m < 60 ? t(`${m} min lalu`, `${m} min ago`) : m < 1440 ? t(`${Math.round(m / 60)} jam lalu`, `${Math.round(m / 60)} h ago`) : fmtDate(iso(new Date(ms))); };

/* ============================== UI helpers ============================== */
const I = (name, style = '') => `<span class="i" aria-hidden="true"${style ? ` style="${style}"` : ''}>${name}</span>`;
const badge = (icon, color, cls = '') => `<span class="badge ${cls}" style="background:color-mix(in srgb,${color} 14%,transparent);color:${color}">${I(icon)}</span>`;
const vavatar = (v, size = 40) => `<span class="badge" style="${accent(v.accent)};width:${size}px;height:${size}px;border-radius:${size / 3}px;color:var(--on,#fff)">${I(vtype(v.type).icon, `font-size:${size * .55}px`)}</span>`;
const statusChip = d => `<span class="chip-status" style="color:${statusColor(d)};background:color-mix(in srgb,${statusColor(d)} 14%,transparent)">${esc(d == null ? t('Tiada data', 'No data') : relative(d))}</span>`;
const section = (title, action, act) => `<div class="section"><h2>${esc(title)}</h2>${action ? `<button class="textbtn" data-a="${act}">${esc(action)}</button>` : ''}</div>`;
const listrow = (icon, t1, t2, trailing = '') => `<div class="listrow">${icon}<div class="txt"><div class="t1">${esc(t1)}</div><div class="t2">${esc(t2)}</div></div>${trailing}</div>`;
const empty = (icon, title, sub) => `<div class="empty"><div class="circle">${I(icon)}</div><b>${esc(title)}</b><p>${esc(sub)}</p></div>`;
const amount = x => `<span class="amount">${rm(x)}</span>`;
const plate = (p, light) => `<span class="plate${light ? ' light' : ''}">${esc(p)}</span>`;
const topbar = (title, { close, actions = '' } = {}) => `<header class="topbar"><button class="iconbtn" data-a="back" aria-label="${t('Kembali', 'Back')}">${I(close ? 'close' : 'arrow_back')}</button><div class="title">${esc(title)}</div>${actions}</header>`;
const chips = (items, sel, name, labelFn, iconFn) => `<div class="chips">${items.map(k => `<button class="chip${String(k) === String(sel) ? ' on' : ''}" data-a="chip" data-name="${name}" data-v="${esc(k)}">${iconFn ? I(iconFn(k)) : ''}${esc(labelFn(k))}</button>`).join('')}</div>`;

function toast(msg) {
  document.querySelector('.toast')?.remove();
  const d = document.createElement('div'); d.className = 'toast'; d.textContent = msg; document.body.append(d);
  setTimeout(() => d.remove(), 3500);
}

let dialog = null; // { title, text, icon, html, ok, okLabel, danger }
function openDialog(d) { dialog = d; renderDialog(); }
function closeDialog() { dialog = null; renderDialog(); }
function renderDialog() {
  document.querySelector('.scrim')?.remove();
  if (!dialog) return;
  const s = document.createElement('div'); s.className = 'scrim';
  s.innerHTML = `<div class="dialog${dialog.icon ? ' center' : ''}" role="dialog" aria-modal="true">${dialog.icon ? `<div class="ic">${I(dialog.icon, dialog.iconColor ? `color:${dialog.iconColor}` : '')}</div>` : ''}
    <h3>${esc(dialog.title)}</h3>${dialog.html ?? `<p>${esc(dialog.text)}</p>`}
    <div class="acts"><button class="textbtn" data-a="dlg-cancel">${t('Batal', 'Cancel')}</button><button class="textbtn${dialog.danger ? ' danger' : ''}" data-a="dlg-ok">${esc(dialog.okLabel)}</button></div></div>`;
  s.addEventListener('click', e => { if (e.target === s) closeDialog(); });
  document.body.append(s);
}

/* ============================== Router ============================== */
const ui = { tab: 0, kind: 'all', vfilter: 0, q: '', year: new Date().getFullYear() };
let form = null, formKey = '';
const route = () => (location.hash.replace(/^#\/?/, '') || 'home').split('/');
const go = h => { location.hash = h; };
const tab = h => { history.replaceState(null, '', h); render(); };
const back = () => { if (history.state?.inApp || document.referrer.includes(location.host) || history.length > 1) history.back(); else location.replace('#/'); };

function render() {
  const [name, a, b] = route();
  const views = { home: Dashboard, vehicles: Vehicles, records: Records, stats: Stats, vehicle: Detail, settings: Settings,
    'edit-vehicle': EditVehicle, 'edit-maint': EditMaint, 'edit-fuel': EditFuel, 'edit-rem': EditReminder };
  const view = views[name] || Dashboard;
  const key = location.hash;
  if (key !== formKey) { form = null; formKey = key; }
  const tabs = ['home', 'vehicles', 'records', 'stats'];
  const isTab = tabs.includes(name) || !views[name];
  const html = view(+a || 0, +b || 0);
  const app = document.getElementById('app');
  const y = isTab && app.dataset.view === name ? scrollY : 0;
  app.dataset.view = name;
  app.innerHTML = html + (isTab ? navbar(views[name] ? name : 'home') : '');
  document.documentElement.lang = settings.lang;
  scrollTo(0, y);
  try { const n = dueItems().filter(d => d.days <= 7).length; n ? navigator.setAppBadge?.(n) : navigator.clearAppBadge?.(); } catch {}
}
const navbar = cur => `<nav class="navbar">${[['home', 'home', t('Utama', 'Home')], ['vehicles', 'directions_car', t('Kenderaan', 'Vehicles')],
  ['records', 'history', t('Rekod', 'Records')], ['stats', 'bar_chart', t('Statistik', 'Statistics')]]
  .map(([r, ic, l]) => `<a href="#/${r}" data-a="tab" data-v="#/${r}" class="${cur === r ? 'on' : ''}"><span class="pill">${I(ic)}</span>${esc(l)}</a>`).join('')}</nav>`;

/* ============================== Screens ============================== */
function greeting() {
  const h = new Date().getHours();
  return h >= 5 && h <= 11 ? t('Selamat pagi', 'Good morning') : h <= 13 && h >= 12 ? t('Selamat tengah hari', 'Good afternoon')
    : h >= 14 && h <= 18 ? t('Selamat petang', 'Good afternoon') : t('Selamat malam', 'Good evening');
}
const isIOS = /iP(hone|ad|od)/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const standalone = matchMedia('(display-mode: standalone)').matches || navigator.standalone;

function Dashboard() {
  const vs = vehiclesSorted(), vmap = byId(), due = dueItems(), now = today().slice(0, 7);
  const monthSpend = [...db.maintenance, ...db.fuel].filter(r => r.date.startsWith(now)).reduce((s, r) => s + r.cost, 0);
  const attention = due.filter(d => d.days <= 60), urgent = due.filter(d => d.days <= 7).length;
  const first = vs[0]?.id || 0;
  const age = settings.lastBackup ? daysLeft(today()) - daysLeft(settings.lastBackup) : null;
  let h = `<main class="screen">
    <div class="row"><div class="grow"><p class="subtitle" style="font-size:16px">${esc(greeting())} 👋</p><h1>Garaj Saya</h1></div>
      <button class="iconbtn tonal" data-a="go" data-v="#/settings" aria-label="${t('Tetapan', 'Settings')}">${I('settings')}</button></div>
    <div class="grad hero" style="margin-top:16px"><span class="i ghost">directions_car</span>
      <div class="sub" style="color:rgba(255,255,255,.8)">${t('Perbelanjaan bulan ini', 'Spending this month')}</div><div class="big">${rm(monthSpend)}</div>
      <div class="row" style="margin-top:18px"><div class="grow"><b style="font-size:22px">${vs.length}</b><div class="lbl" style="font-size:12px">${t('Kenderaan', 'Vehicles')}</div></div>
      <div class="grow"><b style="font-size:22px">${urgent}</b><div class="lbl" style="font-size:12px">${t('Segera (≤7 hari)', 'Urgent (≤7 days)')}</div></div></div></div>
    <div class="quick">
      ${[['build', 'var(--primary)', t('Servis', 'Service'), vs.length ? `#/edit-maint/${first}/0` : '#/edit-vehicle/0'],
        ['local_gas_station', '#F97316', t('Minyak', 'Fuel'), vs.length ? `#/edit-fuel/${first}/0` : '#/edit-vehicle/0'],
        ['notifications_active', '#10B981', t('Ingatan', 'Reminder'), `#/edit-rem/${first}/0`],
        ['add', '#8B5CF6', t('Kenderaan', 'Vehicles'), '#/edit-vehicle/0']]
        .map(([ic, c, l, r]) => `<button class="card" data-a="go" data-v="${r}">${badge(ic, c, 's40')}<span>${esc(l)}</span></button>`).join('')}
    </div>`;
  if (isIOS && !standalone && !settings.hideInstall) h += `<div class="card" style="margin-top:12px">${listrow(badge('add_to_home_screen', 'var(--primary)'),
    t('Pasang di Skrin Utama', 'Install on Home Screen'),
    t('Tekan ikon Kongsi di Safari, kemudian "Add to Home Screen". App akan dibuka skrin penuh dan berfungsi tanpa internet.',
      'Tap the Share icon in Safari, then "Add to Home Screen". The app opens full-screen and works offline.'),
    `<button class="iconbtn" data-a="hide-install" aria-label="${t('Tutup', 'Close')}">${I('close')}</button>`)}</div>`;
  if (!vs.length) return h + `<button class="card" style="margin-top:16px" data-a="go" data-v="#/edit-vehicle/0">${empty('directions_car', t('Belum ada kenderaan', 'No vehicles yet'),
    t('Tambah kenderaan pertama anda untuk mula menjejak servis, cukai jalan & insurans.', 'Add your first vehicle to start tracking service, road tax & insurance.'))}</button></main>`;
  if (sync() && !tokenOk()) h += `<button class="card" style="margin-top:12px" data-a="sync-login">${listrow(badge('cloud_off', 'var(--warning)'),
    t('Sync Google Drive dijeda', 'Google Drive sync paused'), t('Log masuk semula untuk sync dengan peranti lain.', 'Sign in again to sync with your other devices.'), I('login', 'color:var(--primary)'))}</button>`;
  if (!sync() && (age == null || age > 30)) h += `<button class="card" style="margin-top:12px" data-a="go" data-v="#/settings">${listrow(badge('cloud_upload', 'var(--warning)'),
    t('Sandarkan data anda', 'Back up your data'),
    age == null ? t('Belum ada sandaran. Lindungi rekod anda jika telefon hilang atau ditukar.', 'No backup yet. Protect your records in case you lose or change your phone.')
      : t(`Sandaran terakhir ${age} hari lalu.`, `Last backup was ${age} days ago.`), I('chevron_right', 'color:var(--muted)'))}</button>`;
  h += section(t('Perlu Perhatian', 'Needs Attention'));
  h += attention.length ? `<div class="stack8">${attention.slice(0, 8).map(dueRow).join('')}</div>`
    : `<div class="card">${listrow(badge('check_circle', 'var(--ok)'), t('Semuanya terkini!', 'All up to date!'), t('Tiada dokumen atau servis yang tamat dalam masa 60 hari.', 'Nothing expires or is due within 60 days.'))}</div>`;
  h += section(t('Kenderaan Saya', 'My Vehicles'), t('Lihat semua', 'See all'), 'tab" data-v="#/vehicles');
  h += `<div class="hscroll">${vs.map(v => { const d = v.roadTaxExpiry ? daysLeft(v.roadTaxExpiry) : null;
    return `<button class="grad mini" style="${accent(v.accent)}" data-a="go" data-v="#/vehicle/${v.id}">
      <div class="row gap8"><b class="grow" style="font-size:16px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(v.name)}</b>${plate(v.plateNumber, true)}</div>
      <div class="lbl" style="margin-top:18px">Odometer</div><b style="font-size:16px">${km(v.mileage)}</b>
      <div class="row gap8" style="margin-top:10px;font-size:12px;font-weight:500"><span style="width:8px;height:8px;border-radius:50%;background:${statusColor(d)}"></span>${t('Cukai jalan: ', 'Road tax: ')}${esc(d == null ? '—' : relative(d))}</div></button>`; }).join('')}</div>`;
  const recent = [...db.maintenance].sort(byDateDesc).slice(0, 4);
  if (recent.length) h += section(t('Rekod Terkini', 'Recent Records'), t('Semua', 'All'), 'tab" data-v="#/records') +
    `<div class="card">${recent.map(r => { const c = cat(r.category);
      return listrow(badge(c.icon, c.c, 's40'), r.title || lbl(c), `${vmap[r.vehicleId]?.name ?? '-'} · ${fmtDate(r.date)}`, amount(r.cost)); }).join('')}</div>`;
  return h + '</main>';
}

function dueRow(d) {
  const target = d.r ? `#/edit-rem/${d.r.vehicleId || 0}/${d.r.id}` : `#/vehicle/${d.v.id}`;
  return `<button class="card" data-a="go" data-v="${target}">${listrow(badge(DUE[d.type].icon, statusColor(d.days)), d.title,
    [d.v ? `${d.v.name} · ${d.v.plateNumber}` : null, fmtDate(d.date)].filter(Boolean).join(' · '), statusChip(d.days))}</button>`;
}

function Vehicles() {
  const vs = vehiclesSorted();
  let h = `<main class="screen"><h1>${t('Kenderaan', 'Vehicles')}</h1>
    <p class="subtitle" style="margin-bottom:18px">${esc(t(`${vs.length} kenderaan berdaftar`, `${vs.length} registered ${plural(vs.length, 'vehicle', 'vehicles')}`))}</p><div class="col" style="gap:14px">`;
  if (!vs.length) h += `<button class="card" data-a="go" data-v="#/edit-vehicle/0">${empty('directions_car', t('Garaj masih kosong', 'Your garage is empty'), t('Tekan butang + untuk menambah kenderaan.', 'Tap the + button to add a vehicle.'))}</button>`;
  h += vs.map(v => `<button class="vcard" data-a="go" data-v="#/vehicle/${v.id}">
    <div class="grad top" style="${accent(v.accent)}"><span class="i ghost">${vtype(v.type).icon}</span>
      <div class="row gap12"><div class="grow"><div style="font-size:22px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(v.name)}</div>
      <div class="sub">${esc([v.brand, v.model, v.year].filter(Boolean).join(' '))}</div></div>${plate(v.plateNumber, true)}</div>
      <div class="lbl" style="margin-top:16px">Odometer</div><b style="font-size:16px">${km(v.mileage)}</b></div>
    <div class="bottom"><div><div class="k">${t('Cukai Jalan', 'Road Tax')}</div>${statusChip(v.roadTaxExpiry ? daysLeft(v.roadTaxExpiry) : null)}</div>
      <div><div class="k">${t('Insurans', 'Insurance')}</div>${statusChip(v.insuranceExpiry ? daysLeft(v.insuranceExpiry) : null)}</div></div></button>`).join('');
  return h + `</div></main><button class="fab" data-a="go" data-v="#/edit-vehicle/0">${I('add')}${t('Tambah', 'Add')}</button>`;
}

function Detail(id) {
  const v = db.vehicles.find(x => x.id === id);
  if (!v) { setTimeout(() => location.replace('#/vehicles')); return ''; }
  const maint = db.maintenance.filter(r => r.vehicleId === id).sort(byDateDesc);
  const fuel = db.fuel.filter(r => r.vehicleId === id).sort(byDateDesc);
  const rem = db.reminders.filter(r => r.vehicleId === id).sort((a, b) => a.done - b.done || a.date.localeCompare(b.date));
  const eff = fuelEfficiency(fuel);
  const tile = (type, date) => { const d = date ? daysLeft(date) : null;
    return `<div class="card tile">${badge(DUE[type].icon, statusColor(d), 's38')}<div class="k">${lbl(DUE[type])}</div><div class="v">${fmtDate(date)}</div>${statusChip(d)}
      <div><button class="textbtn" style="padding:10px 0 0" data-a="renew" data-v="${type}" data-id="${id}">${I('autorenew', 'font-size:16px')}${t('Perbaharui', 'Renew')}</button></div></div>`; };
  let svc = `<div class="card pad16"><div class="row gap12">${badge('build', 'var(--primary)', 's38')}<div class="grow"><div style="font-size:14px;font-weight:600">${t('Servis Seterusnya', 'Next Service')}</div>
    <div class="t2 muted" style="font-size:12px">${esc([v.nextServiceDate && fmtDate(v.nextServiceDate), v.nextServiceMileage != null && km(v.nextServiceMileage)].filter(Boolean).join(t(' atau ', ' or ')) || t('Belum ditetapkan — edit kenderaan untuk tetapkan', 'Not set — edit the vehicle to set it'))}</div></div>
    ${v.nextServiceDate ? statusChip(daysLeft(v.nextServiceDate)) : ''}</div>`;
  if (v.nextServiceMileage != null) {
    const rem_ = v.nextServiceMileage - v.mileage, p = Math.min(1, Math.max(0, 1 - rem_ / 10000));
    const c = rem_ < 0 ? 'var(--overdue)' : rem_ <= 1000 ? 'var(--critical)' : 'var(--ok)';
    svc += `<div class="progress"><span style="width:${p * 100}%;background:${c}"></span><span style="flex:1;background:color-mix(in srgb,${c} 15%,transparent)"></span></div>
      <div style="font-size:12px;font-weight:500;color:${c};margin-top:6px">${esc(rem_ >= 0 ? t(`${grouped(rem_)} km lagi`, `${grouped(rem_)} km to go`) : t(`Lewat ${grouped(-rem_)} km`, `Overdue by ${grouped(-rem_)} km`))}</div>`;
  }
  svc += '</div>';
  const tabs = [t(`Servis (${maint.length})`, `Service (${maint.length})`), t(`Minyak (${fuel.length})`, `Fuel (${fuel.length})`), t(`Ingatan (${rem.length})`, `Alerts (${rem.length})`)];
  let list;
  if (ui.tab === 0) list = maint.length ? maint.map(r => { const c = cat(r.category);
      return `<button class="card" data-a="go" data-v="#/edit-maint/${id}/${r.id}">${listrow(badge(c.icon, c.c), r.title || lbl(c), [fmtDate(r.date), r.mileage != null && km(r.mileage), r.workshop].filter(Boolean).join(' · '), amount(r.cost))}</button>`; }).join('')
    : empty('build', t('Tiada rekod servis', 'No service records'), t('Rekod setiap servis untuk sejarah penyelenggaraan yang lengkap.', 'Log every service for a complete maintenance history.'));
  else if (ui.tab === 1) list = fuel.length ? fuel.map(r => `<button class="card" data-a="go" data-v="#/edit-fuel/${id}/${r.id}">${listrow(badge('local_gas_station', '#F97316'),
      `${f2(r.liters)} L` + (r.liters > 0 ? ` · RM ${f2(r.cost / r.liters)}/L` : ''), [fmtDate(r.date), r.mileage != null && km(r.mileage)].filter(Boolean).join(' · '), amount(r.cost))}</button>`).join('')
    : empty('local_gas_station', t('Tiada rekod minyak', 'No fuel records'), t('Rekod isian minyak untuk kira penggunaan km/L.', 'Log your fill-ups to track km/L.'));
  else list = rem.length ? rem.map(r => `<div class="card"><div class="listrow">
      <button class="iconbtn" style="margin:-4px" data-a="toggle-rem" data-id="${r.id}" aria-label="${t('Selesai', 'Done')}">${I(r.done ? 'check_circle' : 'radio_button_unchecked', `color:${r.done ? 'var(--ok)' : 'var(--muted)'}`)}</button>
      <button class="txt" style="text-align:left" data-a="go" data-v="#/edit-rem/${id}/${r.id}"><div class="t1">${esc(r.title)}</div><div class="t2">${esc(fmtDate(r.date) + (r.notes ? ' · ' + r.notes : ''))}</div></button>
      ${r.done ? '' : statusChip(daysLeft(r.date))}</div></div>`).join('')
    : empty('notifications_active', t('Tiada peringatan', 'No reminders'), t('Contoh: Puspakom, bayaran ansuran, tukar tayar.', 'E.g. Puspakom inspection, loan instalment, tyre change.'));
  const fab = [[t('Rekod Servis', 'Service Record'), `#/edit-maint/${id}/0`], [t('Isi Minyak', 'Refuel'), `#/edit-fuel/${id}/0`], [t('Peringatan', 'Reminder'), `#/edit-rem/${id}/0`]][ui.tab];
  return topbar(v.name, { actions: `<button class="iconbtn" data-a="go" data-v="#/edit-vehicle/${id}" aria-label="Edit">${I('edit')}</button><button class="iconbtn" data-a="del-vehicle" data-id="${id}" aria-label="${t('Padam', 'Delete')}">${I('delete')}</button>` }) +
  `<main class="screen sub col"><div class="grad dhero" style="${accent(v.accent)}"><span class="i ghost">${vtype(v.type).icon}</span>${plate(v.plateNumber, true)}
      <div style="font-size:24px;font-weight:700;margin-top:12px">${esc([v.brand, v.model].filter(Boolean).join(' ') || v.name)}</div>
      <div class="sub">${esc([lbl(vtype(v.type)), v.year, v.color].filter(Boolean).join(' · '))}</div>
      <div class="lbl" style="margin-top:16px">Odometer</div><b style="font-size:22px">${km(v.mileage)}</b></div>
    <div class="tiles">${tile('ROAD_TAX', v.roadTaxExpiry)}${tile('INSURANCE', v.insuranceExpiry)}</div>${svc}
    <div class="card stats3"><div><b>${rm(maint.reduce((s, r) => s + r.cost, 0))}</b><small>${t('Servis', 'Service')}</small></div>
      <div><b>${rm(fuel.reduce((s, r) => s + r.cost, 0))}</b><small>${t('Minyak', 'Fuel')}</small></div>
      <div><b>${eff ? f1(eff) + ' km/L' : '—'}</b><small>${t('Purata', 'Average')}</small></div></div>
    <div class="tabs">${tabs.map((x, i) => `<button class="${ui.tab === i ? 'on' : ''}" data-a="dtab" data-v="${i}">${esc(x)}</button>`).join('')}</div>
    ${list}</main><button class="fab nonav" data-a="go" data-v="${fab[1]}">${I('add')}${esc(fab[0])}</button>`;
}

function Records() {
  const vs = vehiclesSorted(), vmap = byId(), q = ui.q.trim().toLowerCase();
  let entries = [];
  if (ui.kind !== 'fuel') entries.push(...db.maintenance.map(r => ({ k: 'm', r })));
  if (ui.kind !== 'service') entries.push(...db.fuel.map(r => ({ k: 'f', r })));
  entries = entries.filter(e => !ui.vfilter || e.r.vehicleId === ui.vfilter).filter(e => {
    if (!q) return true; const v = vmap[e.r.vehicleId];
    const text = (e.k === 'm' ? `${e.r.title} ${CATS[e.r.category]?.ms} ${CATS[e.r.category]?.en} ${e.r.workshop} ${e.r.notes}` : 'minyak petrol fuel isi refuel') + ` ${v?.name} ${v?.plateNumber}`;
    return text.toLowerCase().includes(q);
  }).sort((a, b) => byDateDesc(a.r, b.r));
  const groups = []; for (const e of entries) { const m = e.r.date.slice(0, 7); if (groups.at(-1)?.m !== m) groups.push({ m, list: [] }); groups.at(-1).list.push(e); }
  let h = `<main class="screen"><h1>${t('Rekod', 'Records')}</h1><p class="subtitle">${t('Sejarah servis & isian minyak', 'Service & fuel history')}</p>
    <label class="search" style="margin-top:14px">${I('search', 'color:var(--muted)')}<input id="q" type="search" value="${esc(ui.q)}" placeholder="${esc(t('Cari rekod, bengkel, nota…', 'Search records, workshops, notes…'))}" autocomplete="off"></label>
    <div style="margin-top:10px">${chips(['all', 'service', 'fuel'], ui.kind, 'kind', k => ({ all: t('Semua', 'All'), service: t('Servis', 'Service'), fuel: t('Minyak', 'Fuel') })[k])}</div>
    ${vs.length > 1 ? `<div style="margin-top:8px">${chips([0, ...vs.map(v => v.id)], ui.vfilter, 'vfilter', k => +k ? vmap[k].name : t('Semua kenderaan', 'All vehicles'))}</div>` : ''}<div id="rlist">`;
  if (!entries.length) h += empty('history', t('Tiada rekod', 'No records'), q ? t('Tiada padanan untuk carian anda.', 'No records match your search.') : t('Rekod servis dan minyak akan dipaparkan di sini.', 'Service and fuel records will appear here.'));
  for (const g of groups) {
    const [y, m] = g.m.split('-').map(Number);
    h += `<div class="month"><b>${esc(fmtMonth(y, m - 1))}</b><span>${rm(g.list.reduce((s, e) => s + e.r.cost, 0))}</span></div><div class="stack8">`;
    h += g.list.map(({ k, r }) => { const v = vmap[r.vehicleId];
      if (k === 'm') { const c = cat(r.category); return `<button class="card" data-a="go" data-v="#/edit-maint/${r.vehicleId}/${r.id}">${listrow(badge(c.icon, c.c), r.title || lbl(c), [v?.name, fmtDate(r.date), r.mileage != null && km(r.mileage)].filter(Boolean).join(' · '), amount(r.cost))}</button>`; }
      return `<button class="card" data-a="go" data-v="#/edit-fuel/${r.vehicleId}/${r.id}">${listrow(badge('local_gas_station', '#F97316'), t('Isi minyak', 'Refuel') + ` · ${f2(r.liters)} L`, [v?.name, fmtDate(r.date), r.mileage != null && km(r.mileage)].filter(Boolean).join(' · '), amount(r.cost))}</button>`;
    }).join('') + '</div>';
  }
  h += '</div></main>';
  if (vs.length) h += `<button class="fab" data-a="go" data-v="#/edit-maint/${ui.vfilter || vs[0].id}/0">${I('add')}${t('Rekod', 'Add')}</button>`;
  return h;
}

function Stats() {
  const y = String(ui.year), vs = vehiclesSorted();
  const maint = db.maintenance.filter(r => r.date.startsWith(y)), fuel = db.fuel.filter(r => r.date.startsWith(y));
  const mt = maint.reduce((s, r) => s + r.cost, 0), ft = fuel.reduce((s, r) => s + r.cost, 0);
  const monthly = Array(12).fill(0); [...maint, ...fuel].forEach(r => monthly[+r.date.slice(5, 7) - 1] += r.cost);
  const max = Math.max(1, ...monthly), curM = new Date().getMonth();
  const byCat = Object.entries(maint.reduce((o, r) => (o[r.category] = (o[r.category] || 0) + r.cost, o), {})).sort((a, b) => b[1] - a[1]);
  const cmax = Math.max(1, ...byCat.map(x => x[1]));
  const letters = t('J F M A M J J O S O N D', 'J F M A M J J A S O N D').split(' ');
  let h = `<main class="screen"><div class="row"><div class="grow"><h1>${t('Statistik', 'Statistics')}</h1><p class="subtitle">${t('Perbelanjaan kenderaan', 'Vehicle spending')}</p></div>
    <div class="yearsw"><button class="iconbtn" data-a="year" data-v="-1" aria-label="${t('Tahun sebelum', 'Previous year')}">${I('chevron_left')}</button><b>${y}</b>
    <button class="iconbtn" data-a="year" data-v="1" aria-label="${t('Tahun seterusnya', 'Next year')}">${I('chevron_right')}</button></div></div>
    <div class="card pad18" style="margin-top:16px"><div style="font-size:14px;font-weight:600;color:var(--muted)">${esc(t(`Jumlah perbelanjaan ${y}`, `Total spending ${y}`))}</div>
      <div style="font-size:28px;font-weight:700;letter-spacing:-.5px">${rm(mt + ft)}</div>
      <div class="bars">${monthly.map((v, i) => `<div><i class="${i === curM && +y === new Date().getFullYear() ? 'cur' : ''}" style="height:${v / max * 100}%"></i></div>`).join('')}</div>
      <div class="blabels">${letters.map(l => `<span>${l}</span>`).join('')}</div></div>
    <div class="two"><div class="card small-stat">${badge('payments', 'var(--primary)', 's36')}<div class="k">${t('Servis & baiki', 'Service & repairs')}</div><div class="v">${rm(mt)}</div></div>
      <div class="card small-stat">${badge('local_gas_station', '#F97316', 's36')}<div class="k">${t('Minyak', 'Fuel')}</div><div class="v">${rm(ft)}</div></div></div>`;
  if (byCat.length) h += section(t('Mengikut Kategori', 'By Category')) + `<div class="card pad16 col" style="gap:14px">${byCat.map(([k, a]) => { const c = cat(k);
    return `<div class="row gap12">${badge(c.icon, c.c, 's36')}<div class="grow"><div class="row"><span class="grow" style="font-size:14px">${esc(lbl(c))}</span><span class="amount">${rm(a)}</span></div>
      <div class="lin"><span style="width:${a / cmax * 100}%;background:${c.c}"></span><span style="flex:1;background:color-mix(in srgb,${c.c} 12%,transparent)"></span></div></div></div>`; }).join('')}</div>`;
  if (vs.length) h += section(t('Mengikut Kenderaan', 'By Vehicle')) + `<div class="card pad16 col" style="gap:14px">${vs.map(v => {
    const m = maint.filter(r => r.vehicleId === v.id).reduce((s, r) => s + r.cost, 0), f = fuel.filter(r => r.vehicleId === v.id).reduce((s, r) => s + r.cost, 0);
    const eff = fuelEfficiency(db.fuel.filter(r => r.vehicleId === v.id));
    return `<div class="row gap12">${vavatar(v)}<div class="grow"><div style="font-size:14px;font-weight:600">${esc(v.name)}</div>
      <div class="muted" style="font-size:12px">${esc(t(`Servis ${rm(m)} · Minyak ${rm(f)}`, `Service ${rm(m)} · Fuel ${rm(f)}`) + (eff ? ` · ${f1(eff)} km/L` : ''))}</div></div><b class="amount">${rm(m + f)}</b></div>`; }).join('')}</div>`;
  return h + '</main>';
}

function Settings() {
  const age = settings.lastBackup ? daysLeft(today()) - daysLeft(settings.lastBackup) : null;
  const c = age == null ? 'var(--overdue)' : age > 30 ? 'var(--warning)' : 'var(--ok)';
  const dueCount = dueItems().length;
  return topbar(t('Tetapan', 'Settings')) + `<main class="screen sub col">
    <div class="section" style="padding-top:0"><h2>Bahasa / Language</h2></div>
    <div class="card pad16"><div class="row gap12">${badge('translate', 'var(--secondary)')}<span style="font-size:14px">${t('Pilih bahasa paparan app', 'Choose the app display language')}</span></div>
      <div class="grid2" style="margin-top:12px">${[['ms', 'Bahasa Melayu'], ['en', 'English']].map(([k, l]) => `<button class="btn h48${settings.lang === k ? '' : ' outline'}" data-a="lang" data-v="${k}">${settings.lang === k ? I('check', 'font-size:18px') : ''}${l}</button>`).join('')}</div></div>
    ${CLIENT_ID ? syncCard() : ''}
    <div class="section"><h2>${t('Sandaran Data', 'Data Backup')}</h2></div>
    <div class="card pad16"><div class="row gap12">${badge('cloud_upload', c)}<div class="grow"><div class="muted" style="font-size:12px;font-weight:500">${t('Sandaran terakhir', 'Last backup')}</div>
      <div style="font-size:14px;font-weight:600">${esc(age == null ? t('Belum pernah dibuat', 'Never') : age === 0 ? t('Hari ini', 'Today') : `${fmtDate(settings.lastBackup)} (${t(`${age} hari lalu`, `${age} days ago`)})`)}</div></div></div>
      <p class="muted" style="font-size:12px;margin:12px 0 14px">${t('Simpan semua kenderaan, rekod servis, rekod minyak dan peringatan ke dalam satu fail. Simpan fail itu di iCloud Drive, Google Drive atau hantar kepada diri sendiri. Fail ini juga boleh dibuka dalam app Garaj Saya Android.',
        'Save all vehicles, service records, fuel records and reminders into a single file. Keep it in iCloud Drive or Google Drive, or send it to yourself. The file also works with the Garaj Saya Android app.')}</p>
      <div class="col gap8"><button class="btn h50" data-a="export">${I('cloud_upload')}${t('Sandarkan sekarang', 'Back up now')}</button>
      <label class="btn h50 outline">${I('restore')}${t('Pulihkan daripada fail', 'Restore from file')}<input id="importfile" type="file" accept=".json,application/json,text/plain" hidden></label></div></div>
    <div class="section"><h2>${t('Peringatan Kalendar', 'Calendar Reminders')}</h2></div>
    <div class="card pad16"><div class="row gap12">${badge('event', 'var(--primary)')}<p class="muted grow" style="font-size:12px;margin:0">${t(
      'Tambah semua tarikh luput (cukai jalan, insurans, servis dan peringatan) ke Kalendar iPhone. Kalendar akan beri notifikasi 7 hari dan 1 hari sebelum tarikh.',
      'Add every expiry date (road tax, insurance, service and reminders) to your iPhone Calendar. Calendar will alert you 7 days and 1 day before each date.')}</p></div>
      <button class="btn h50 outline" style="margin-top:14px" data-a="ics" ${dueCount ? '' : 'disabled'}>${I('calendar_add_on')}${esc(t(`Tambah ${dueCount} tarikh ke Kalendar`, `Add ${dueCount} dates to Calendar`))}</button></div>
    <div class="section"><h2>${t('Tentang', 'About')}</h2></div>
    <div class="card">${listrow(badge('info', 'var(--primary)'), 'Garaj Saya 1.3.1', sync() ? t(`Disegerakkan dengan Google Drive · ${db.vehicles.length} kenderaan`, `Synced with Google Drive · ${db.vehicles.length} vehicles`)
      : t(`Data disimpan dalam telefon ini sahaja · ${db.vehicles.length} kenderaan`, `Data is stored on this phone only · ${db.vehicles.length} vehicles`))}</div></main>`;
}

function syncCard() {
  const s = sync(), head = `<div class="section"><h2>${t('Sync Antara Peranti', 'Sync Between Devices')}</h2></div>`;
  if (!s) return head + `<div class="card pad16"><div class="row gap12">${badge('cloud_sync', 'var(--primary)')}<p class="muted grow" style="font-size:12px;margin:0">${t(
    'Log masuk dengan akaun Google yang sama di Android dan iPhone. Data disimpan dalam folder tersembunyi app di Google Drive anda dan disegerakkan secara automatik.',
    'Sign in with the same Google account on Android and iPhone. Data is kept in a hidden app folder in your Google Drive and syncs automatically.')}</p></div>
    <button class="btn h50" style="margin-top:14px" data-a="sync-connect">${I('login')}${t('Sambung akaun Google', 'Connect Google account')}</button></div>`;
  const ok = tokenOk(), color = !ok || syncError ? 'var(--warning)' : 'var(--ok)';
  const status = syncing ? t('Sedang sync…', 'Syncing…') : !ok ? t('Perlu log masuk semula', 'Sign-in needed') : syncError ? t('Gagal: ', 'Failed: ') + syncError
    : s.last ? t('Sync terakhir ', 'Last synced ') + ago(s.last) : t('Belum sync', 'Not synced yet');
  return head + `<div class="card pad16"><div class="row gap12">${badge(ok && !syncError ? 'cloud_done' : 'cloud_off', color)}<div class="grow"><div style="font-size:14px;font-weight:600" id="sync-email">${esc(s.email || t('Akaun Google', 'Google account'))}</div>
      <div class="muted" style="font-size:12px" id="sync-status">${esc(status)}</div></div></div>
    <div class="grid2" style="margin-top:14px">${ok ? `<button class="btn h48" data-a="sync-now" ${syncing ? 'disabled' : ''}>${I('sync')}${t('Sync sekarang', 'Sync now')}</button>`
      : `<button class="btn h48" data-a="sync-login">${I('login')}${t('Log masuk', 'Sign in')}</button>`}
    <button class="btn h48 outline" data-a="sync-off">${I('logout')}${t('Putuskan', 'Disconnect')}</button></div></div>`;
}

/* ---------- Forms (state lives in `form`, so re-renders never lose input) ---------- */
const field = (key, label, { type = 'text', mode, sfx, pfx, multi } = {}) => `<label class="field${pfx ? ' haspfx' : ''}">${multi
  ? `<textarea data-f="${key}" placeholder=" ">${esc(form[key])}</textarea>`
  : `<input data-f="${key}" type="${type}" ${mode ? `inputmode="${mode}"` : ''} value="${esc(form[key])}" placeholder=" " autocomplete="off">`}
  <span class="l">${esc(label)}</span>${pfx ? `<span class="pfx">${pfx}</span>` : ''}${sfx ? `<span class="sfx">${sfx}</span>` : ''}</label>`;
const dateField = (key, label, clearable = true) => `<label class="field date"><span class="i ico">calendar_month</span>
  <input data-f="${key}" type="date" value="${esc(form[key] || '')}"><span class="l">${esc(label)}</span>
  ${clearable && form[key] ? `<button class="iconbtn clr" data-a="clear" data-v="${key}" aria-label="${t('Kosongkan', 'Clear')}">${I('close', 'color:var(--muted)')}</button>` : ''}</label>`;
const fsec = (title, body) => `<div class="card fsec"><div class="h">${esc(title)}</div>${body}</div>`;
const switchRow = (key, label, sub) => `<button class="switchrow" data-a="switch" data-v="${key}"><span class="txt">${esc(label)}${sub ? `<small>${esc(sub)}</small>` : ''}</span><span class="switch${form[key] ? ' on' : ''}"></span></button>`;
const vehiclePicker = (allowNone) => { const vs = vehiclesSorted(); return chips([...(allowNone ? [0] : []), ...vs.map(v => v.id)], form.vehicleId, 'vehicleId', k => +k ? `${byId()[k].name} · ${byId()[k].plateNumber}` : t('Umum', 'General')); };
const formShell = (title, body, canSave, delAction) => topbar(title, { close: true, actions: delAction ? `<button class="iconbtn" data-a="${delAction}" aria-label="${t('Padam', 'Delete')}">${I('delete')}</button>` : '' }) +
  `<main class="screen sub form col">${body}</main><div class="savebar"><button class="btn" data-a="save" ${canSave ? '' : 'disabled'}>${I('check')}${t('Simpan', 'Save')}</button></div>`;
const int = s => { const n = parseInt(String(s ?? '').replace(/\D/g, ''), 10); return Number.isFinite(n) ? n : null; };
const num = s => { const n = parseFloat(String(s ?? '').replace(',', '.')); return Number.isFinite(n) ? n : null; };
const plain = x => x ? (Number.isInteger(x) ? String(x) : f2(x)) : '';

function EditVehicle(id) {
  const ex = db.vehicles.find(v => v.id === id);
  if (!form) form = ex ? { ...ex, year: ex.year ?? '', mileage: String(ex.mileage), nextServiceMileage: ex.nextServiceMileage ?? '' }
    : { name: '', plateNumber: '', type: 'CAR', brand: '', model: '', year: '', color: '', mileage: '', roadTaxExpiry: null, insuranceExpiry: null,
        insuranceCompany: '', nextServiceDate: null, nextServiceMileage: '', notes: '', accent: db.vehicles.length % 8, _kind: 'vehicle', _id: 0 };
  form._kind = 'vehicle'; form._id = id;
  const body = `<div class="grad preview" style="${accent(form.accent)}"><span class="i ghost">${vtype(form.type).icon}</span>
      <div style="font-size:22px;font-weight:600" id="pv-name">${esc(form.name || t('Nama kenderaan', 'Vehicle name'))}</div>
      <div style="font-size:14px;font-weight:600;opacity:.85" id="pv-plate">${esc(form.plateNumber.toUpperCase() || 'ABC 1234')}</div></div>
    <div class="accents">${ACCENTS.map((_, i) => `<button class="${i === form.accent ? 'on' : ''}" style="${accent(i)}" data-a="accent" data-v="${i}" aria-label="${i + 1}"></button>`).join('')}</div>
    ${fsec(t('Maklumat Asas', 'Basic Info'), field('name', t('Nama panggilan (cth: Myvi Ayah) *', "Nickname (e.g. Dad's Myvi) *")) + field('plateNumber', t('No. pendaftaran *', 'Registration no. *')) +
      `<div class="flabel">${t('Jenis', 'Type')}</div>` + chips(Object.keys(VTYPES), form.type, 'type', k => lbl(VTYPES[k]), k => VTYPES[k].icon) +
      `<div class="grid2">${field('brand', t('Jenama', 'Brand'))}${field('model', 'Model')}</div><div class="grid2">${field('year', t('Tahun', 'Year'), { mode: 'numeric' })}${field('color', t('Warna', 'Colour'))}</div>` +
      field('mileage', t('Bacaan odometer', 'Odometer reading'), { mode: 'numeric', sfx: 'km' }))}
    ${fsec(t('Cukai Jalan & Insurans', 'Road Tax & Insurance'), dateField('roadTaxExpiry', t('Tarikh luput cukai jalan', 'Road tax expiry date')) + dateField('insuranceExpiry', t('Tarikh luput insurans', 'Insurance expiry date')) + field('insuranceCompany', t('Syarikat insurans', 'Insurance company')))}
    ${fsec(t('Servis Seterusnya', 'Next Service'), dateField('nextServiceDate', t('Tarikh servis', 'Service date')) + field('nextServiceMileage', t('Atau pada bacaan', 'Or at odometer'), { mode: 'numeric', sfx: 'km' }))}
    ${fsec(t('Nota', 'Notes'), field('notes', t('No. casis, no. enjin, dll.', 'Chassis no., engine no., etc.'), { multi: true }))}`;
  return formShell(id ? t('Edit Kenderaan', 'Edit Vehicle') : t('Tambah Kenderaan', 'Add Vehicle'), body, form.name.trim() && form.plateNumber.trim());
}
function saveVehicle() {
  const f = form, ex = db.vehicles.find(v => v.id === f._id);
  const v = { ...(ex || {}), id: ex ? ex.id : newId(), name: f.name.trim(), plateNumber: f.plateNumber.trim().toUpperCase(), brand: f.brand.trim(), model: f.model.trim(),
    year: int(f.year), type: f.type, color: f.color.trim(), mileage: int(f.mileage) ?? 0, roadTaxExpiry: f.roadTaxExpiry || null, insuranceExpiry: f.insuranceExpiry || null,
    insuranceCompany: f.insuranceCompany.trim(), nextServiceDate: f.nextServiceDate || null, nextServiceMileage: int(f.nextServiceMileage), notes: f.notes.trim(), accent: f.accent };
  upsert('vehicles', v); save();
}

function EditMaint(vid, id) {
  const ex = db.maintenance.find(r => r.id === id);
  if (!form) {
    const v = db.vehicles.find(x => x.id === vid);
    form = ex ? { ...ex, mileage: ex.mileage ?? '', cost: plain(ex.cost) }
      : { vehicleId: vid, category: 'SERVICE', title: '', date: today(), mileage: v?.mileage ? String(v.mileage) : '', cost: '', workshop: '', notes: '',
          setNext: true, nextDate: addMonths(today(), 6), nextKm: v?.mileage ? String(v.mileage + 10000) : '' };
  }
  form._kind = 'maint'; form._id = id;
  const svc = form.category === 'SERVICE' || form.category === 'OIL';
  const body = fsec(t('Kenderaan', 'Vehicles'), vehiclePicker()) +
    fsec(t('Butiran', 'Details'), `<div class="flabel">${t('Kategori', 'Category')}</div>` + chips(Object.keys(CATS), form.category, 'category', k => lbl(CATS[k]), k => CATS[k].icon) +
      field('title', t('Keterangan (cth: Servis 40,000 km)', 'Description (e.g. 40,000 km service)')) + dateField('date', t('Tarikh', 'Date'), false) +
      `<div class="grid2">${field('mileage', 'Odometer', { mode: 'numeric', sfx: 'km' })}${field('cost', t('Kos', 'Cost'), { mode: 'decimal', pfx: 'RM' })}</div>` +
      field('workshop', t('Bengkel / pusat servis', 'Workshop / service centre')) + field('notes', t('Nota (alat ganti ditukar, dll.)', 'Notes (parts replaced, etc.)'), { multi: true })) +
    (!id && svc ? fsec(t('Servis Seterusnya', 'Next Service'), switchRow('setNext', t('Tetapkan servis seterusnya', 'Set next service'), t('Dapatkan peringatan sebelum tiba masa servis', 'Get reminded before the service is due')) +
      (form.setNext ? dateField('nextDate', t('Tarikh servis seterusnya', 'Next service date')) + field('nextKm', t('Atau pada bacaan', 'Or at odometer'), { mode: 'numeric', sfx: 'km' }) : '')) : '');
  return formShell(id ? t('Edit Rekod', 'Edit Record') : t('Rekod Servis', 'Service Record'), body, db.vehicles.some(v => v.id === +form.vehicleId) && form.date, ex && 'del-maint');
}
function saveMaint() {
  const f = form, vid = +f.vehicleId, m = int(f.mileage);
  upsert('maintenance', { id: f._id || newId(), vehicleId: vid, date: f.date, category: f.category, title: f.title.trim(), mileage: m, cost: num(f.cost) ?? 0, workshop: f.workshop.trim(), notes: f.notes.trim() });
  bumpMileage(vid, m);
  if (!f._id && f.setNext && (f.category === 'SERVICE' || f.category === 'OIL')) {
    const v = db.vehicles.find(x => x.id === vid); v.nextServiceDate = f.nextDate || null; v.nextServiceMileage = int(f.nextKm);
  }
  save();
}

function EditFuel(vid, id) {
  const ex = db.fuel.find(r => r.id === id);
  if (!form) form = ex ? { ...ex, liters: plain(ex.liters), cost: plain(ex.cost), mileage: ex.mileage ?? '' }
    : { vehicleId: vid, date: today(), liters: '', cost: '', mileage: '', fullTank: true };
  form._kind = 'fuel'; form._id = id;
  const l = num(form.liters), c = num(form.cost);
  const body = fsec(t('Kenderaan', 'Vehicles'), vehiclePicker()) + fsec(t('Butiran Isian', 'Refuel Details'), dateField('date', t('Tarikh', 'Date'), false) +
    `<div class="grid2">${field('cost', t('Jumlah', 'Total'), { mode: 'decimal', pfx: 'RM' })}${field('liters', t('Liter', 'Litres'), { mode: 'decimal', sfx: 'L' })}</div>` +
    `<div id="ppl" style="font-size:12px;color:var(--primary)">${l > 0 && c != null ? esc(t(`Harga seliter: RM ${f2(c / l)}`, `Price per litre: RM ${f2(c / l)}`)) : ''}</div>` +
    field('mileage', 'Odometer', { mode: 'numeric', sfx: 'km' }) + switchRow('fullTank', t('Tangki penuh', 'Full tank'), t('Untuk pengiraan km/L yang tepat', 'For accurate km/L calculation')));
  return formShell(id ? t('Edit Isian', 'Edit Refuel') : t('Isi Minyak', 'Refuel'), body, db.vehicles.some(v => v.id === +form.vehicleId) && form.date && l > 0 && c != null, ex && 'del-fuel');
}
function saveFuel() {
  const f = form, vid = +f.vehicleId, m = int(f.mileage);
  upsert('fuel', { id: f._id || newId(), vehicleId: vid, date: f.date, liters: num(f.liters), cost: num(f.cost), mileage: m, fullTank: !!f.fullTank });
  bumpMileage(vid, m); save();
}

const suggestions = () => [t('Pemeriksaan Puspakom', 'Puspakom inspection'), t('Bayaran ansuran', 'Loan instalment'), t('Lesen memandu', 'Driving licence'),
  t('Tukar tayar', 'Change tyres'), 'Alignment & balancing', t('Tukar bateri', 'Replace battery'), t('Cuci kereta', 'Car wash')];
function EditReminder(vid, id) {
  const ex = db.reminders.find(r => r.id === id);
  if (!form) form = ex ? { ...ex, vehicleId: ex.vehicleId || 0 } : { vehicleId: vid, title: '', date: addMonths(today(), 1), notes: '', done: false };
  form._kind = 'rem'; form._id = id;
  const body = fsec(t('Untuk', 'For'), vehiclePicker(true)) + fsec(t('Peringatan', 'Reminder'), field('title', t('Tajuk *', 'Title *')) +
    chips(suggestions(), form.title, 'title', x => x) + dateField('date', t('Tarikh', 'Date'), false) + field('notes', t('Nota', 'Notes'), { multi: true }) +
    (id ? switchRow('done', t('Selesai', 'Done')) : ''));
  return formShell(id ? t('Edit Peringatan', 'Edit Reminder') : t('Peringatan Baharu', 'New Reminder'), body, form.title.trim() && form.date, ex && 'del-rem');
}
function saveReminder() {
  const f = form;
  upsert('reminders', { id: f._id || newId(), vehicleId: +f.vehicleId || null, title: f.title.trim(), date: f.date, notes: f.notes.trim(), done: !!f.done });
  save();
}

/* ============================== Backup (same JSON as Android) ============================== */
function exportJson() {
  const pick = (o, keys) => Object.fromEntries(keys.map(k => [k, o[k] ?? null]));
  return JSON.stringify({ app: 'GarajSaya', format: 1, exportedAt: Date.now(),
    vehicles: db.vehicles.map(v => pick(v, ['id', 'name', 'plateNumber', 'brand', 'model', 'year', 'type', 'color', 'mileage', 'roadTaxExpiry', 'insuranceExpiry', 'insuranceCompany', 'nextServiceDate', 'nextServiceMileage', 'notes', 'accent'])),
    maintenance: db.maintenance.map(r => pick(r, ['id', 'vehicleId', 'date', 'category', 'title', 'mileage', 'cost', 'workshop', 'notes'])),
    fuel: db.fuel.map(r => pick(r, ['id', 'vehicleId', 'date', 'liters', 'cost', 'mileage', 'fullTank'])),
    reminders: db.reminders.map(r => pick(r, ['id', 'vehicleId', 'title', 'date', 'notes', 'done'])) }, null, 2);
}
const summary = d => t(`${d.vehicles.length} kenderaan, ${d.maintenance.length} rekod servis, ${d.fuel.length} rekod minyak, ${d.reminders.length} peringatan`,
  `${d.vehicles.length} vehicles, ${d.maintenance.length} service records, ${d.fuel.length} fuel records, ${d.reminders.length} reminders`);

/** Validate everything first; only replace data if the whole file is good. Returns new db or throws a message. */
function parseBackup(text) {
  let o; try { o = JSON.parse(text); } catch { throw t('Fail ini bukan fail sandaran yang sah.', 'This is not a valid backup file.'); }
  if (!o || o.app !== 'GarajSaya') throw t('Fail ini bukan sandaran Garaj Saya.', 'This is not a Garaj Saya backup.');
  if ((o.format | 0) > 1) throw t('Sandaran ini daripada versi app yang lebih baharu. Sila kemas kini app.', 'This backup is from a newer app version. Please update the app.');
  const bad = () => { throw t('Fail sandaran rosak atau tidak lengkap.', 'The backup file is damaged or incomplete.'); };
  const D = /^\d{4}-\d{2}-\d{2}$/, arr = k => Array.isArray(o[k] ?? []) ? (o[k] ?? []) : bad();
  const req = (x, k, ty) => { if (typeof x[k] !== ty || (ty === 'number' && !Number.isFinite(x[k])) || (ty === 'string' && k === 'date' && !D.test(x[k]))) bad(); return x[k]; };
  const optD = v => v == null ? null : (D.test(v) ? v : bad());
  const optN = v => v == null ? null : (Number.isFinite(v) ? v : bad());
  const s = v => v == null ? '' : String(v);
  const out = blank();
  out.vehicles = arr('vehicles').map(x => ({ id: req(x, 'id', 'number'), name: req(x, 'name', 'string'), plateNumber: req(x, 'plateNumber', 'string'), brand: s(x.brand), model: s(x.model),
    year: optN(x.year), type: VTYPES[x.type] ? x.type : 'CAR', color: s(x.color), mileage: optN(x.mileage) ?? 0, roadTaxExpiry: optD(x.roadTaxExpiry), insuranceExpiry: optD(x.insuranceExpiry),
    insuranceCompany: s(x.insuranceCompany), nextServiceDate: optD(x.nextServiceDate), nextServiceMileage: optN(x.nextServiceMileage), notes: s(x.notes), accent: optN(x.accent) ?? 0 }));
  const ids = new Set(out.vehicles.map(v => v.id));
  out.maintenance = arr('maintenance').map(x => ({ id: req(x, 'id', 'number'), vehicleId: req(x, 'vehicleId', 'number'), date: req(x, 'date', 'string'), category: CATS[x.category] ? x.category : 'OTHER',
    title: s(x.title), mileage: optN(x.mileage), cost: optN(x.cost) ?? 0, workshop: s(x.workshop), notes: s(x.notes) })).filter(r => ids.has(r.vehicleId));
  out.fuel = arr('fuel').map(x => ({ id: req(x, 'id', 'number'), vehicleId: req(x, 'vehicleId', 'number'), date: req(x, 'date', 'string'), liters: req(x, 'liters', 'number'), cost: req(x, 'cost', 'number'),
    mileage: optN(x.mileage), fullTank: x.fullTank !== false })).filter(r => ids.has(r.vehicleId));
  out.reminders = arr('reminders').map(x => ({ id: req(x, 'id', 'number'), vehicleId: optN(x.vehicleId), title: req(x, 'title', 'string'), date: req(x, 'date', 'string'), notes: s(x.notes), done: !!x.done }))
    .filter(r => r.vehicleId == null || ids.has(r.vehicleId));
  out.nextId = 1 + Math.max(0, ...['vehicles', 'maintenance', 'fuel', 'reminders'].flatMap(k => out[k].map(x => x.id)));
  return out;
}

async function shareOrDownload(name, text, type) {
  const file = new File([text], name, { type });
  if (navigator.canShare?.({ files: [file] })) {
    try { await navigator.share({ files: [file], title: name }); return true; }
    catch (e) { if (e.name === 'AbortError') return false; }
  }
  const a = document.createElement('a'); a.href = URL.createObjectURL(file); a.download = name; document.body.append(a); a.click();
  setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 2000);
  return true;
}

function buildIcs() {
  const stamp = new Date().toISOString().replace(/[-:]/g, '').replace(/\.\d+/, '');
  const escI = s => String(s).replace(/[\\;,]/g, m => '\\' + m).replace(/\n/g, '\\n');
  const ev = dueItems().map(d => {
    const day = d.date.replace(/-/g, ''), next = addDaysIso(d.date, 1).replace(/-/g, '');
    const who = d.v ? `${d.v.name} (${d.v.plateNumber})` : '';
    const uid = `${d.type}-${d.v?.id ?? 0}-${d.r?.id ?? 0}-${day}@garajsaya`;
    const summ = `${d.title}${who ? ' — ' + who : ''}`;
    const alarm = n => `BEGIN:VALARM\r\nACTION:DISPLAY\r\nDESCRIPTION:${escI(summ)}\r\nTRIGGER:-P${n}D\r\nEND:VALARM`;
    return `BEGIN:VEVENT\r\nUID:${uid}\r\nDTSTAMP:${stamp}\r\nDTSTART;VALUE=DATE:${day}\r\nDTEND;VALUE=DATE:${next}\r\nSUMMARY:${escI(summ)}\r\nDESCRIPTION:${escI('Garaj Saya')}\r\n${alarm(7)}\r\n${alarm(1)}\r\nEND:VEVENT`;
  });
  return `BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Garaj Saya//EN\r\nCALSCALE:GREGORIAN\r\n${ev.join('\r\n')}\r\nEND:VCALENDAR\r\n`;
}
const addDaysIso = (s, n) => { const d = new Date(utc(s) + n * 864e5); return `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}-${pad(d.getUTCDate())}`; };

/* ============================== Events ============================== */
const coerce = (name, v) => ['vehicleId', 'vfilter'].includes(name) ? +v : v;

document.addEventListener('click', async e => {
  const el = e.target.closest('[data-a]'); if (!el) return;
  const a = el.dataset.a, v = el.dataset.v, id = +el.dataset.id;
  if (a !== 'tab' && el.tagName === 'A') e.preventDefault();
  switch (a) {
    case 'go': go(v); break;
    case 'tab': e.preventDefault(); ui.tab = 0; tab(v); break;
    case 'back': back(); break;
    case 'dtab': ui.tab = +v; render(); break;
    case 'year': ui.year += +v; render(); break;
    case 'chip':
      if (form) form[el.dataset.name] = coerce(el.dataset.name, v);
      else ui[el.dataset.name] = coerce(el.dataset.name, v);
      render(); break;
    case 'accent': form.accent = +v; render(); break;
    case 'switch': form[v] = !form[v]; render(); break;
    case 'clear': e.preventDefault(); form[v] = null; render(); break;
    case 'save':
      ({ vehicle: saveVehicle, maint: saveMaint, fuel: saveFuel, rem: saveReminder })[form._kind]();
      back(); break;
    case 'hide-install': settings.hideInstall = true; saveSettings(); render(); break;
    case 'lang': settings.lang = v; saveSettings(); render(); break;
    case 'toggle-rem': { const r = db.reminders.find(x => x.id === id); r.done = !r.done; save(); render(); break; }
    case 'del-vehicle': { const veh = db.vehicles.find(x => x.id === id);
      openDialog({ title: t('Padam kenderaan?', 'Delete vehicle?'), text: t(`Semua rekod servis, minyak dan peringatan untuk ${veh.name} akan turut dipadam.`, `All service, fuel and reminder records for ${veh.name} will also be deleted.`),
        okLabel: t('Padam', 'Delete'), danger: true, ok: () => { deleteVehicle(id); location.replace('#/vehicles'); } }); break; }
    case 'del-maint': case 'del-fuel': case 'del-rem': {
      const list = { 'del-maint': 'maintenance', 'del-fuel': 'fuel', 'del-rem': 'reminders' }[a], rid = form._id;
      openDialog({ title: t('Padam rekod ini?', 'Delete this record?'), text: t('Tindakan ini tidak boleh dibatalkan.', 'This cannot be undone.'), okLabel: t('Padam', 'Delete'), danger: true,
        ok: () => { db[list] = db[list].filter(x => x.id !== rid); save(); back(); } }); break; }
    case 'renew': {
      const veh = db.vehicles.find(x => x.id === id), key = v === 'ROAD_TAX' ? 'roadTaxExpiry' : 'insuranceExpiry', cur = veh[key];
      const base = cur && cur > today() ? cur : today();
      openDialog({ icon: 'autorenew', title: t(`Perbaharui ${lbl(DUE[v])}`, `Renew ${lbl(DUE[v])}`), okLabel: t('Simpan', 'Save'),
        html: `<p>${esc(t(`Tarikh luput semasa: ${fmtDate(cur)}`, `Current expiry date: ${fmtDate(cur)}`))}</p><div style="margin-top:12px"><label class="field date"><span class="i ico">calendar_month</span><input id="renew-date" type="date" value="${addYears(base, 1)}"><span class="l">${esc(t('Tarikh luput baharu', 'New expiry date'))}</span></label></div>`,
        ok: () => { const d = document.getElementById('renew-date').value; if (d) { veh[key] = d; save(); } } }); break; }
    case 'sync-connect': case 'sync-login': signIn(); break;
    case 'sync-now': syncNow(true); break;
    case 'sync-off': openDialog({ title: t('Putuskan sync?', 'Disconnect sync?'), okLabel: t('Putuskan', 'Disconnect'),
      text: t('Data dalam telefon ini kekal. Data di Google Drive tidak dipadam dan peranti lain masih boleh sync.', 'Data on this phone stays. Data in Google Drive is not deleted and your other devices can still sync.'),
      ok: signOut }); break;
    case 'dlg-cancel': closeDialog(); break;
    case 'dlg-ok': { const ok = dialog.ok; ok(); closeDialog(); render(); break; }
    case 'export': {
      const json = exportJson();
      if (await shareOrDownload(`garajsaya-sandaran-${today()}.json`, json, 'application/json')) {
        settings.lastBackup = today(); saveSettings(); render(); toast(t('Sandaran berjaya: ', 'Backup saved: ') + summary(db));
      } break; }
    case 'ics': await shareOrDownload('garajsaya-tarikh.ics', buildIcs(), 'text/calendar'); break;
  }
});

document.addEventListener('input', e => {
  const el = e.target;
  if (el.id === 'q') { ui.q = el.value; const pos = el.selectionStart; render(); const q = document.getElementById('q'); q.focus(); q.setSelectionRange(pos, pos); return; }
  const k = el.dataset.f; if (!k || !form) return;
  form[k] = el.value;
  // live bits that don't need a full re-render (keeps the keyboard open)
  if (k === 'name') document.getElementById('pv-name').textContent = el.value || t('Nama kenderaan', 'Vehicle name');
  if (k === 'plateNumber') { document.getElementById('pv-plate').textContent = el.value.toUpperCase() || 'ABC 1234'; }
  if (k === 'cost' || k === 'liters') { const l = num(form.liters), c = num(form.cost), p = document.getElementById('ppl'); if (p) p.textContent = l > 0 && c != null ? t(`Harga seliter: RM ${f2(c / l)}`, `Price per litre: RM ${f2(c / l)}`) : ''; }
  const btn = document.querySelector('[data-a="save"]');
  if (btn) btn.disabled = !({
    vehicle: () => form.name.trim() && form.plateNumber.trim(),
    maint: () => db.vehicles.some(v => v.id === +form.vehicleId) && form.date,
    fuel: () => db.vehicles.some(v => v.id === +form.vehicleId) && form.date && num(form.liters) > 0 && num(form.cost) != null,
    rem: () => form.title.trim() && form.date,
  })[form._kind]();
});
document.addEventListener('change', async e => {
  const el = e.target;
  if (el.type === 'date' && form && el.dataset.f) { form[el.dataset.f] = el.value || null; render(); }
  if (el.id === 'importfile' && el.files[0]) {
    const text = await el.files[0].text(); el.value = '';
    let next; try { next = parseBackup(text); } catch (msg) { toast(String(msg)); return; }
    openDialog({ icon: 'warning', iconColor: 'var(--critical)', title: t('Pulihkan data?', 'Restore data?'), okLabel: t('Pulihkan', 'Restore'), danger: true,
      text: t('Semua data sedia ada dalam app ini akan diganti dengan data daripada fail sandaran. Tindakan ini tidak boleh dibatalkan.', 'All existing data in this app will be replaced with the data from the backup file. This cannot be undone.'),
      ok: () => { const now = Date.now(); for (const k of KINDS) for (const r of next[k]) r.updatedAt = now; db = next; save(); toast(t('Data dipulihkan: ', 'Data restored: ') + summary(db)); } });
  }
});
addEventListener('hashchange', render);
addEventListener('storage', e => { if (e.key === KEY) { try { db = JSON.parse(e.newValue) || blank(); db.deletions ||= []; } catch {} snapshot(); render(); } });
document.addEventListener('visibilitychange', () => { if (!document.hidden) { if (!form) render(); scheduleSync(300); } });
addEventListener('online', () => scheduleSync(300));

handleRedirect();
render();
scheduleSync(300);
if ('serviceWorker' in navigator && location.protocol !== 'file:') navigator.serviceWorker.register('sw.js').catch(() => {});
}
