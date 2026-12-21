'use strict';
/* The screenshot gallery. Places come from a small log the Flower mod keeps on this PC of when you joined what. */
const fs = require('fs');
const path = require('path');
const instances = require('./instances');

const folder = (s) => path.join(instances.main(s), 'screenshots');
const NAME = /^[^\\/:*?"<>|\0]+\.png$/i;
function file(s, name) { if (!NAME.test(String(name)) || String(name).includes('..')) throw new Error('No such screenshot.'); return path.join(folder(s), name); }

function places(s) {
  const out = [];
  for (const p of instances.profiles(s)) {
    let t = '';
    try { t = fs.readFileSync(path.join(instances.dir(s, p.id), 'config', 'flowerclient', 'places.jsonl'), 'utf8'); } catch { continue; }
    for (const l of t.split('\n')) { try { const o = JSON.parse(l); if (typeof o.t === 'number') out.push({ t: o.t, place: String(o.place || '') }); } catch { /* half a line */ } }
  }
  return out.sort((a, b) => a.t - b.t);
}

function placeAt(log, t) {
  let lo = 0, hi = log.length;
  while (lo < hi) { const m = (lo + hi) >> 1; if (log[m].t <= t) lo = m + 1; else hi = m; }
  return lo ? log[lo - 1].place || 'Menus' : 'Earlier';
}

function list(s) {
  let names = [];
  try { names = fs.readdirSync(folder(s)).filter((n) => NAME.test(n)); } catch { return []; }
  const log = places(s);
  const out = [];
  for (const name of names) { try { const st = fs.statSync(path.join(folder(s), name)); if (st.isFile()) out.push({ name, t: st.mtimeMs, place: placeAt(log, st.mtimeMs) }); } catch { /* gone */ } }
  return out.sort((a, b) => b.t - a.t);
}

module.exports = { list, file, folder, placeAt };
