// End-to-end check of the iPhone web app: node web-tests/e2e.test.js android/app/build/android-backup.json
// (generate the Android backup first: cd android && gradle testDebugUnitTest)
// Serves this folder, emulates an iPhone, imports an Android backup, uses every screen, exports a backup.
const { chromium, devices } = require('playwright');
const http = require('http'), fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '../docs'), OUT = path.join(__dirname, 'out'), ANDROID = process.argv[2];
const types = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.woff2': 'font/woff2', '.webmanifest': 'application/manifest+json' };
const server = http.createServer((req, res) => {
  const f = path.join(ROOT, decodeURIComponent(req.url.split('?')[0]).replace(/\/$/, '/index.html'));
  fs.readFile(f, (err, data) => { if (err) { res.writeHead(404); return res.end(); } res.writeHead(200, { 'Content-Type': types[path.extname(f)] || 'application/octet-stream' }); res.end(data); });
}).listen(8765);

let step = 0;
const assert = (cond, msg) => { if (!cond) throw new Error('FAILED: ' + msg); console.log('  ok', msg); };

(async () => {
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ ...devices['iPhone 14'], acceptDownloads: true, locale: 'ms-MY' });
  const page = await ctx.newPage();
  const errors = []; page.on('pageerror', e => errors.push(e.message)); page.on('console', m => m.type() === 'error' && errors.push(m.text()));
  const shot = async name => { await page.waitForTimeout(250); await page.screenshot({ path: `${OUT}/${String(++step).padStart(2, '0')}_${name}.png` }); };
  const tap = sel => page.locator(sel).first().click();
  const text = () => page.locator('#app').innerText();

  await page.goto('http://localhost:8765/');
  await page.waitForSelector('h1');
  await page.evaluate(() => document.fonts.ready);
  assert((await text()).includes('Belum ada kenderaan'), 'empty state shown on first launch');
  await shot('kosong');

  // Import the Android backup
  await tap('[data-a="go"][data-v="#/settings"]');
  await page.setInputFiles('#importfile', ANDROID);
  await page.waitForSelector('.dialog');
  assert((await page.locator('.dialog').innerText()).includes('Pulihkan data?'), 'restore asks for confirmation');
  await tap('[data-a="dlg-ok"]');
  await page.locator('.toast', { hasText: '3 kenderaan, 5 rekod servis, 3 rekod minyak, 1 peringatan' }).waitFor({ timeout: 3000 });
  assert(true, 'Android backup imported: 3 vehicles, 5 service, 3 fuel, 1 reminder');
  await shot('tetapan');

  // Bad file is rejected and leaves data untouched
  fs.writeFileSync(`${OUT}/bad.json`, '{"app":"Lain"}');
  await page.setInputFiles('#importfile', `${OUT}/bad.json`);
  await page.locator('.toast', { hasText: 'bukan sandaran Garaj Saya' }).waitFor({ timeout: 3000 });
  assert((await page.locator('.hero, .card').count()) >= 0 && (await page.evaluate(() => JSON.parse(localStorage.getItem('garajsaya.data.v1')).vehicles.length)) === 3, 'foreign file rejected, data untouched');

  await page.goBack();
  await page.waitForSelector('.hero');
  const home = await text();
  assert(home.includes('Perlu Perhatian') && home.includes('Tamat 3 hari lalu') && home.includes('12 hari lagi'), 'dashboard shows due items with status');
  assert(home.includes('Pemeriksaan Puspakom'), 'reminder appears in Needs Attention');
  await shot('utama');

  await tap('a[data-v="#/vehicles"]'); await page.waitForSelector('.vcard');
  assert((await page.locator('.vcard').count()) === 3, 'three vehicle cards');
  await shot('kenderaan');

  await page.locator('.vcard', { hasText: 'Myvi Saya' }).click(); await page.waitForSelector('.dhero');
  const det = await text();
  assert(det.includes('1,790 km lagi') && det.includes('12.5 km/L'), 'detail: km to service and fuel efficiency match Android');
  await shot('butiran');

  // Renew road tax
  await page.locator('[data-a="renew"][data-v="ROAD_TAX"]').click();
  await page.waitForSelector('#renew-date');
  const proposed = await page.inputValue('#renew-date');
  await tap('[data-a="dlg-ok"]');
  await page.waitForSelector('.dialog', { state: 'detached' });
  // Myvi's road tax expires today + 12 days (Android sample data); renewing proposes one year after that
  const rtx = new Date(); rtx.setDate(rtx.getDate() + 12); rtx.setFullYear(rtx.getFullYear() + 1);
  const want = `${rtx.getFullYear()}-${String(rtx.getMonth() + 1).padStart(2, "0")}-${String(rtx.getDate()).padStart(2, "0")}`;
  const shown = new Intl.DateTimeFormat('ms-MY', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' }).format(Date.parse(want));
  assert((await page.locator('.tile').first().innerText()).includes(shown), 'renewed road tax date saved and shown: ' + shown);
  assert(proposed === want, 'renew proposes +1 year from current expiry: ' + proposed);

  await tap('[data-a="dtab"][data-v="1"]'); assert((await text()).includes('RM 2.05/L'), 'fuel tab shows price per litre');
  await tap('[data-a="dtab"][data-v="0"]');
  await page.goBack(); await page.waitForSelector('.vcard');

  // Add a new vehicle through the form
  await tap('[data-a="go"][data-v="#/edit-vehicle/0"]');
  await page.waitForSelector('[data-f="name"]');
  assert(await page.locator('[data-a="save"]').isDisabled(), 'save disabled until name & plate filled');
  await page.fill('[data-f="name"]', 'Axia Baru');
  await page.fill('[data-f="plateNumber"]', 'bkk 5566');
  assert((await page.locator('#pv-plate').innerText()) === 'BKK 5566', 'live preview uppercases plate');
  await tap('[data-a="chip"][data-name="type"][data-v="SUV"]');
  await tap('[data-a="accent"][data-v="5"]');
  assert((await page.inputValue('[data-f="name"]')) === 'Axia Baru', 'typed text survives re-render');
  await page.fill('[data-f="mileage"]', '1200');
  const nextYear = new Date(); nextYear.setFullYear(nextYear.getFullYear() + 1);
  const iso = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  await page.fill('[data-f="roadTaxExpiry"]', iso(nextYear)); await page.dispatchEvent('[data-f="roadTaxExpiry"]', 'change');
  await shot('tambah_kenderaan');
  await tap('[data-a="save"]');
  await page.waitForSelector('.vcard');
  assert((await text()).includes('Axia Baru') && (await text()).includes('4 kenderaan berdaftar'), 'new vehicle saved');

  // Service record with next service + mileage bump
  await page.locator('.vcard', { hasText: 'Axia Baru' }).click(); await page.waitForSelector('.dhero');
  await tap('.fab');
  await page.waitForSelector('[data-f="title"]');
  await page.fill('[data-f="title"]', 'Servis pertama');
  await page.fill('[data-f="mileage"]', '1500');
  await page.fill('[data-f="cost"]', '120.50');
  await shot('rekod_servis');
  await tap('[data-a="save"]');
  await page.waitForSelector('.dhero');
  const d2 = await text();
  assert(d2.includes('1,500 km') && d2.includes('Servis pertama') && d2.includes('RM 120.50'), 'record saved and odometer bumped to 1,500 km');
  assert(d2.includes('11,200 km'), 'next service set to odometer + 10,000 km (from vehicle reading at form open)');
  await page.goBack(); await page.waitForSelector('.vcard');

  await tap('a[data-v="#/records"]'); await page.waitForSelector('#q');
  await page.fill('#q', 'tayar');
  assert((await page.locator('#rlist .card').count()) === 1, 'search finds the tyre record');
  assert(await page.evaluate(() => document.activeElement.id === 'q'), 'search keeps keyboard focus while typing');
  await page.fill('#q', '');
  await tap('[data-a="chip"][data-name="kind"][data-v="fuel"]');
  assert((await page.locator('#rlist .card').count()) === 3, 'fuel filter shows 3 fill-ups');
  await tap('[data-a="chip"][data-name="kind"][data-v="all"]');
  await shot('rekod');

  await tap('a[data-v="#/stats"]'); await page.waitForSelector('.bars');
  assert((await text()).includes('Mengikut Kategori'), 'stats by category');
  await shot('statistik');

  // Switch to English
  await page.goto('http://localhost:8765/#/settings'); await page.waitForSelector('[data-a="lang"]');
  await tap('[data-a="lang"][data-v="en"]');
  assert((await page.locator('.topbar .title').innerText()) === 'Settings', 'language switches instantly');
  await shot('settings_en');
  await page.goto('http://localhost:8765/#/'); await page.waitForSelector('.hero');
  assert((await text()).includes('Needs Attention') && (await text()).includes('Spending this month'), 'dashboard in English');
  await shot('home_en');
  const myviId = await page.evaluate(() => JSON.parse(localStorage.getItem('garajsaya.data.v1')).vehicles.find(v => v.name === 'Myvi Saya').id);
  await page.goto('http://localhost:8765/#/vehicle/' + myviId); await page.waitForSelector('.dhero');
  assert((await text()).includes('Next Service') && (await text()).includes('1,790 km to go'), 'detail in English');
  await shot('detail_en');

  // Export backup (download fallback in this browser) -> must be importable by Android
  await page.goto('http://localhost:8765/#/settings'); await page.waitForSelector('[data-a="export"]');
  const [dl] = await Promise.all([page.waitForEvent('download'), tap('[data-a="export"]')]);
  await dl.saveAs(`${OUT}/web-export.json`);
  const exp = JSON.parse(fs.readFileSync(`${OUT}/web-export.json`, 'utf8'));
  assert(exp.app === 'GarajSaya' && exp.vehicles.length === 4 && exp.maintenance.length === 6, 'export contains all data');
  assert(Object.keys(exp.vehicles[0]).length === 16 && 'nextServiceMileage' in exp.vehicles[0], 'export uses the Android field set');
  assert((await text()).includes('Today'), 'last backup date updated');

  const [ics] = await Promise.all([page.waitForEvent('download'), tap('[data-a="ics"]')]);
  await ics.saveAs(`${OUT}/dates.ics`);
  const cal = fs.readFileSync(`${OUT}/dates.ics`, 'utf8');
  assert(cal.startsWith('BEGIN:VCALENDAR') && (cal.match(/BEGIN:VEVENT/g) || []).length >= 8 && cal.includes('TRIGGER:-P7D'), 'calendar file has events with 7-day alerts');

  // Data persists across reloads
  await page.reload(); await page.goto('http://localhost:8765/#/vehicles'); await page.waitForSelector('.vcard');
  assert((await page.locator('.vcard').count()) === 4, 'data persists after reload');

  // Offline: service worker serves the app with the network gone
  await page.goto('http://localhost:8765/'); await page.waitForTimeout(800);
  await page.evaluate(() => navigator.serviceWorker.ready);
  await page.reload(); await page.waitForTimeout(500);
  await ctx.setOffline(true);
  await page.reload(); await page.waitForSelector('.hero', { timeout: 5000 });
  assert(true, 'app loads offline');
  await ctx.setOffline(false);

  // Dark mode
  await page.emulateMedia({ colorScheme: 'dark' }); await page.goto('http://localhost:8765/#/'); await page.waitForSelector('.hero');
  await shot('dark');

  assert(errors.length === 0, 'no JS errors: ' + errors.join(' | '));
  await browser.close(); server.close();
  console.log('ALL PASSED');
})().catch(async e => { console.error(e.message); process.exit(1); });
