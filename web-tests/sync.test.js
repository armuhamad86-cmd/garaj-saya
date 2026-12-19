// Runs the shared sync vectors against docs/sync.js:  node web-tests/sync.test.js
const assert = require('assert');
const path = require('path');
const S = require('../docs/sync.js');
const V = require(path.join(__dirname, '../sync-tests/vectors.json'));
let n = 0;
for (const c of V.cases) {
  const got = S.compact(S.merge(c.local, c.remote), !!c.expectNames);
  assert.deepStrictEqual(got, c.expected, c.name); n++;
}
// merge must be idempotent and remote-repeatable
for (const c of V.cases) {
  const m = S.merge(c.local, c.remote);
  assert.deepStrictEqual(S.merge(m, m), m, 'idempotent: ' + c.name);
  assert.deepStrictEqual(S.merge(m, c.remote), m, 'stable: ' + c.name); n++;
}
// reconcileIds: both phones started from id 1 with different cars
let next = 1000;
const L = { vehicles: [{ id: 1, plateNumber: 'ABC 1', updatedAt: 5 }, { id: 2, plateNumber: 'SAME 9', updatedAt: 5 }],
  maintenance: [{ id: 1, vehicleId: 1, date: '2026-01-01', category: 'SERVICE', cost: 5, updatedAt: 5 }],
  fuel: [], reminders: [{ id: 1, vehicleId: null, title: 'x', date: '2026-02-02', updatedAt: 5 }], deletions: [] };
const R = { vehicles: [{ id: 1, plateNumber: 'XYZ 2', updatedAt: 9 }, { id: 2, plateNumber: 'same9', updatedAt: 9 }],
  maintenance: [{ id: 1, vehicleId: 1, date: '2026-03-03', category: 'TYRE', cost: 9, updatedAt: 9 }],
  fuel: [], reminders: [{ id: 1, vehicleId: null, title: 'x', date: '2026-02-02', updatedAt: 9 }], deletions: [] };
const fixed = S.reconcileIds(L, R, () => next++);
assert.deepStrictEqual(fixed.vehicles.map(v => v.id), [1000, 2]);
assert.strictEqual(fixed.maintenance[0].vehicleId, 1000);
assert.strictEqual(fixed.maintenance[0].id, 1001);
assert.strictEqual(fixed.reminders[0].id, 1);
const merged = S.merge(fixed, R);
assert.strictEqual(merged.vehicles.length, 3); assert.strictEqual(merged.maintenance.length, 2); n++;
// ids
for (let i = 0; i < 1000; i++) { const id = S.randomId(); assert(Number.isSafeInteger(id) && id > 0); } n++;
// OAuth redirect parsing
assert.strictEqual(S.parseRedirect('#/settings'), null);
const p = S.parseRedirect('#access_token=abc&token_type=Bearer&expires_in=3599&state=s1');
assert.deepStrictEqual([p.token, p.expiresIn, p.state], ['abc', 3599, 's1']);
assert.strictEqual(S.parseRedirect('#error=access_denied&state=s').error, 'access_denied'); n++;
// The Drive file written by the Android app (android SyncTest.twoPhonesStayInSync) is understood by the web app
const fs = require('fs'), af = path.join(__dirname, 'out/android-sync.json');
if (fs.existsSync(af)) {
  const a = JSON.parse(fs.readFileSync(af, 'utf8'));
  assert.strictEqual(a.app, 'GarajSaya'); assert.strictEqual(a.format, 2);
  assert.deepStrictEqual(a.vehicles.map(v => v.name), ['Myvi Ayah']);
  assert(a.fuel[0].mileage === 91000 && /^\d{4}-\d{2}-\d{2}$/.test(a.fuel[0].date) && a.fuel[0].vehicleId === a.vehicles[0].id);
  assert([...a.vehicles, ...a.maintenance, ...a.fuel, ...a.reminders].every(r => Number.isSafeInteger(r.id) && r.updatedAt >= 0) && a.fuel[0].updatedAt > 0);;
  const web = { vehicles: [], maintenance: [], fuel: [], reminders: [], deletions: [] };
  assert(S.same(S.merge(web, a), S.merge(a, a)) && a.deletions.some(d => d.kind === 'vehicles')); n++;
  console.log('  read Android sync file: ok');
} else console.log('  (skipped Android file check: run the Android SyncTest first)');
console.log(`sync.test.js: ${n} checks passed (${V.cases.length} shared vectors)`);
