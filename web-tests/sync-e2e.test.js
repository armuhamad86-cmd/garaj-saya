// Two "phones" syncing through a fake Google Drive:  node web-tests/sync-e2e.test.js
// Google sign-in and the Drive REST API are replaced by in-memory fakes (page.route), so this runs offline.
// Real sign-in can only be checked on a device once the Google Cloud OAuth clients exist.
const { chromium, devices } = require('playwright');
const http = require('http'), fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '../docs'), OUT = path.join(__dirname, 'out');
fs.mkdirSync(OUT, { recursive: true });
const types = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.woff2': 'font/woff2', '.webmanifest': 'application/manifest+json' };
const server = http.createServer((req, res) => {
  const f = path.join(ROOT, decodeURIComponent(req.url.split('?')[0]).replace(/\/$/, '/index.html'));
  fs.readFile(f, (err, data) => { if (err) { res.writeHead(404); return res.end(); } res.writeHead(200, { 'Content-Type': types[path.extname(f)] || 'application/octet-stream' }); res.end(data); });
}).listen(8766);
const BASE = 'http://localhost:8766/';
const assert = (cond, msg) => { if (!cond) throw new Error('FAILED: ' + msg); console.log('  ok', msg); };

/* ---------- fake Google ---------- */
const drive = { files: new Map(), uploads: 0, fail401: false, tokens: new Set() };
let tokenN = 0;
async function fakeGoogle(ctx, email) {
  await ctx.route('**/config.js', r => r.fulfill({ contentType: 'text/javascript', body: "window.GARAJ_CONFIG={googleClientId:'test-client.apps.googleusercontent.com'};" }));
  await ctx.route('https://accounts.google.com/**', r => {
    const u = new URL(r.request().url());
    if (u.searchParams.get('scope') !== 'https://www.googleapis.com/auth/drive.appdata' || u.searchParams.get('response_type') !== 'token') return r.fulfill({ status: 400, body: 'bad request' });
    const tok = 'tok' + (++tokenN); drive.tokens.add(tok);
    r.fulfill({ status: 302, headers: { location: `${u.searchParams.get('redirect_uri')}#access_token=${tok}&token_type=Bearer&expires_in=3599&state=${u.searchParams.get('state')}&scope=x` } });
  });
  await ctx.route('https://oauth2.googleapis.com/**', r => r.fulfill({ status: 200, body: '{}' }));
  await ctx.route('https://www.googleapis.com/**', async r => {
    const req = r.request(), u = new URL(req.url()), auth = req.headers()['authorization'] || '';
    const json = (o, status = 200) => r.fulfill({ status, contentType: 'application/json', headers: { 'access-control-allow-origin': '*' }, body: JSON.stringify(o) });
    if (drive.fail401 || !drive.tokens.has(auth.replace('Bearer ', ''))) return json({ error: { code: 401 } }, 401);
    if (u.pathname === '/drive/v3/about') return json({ user: { emailAddress: email } });
    if (u.pathname === '/drive/v3/files' && req.method() === 'GET') {
      if (u.searchParams.get('spaces') !== 'appDataFolder') return json({ error: 'space' }, 400);
      return json({ files: [...drive.files.keys()].map(id => ({ id })) });
    }
    let m;
    if ((m = u.pathname.match(/^\/drive\/v3\/files\/(\w+)$/)) && u.searchParams.get('alt') === 'media')
      return drive.files.has(m[1]) ? r.fulfill({ status: 200, contentType: 'application/json', body: drive.files.get(m[1]) }) : json({}, 404);
    if (u.pathname === '/upload/drive/v3/files' && req.method() === 'POST') {
      const body = req.postData(), meta = JSON.parse(body.split('\r\n\r\n')[1].split('\r\n')[0]);
      if (meta.parents[0] !== 'appDataFolder' || meta.name !== 'garajsaya-sync.json') return json({ error: 'meta' }, 400);
      const content = body.split('\r\n\r\n')[2].replace(/\r\n--[^\r\n]*--$/, '');
      JSON.parse(content); drive.files.set('f1', content); drive.uploads++; return json({ id: 'f1' });
    }
    if ((m = u.pathname.match(/^\/upload\/drive\/v3\/files\/(\w+)$/)) && req.method() === 'PATCH') {
      JSON.parse(req.postData()); drive.files.set(m[1], req.postData()); drive.uploads++; return json({ id: m[1] });
    }
    json({ error: 'unhandled ' + req.method() + ' ' + u.pathname }, 500);
  });
}
const remote = () => JSON.parse(drive.files.get('f1'));

(async () => {
  const browser = await chromium.launch();
  const phone = async (name, email, seed) => {
    const ctx = await browser.newContext({ ...devices['iPhone 14'], locale: 'ms-MY', serviceWorkers: 'block' });
    await fakeGoogle(ctx, email);
    if (seed) await ctx.addInitScript(s => { if (!localStorage.getItem('garajsaya.data.v1')) localStorage.setItem('garajsaya.data.v1', s); }, JSON.stringify(seed));
    const page = await ctx.newPage(); page.errors = [];
    page.on('pageerror', e => page.errors.push(e.message));
    page.on('console', m => m.type() === 'error' && !/401|Failed to load resource/.test(m.text()) && page.errors.push(m.text()));
    page.data = () => page.evaluate(() => JSON.parse(localStorage.getItem('garajsaya.data.v1')));
    page.settings = () => page.evaluate(() => JSON.parse(localStorage.getItem('garajsaya.settings.v1')));
    page.names = async () => (await page.data()).vehicles.map(v => v.name).sort().join(',');
    page.idle = () => page.waitForFunction(() => !document.querySelector('#sync-status')?.textContent.includes('…'), null, { timeout: 5000 });
    return page;
  };
  const v = (id, name, plate) => ({ id, name, plateNumber: plate, brand: '', model: '', year: null, type: 'CAR', color: '', mileage: 1000, roadTaxExpiry: '2027-03-01',
    insuranceExpiry: null, insuranceCompany: '', nextServiceDate: null, nextServiceMileage: null, notes: '', accent: 0 });
  // Both phones were used before sync existed (v1.2 data: small counting ids, no timestamps), and the ids collide.
  const A = await phone('A', 'saya@gmail.com', { vehicles: [v(1, 'Myvi', 'ABC 1234')], nextId: 3,
    maintenance: [{ id: 2, vehicleId: 1, date: '2026-11-01', category: 'SERVICE', title: 'Servis', mileage: 1000, cost: 180, workshop: '', notes: '' }], fuel: [], reminders: [] });
  const B = await phone('B', 'saya@gmail.com', { vehicles: [v(1, 'Axia', 'XYZ 9')], nextId: 3, maintenance: [],
    fuel: [{ id: 2, vehicleId: 1, date: '2026-12-01', liters: 30, cost: 60, mileage: 2000, fullTank: true }], reminders: [] });

  // 1. Phone A connects: Google sign-in redirect comes back to Settings and the first sync uploads its data
  await A.goto(BASE + '#/settings'); await A.waitForSelector('[data-a="sync-connect"]');
  assert((await A.locator('#app').innerText()).includes('Sync Antara Peranti'), 'settings shows the sync card');
  await A.click('[data-a="sync-connect"]');
  await A.waitForSelector('#sync-email'); await A.idle();
  assert(A.url().endsWith('#/settings') && !A.url().includes('access_token'), 'returns to Settings, token removed from the address bar');
  assert((await A.locator('#sync-email').innerText()) === 'saya@gmail.com', 'shows the Google account');
  await A.waitForFunction(() => JSON.parse(localStorage.getItem('garajsaya.settings.v1')).sync?.last);
  assert(remote().vehicles.map(x => x.name).join() === 'Myvi' && remote().maintenance.length === 1 && remote().format === 2, 'first sync uploads phone A data');
  await A.screenshot({ path: `${OUT}/sync_01_connected.png` });

  // 2. Phone B connects: same id 1 but a different car -> B's car gets a new id, nothing overwritten
  await B.goto(BASE + '#/settings'); await B.click('[data-a="sync-connect"]');
  await B.waitForFunction(() => JSON.parse(localStorage.getItem('garajsaya.settings.v1')).sync?.last);
  assert(await B.names() === 'Axia,Myvi', 'phone B now has both cars');
  const bd = await B.data(), axia = bd.vehicles.find(x => x.name === 'Axia');
  assert(axia.id !== 1 && bd.fuel[0].vehicleId === axia.id, 'colliding id re-numbered and its fuel record follows');
  assert(bd.maintenance.length === 1 && bd.fuel.length === 1, 'records from both phones kept');

  // 3. Phone A syncs (as when the app is opened again)
  await A.click('[data-a="sync-now"]'); await A.locator('.toast', { hasText: 'Sync selesai' }).waitFor();
  assert(await A.names() === 'Axia,Myvi', 'phone A receives the car added on phone B');

  // 4. Edit on B is pushed automatically (no button) and wins on A
  const myvi = bd.vehicles.find(x => x.name === 'Myvi').id;
  await B.goto(BASE + `#/edit-vehicle/${myvi}`); await B.waitForSelector('input[data-f="name"]');
  await B.fill('input[data-f="name"]', 'Myvi Ayah'); await B.click('[data-a="save"]');
  await B.waitForFunction(() => false, null, { timeout: 3500 }).catch(() => {});
  assert(remote().vehicles.some(x => x.name === 'Myvi Ayah'), 'edit uploaded automatically a few seconds after saving');
  await A.click('[data-a="sync-now"]'); await A.locator('.toast', { hasText: 'Sync selesai' }).waitFor();
  assert(await A.names() === 'Axia,Myvi Ayah', 'phone A shows the edit from B');

  // 5. Delete on A removes the car and its records on B
  await A.goto(BASE + `#/vehicle/${axia.id}`); await A.click('[data-a="del-vehicle"]'); await A.click('[data-a="dlg-ok"]');
  await A.waitForFunction(() => false, null, { timeout: 3500 }).catch(() => {});
  assert(remote().vehicles.length === 1 && remote().fuel.length === 0 && remote().deletions.some(d => d.kind === 'vehicles' && d.id === axia.id), 'deletion uploaded with a tombstone');
  await B.goto(BASE + '#/settings'); await B.click('[data-a="sync-now"]'); await B.locator('.toast', { hasText: 'Sync selesai' }).waitFor();
  assert(await B.names() === 'Myvi Ayah' && (await B.data()).fuel.length === 0, 'phone B drops the deleted car and its fuel record');

  // 6. Offline edits on both phones to different records both survive
  await A.evaluate(() => {}); // A adds a reminder, B adds a fuel record, then both sync
  await A.goto(BASE + '#/edit-rem/0/0'); await A.fill('input[data-f="title"]', 'Tukar tayar'); await A.click('[data-a="save"]');
  await B.goto(BASE + `#/edit-fuel/${myvi}/0`); await B.fill('input[data-f="cost"]', '50'); await B.fill('input[data-f="liters"]', '25'); await B.click('[data-a="save"]');
  await A.waitForFunction(() => false, null, { timeout: 3500 }).catch(() => {});
  await A.goto(BASE + '#/settings'); await A.click('[data-a="sync-now"]'); await A.locator('.toast', { hasText: 'Sync selesai' }).waitFor();
  const ad = await A.data();
  assert(ad.reminders.some(r => r.title === 'Tukar tayar') && ad.fuel.length === 1, 'changes made on both phones are combined');
  assert(remote().reminders.length === 1 && remote().fuel.length === 1, 'Drive holds the combined data');

  // 7. Token expired (after ~1 hour): dashboard asks to sign in again, one tap renews and syncs
  await A.evaluate(() => { const s = JSON.parse(localStorage.getItem('garajsaya.settings.v1')); s.sync.exp = 0; localStorage.setItem('garajsaya.settings.v1', JSON.stringify(s)); });
  await A.goto(BASE + '#/'); await A.reload(); await A.waitForSelector('[data-a="sync-login"]');
  assert((await A.locator('#app').innerText()).includes('Sync Google Drive dijeda'), 'dashboard shows "sign in again" card');
  await A.screenshot({ path: `${OUT}/sync_02_relogin.png` });
  const before = drive.uploads;
  await A.click('[data-a="sync-login"]'); await A.waitForSelector('.hero');
  await A.waitForFunction(() => JSON.parse(localStorage.getItem('garajsaya.settings.v1')).sync.exp > Date.now());
  assert(!(await A.locator('[data-a="sync-login"]').count()) && A.url().endsWith('#/'), 'signed in again, back on the dashboard');

  // 8. Token revoked on Google's side -> sync stops and asks to sign in (no crash, data kept)
  drive.fail401 = true;
  await A.goto(BASE + '#/settings'); await A.click('[data-a="sync-now"]').catch(() => {});
  await A.waitForURL(/#\/settings/); drive.fail401 = false;
  await A.waitForSelector('#sync-email');
  assert((await A.data()).vehicles.length === 1, 'data kept after an auth failure');

  // 9. Disconnect
  await A.goto(BASE + '#/settings'); await A.waitForSelector('[data-a="sync-off"]');
  await A.screenshot({ path: `${OUT}/sync_03_settings.png` });
  await A.click('[data-a="sync-off"]'); await A.click('[data-a="dlg-ok"]');
  await A.waitForSelector('[data-a="sync-connect"]');
  assert(!(await A.settings()).sync && (await A.data()).vehicles.length === 1, 'disconnect forgets the account and keeps the data');

  fs.writeFileSync(`${OUT}/web-sync.json`, drive.files.get('f1'));
  assert(!A.errors.length && !B.errors.length, 'no JS errors ' + A.errors.concat(B.errors).join(' | '));
  console.log('ALL PASSED (' + drive.uploads + ' uploads; before re-login ' + before + ')');
  await browser.close(); server.close();
})().catch(e => { console.error(e); process.exit(1); });
