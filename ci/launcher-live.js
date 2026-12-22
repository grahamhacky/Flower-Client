'use strict';
/* CI: runs the launcher's own mod sync and modpack installer against the real Modrinth, outside Electron. */
const Module = require('module'), path = require('path'), fs = require('fs'), os = require('os');
const load = Module._load;
Module._load = function (r, ...a) { return r === 'electron' ? { app: { getPath: () => os.tmpdir(), getAppPath: () => path.join(__dirname, '..', 'launcher') }, safeStorage: {} } : load.call(this, r, ...a); };
const L = path.join(__dirname, '..', 'launcher', 'src');
const mods = require(path.join(L, 'mods')), store = require(path.join(L, 'store')), pack = require(path.join(L, 'modpack')), modrinth = require(path.join(L, 'modrinth')), compat = require(path.join(L, 'compat')), ping = require(path.join(L, 'ping'));
let fails = 0;
const ok = (n, c) => { if (!c) fails++; console.log(`[live] ${c ? 'PASS' : 'FAIL'} ${n}`); };
(async () => {
  const run = path.join(__dirname, '..', 'mod', 'run');
  const w = await mods.syncMods(run, '1.21.11', store.DEFAULTS.performanceMods, () => {});
  const jars = fs.readdirSync(path.join(run, 'mods')).filter((f) => f.endsWith('.jar'));
  console.log('[live] jars', jars.join(', ')); w.filter((x) => !/^Flower isn't/.test(x)).forEach((x) => console.log('[live] note', x));
  ok('Sodium, Lithium and Fabric API have 1.21.11 builds', ['sodium', 'lithium', 'fabric-api'].every((n) => jars.some((j) => j.toLowerCase().includes(n))));
  ok('More Culling is not installed', !jars.some((j) => /moreculling/i.test(j)));
  ok('nothing was parked', !(w.parked || []).length);
  const t = Date.now(); await mods.perfStatus(run, '1.21.11', store.DEFAULTS.performanceMods); ok(`second mod check took ${Date.now() - t} ms`, Date.now() - t < 1500);
  const hits = (await modrinth.search(run, '1.21.11', { type: 'modpack', sort: 'downloads', limit: 5 })).hits;
  ok('modpacks for 1.21.11: ' + hits.map((h) => h.title).join(', '), hits.length > 0);
  const p = await pack.fetchPack(hits[0].id, () => {}), dir = fs.mkdtempSync(path.join(os.tmpdir(), 'pack-'));
  const n = await pack.unpack(p.file, dir, () => {}), bad = await compat.enforce(path.join(dir, 'mods'), []);
  ok(`installed ${p.title} ${p.version}: ${n} files`, n > 0 && fs.existsSync(path.join(dir, 'mods')));
  ok('none of its mods were set aside ' + JSON.stringify(bad), !bad.length);
  const list = JSON.parse(fs.readFileSync(path.join(dir, 'mods', '.flower-modrinth.json'))); ok('its mods are listed by name: ' + Object.values(list).slice(0, 4).map((x) => x.title).join(', '), Object.keys(list).length > 0);
  try { const r = await ping.ping('mc.hypixel.net'); ok(`real server ping: ${r.online} online, ${r.ms} ms`, r.online > 0); } catch (e) { console.log('[live] ping note', e.message); }
  console.log('[live] DONE fails=' + fails); process.exit(fails ? 1 : 0);
})().catch((e) => { console.log('[live] FAIL', e.stack); process.exit(1); });
