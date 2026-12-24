'use strict';
/*
 * Nocturne, the texture pack that comes with Flower, and the skies of every other pack.
 *
 * New players get Nocturne turned on. Everyone else gets it in their list, off, unless an older Nocturne is on: that
 * moves up to this one. It's put there once per version, so a pack someone deletes stays deleted.
 *
 * To ship a newer one: replace the zip in resources/packs and change FILE and VERSION.
 */
const fs = require('fs');
const path = require('path');
const yauzl = require('yauzl');
const { app } = require('electron');

const FILE = 'Nocturne_PvP_v9.1.zip', VERSION = '9.1';
/** Any Nocturne, however its file is named: "Nocturne PvP v8.0.zip" as well as "Nocturne_PvP_v9.1.zip". */
const ANY = /^nocturne[ _-]*pvp[ _-]*v(\d+(?:\.\d+)*)\.zip$/i;
const versionOf = (f) => { const m = ANY.exec(f); return m ? m[1] : null; };
const older = (a, b) => { const x = a.split('.').map(Number), y = b.split('.').map(Number); for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) < (y[i] || 0); return false; };

function bundled() {
  return [path.join(process.resourcesPath || '', 'packs', FILE), path.join(app.getAppPath(), 'resources', 'packs', FILE)].find((f) => fs.existsSync(f)) || null;
}
const files = (dir) => { try { return fs.readdirSync(path.join(dir, 'resourcepacks')); } catch { return []; } };
/** The file name this version has here. Someone who got it from the website may have it under another one. */
const present = (dir) => files(dir).find((f) => versionOf(f) === VERSION) || null;

/** The packs that are on, lowest first, as Minecraft saves them. null when it hasn't saved any yet. */
function enabled(dir) {
  let text = '';
  try { text = fs.readFileSync(path.join(dir, 'options.txt'), 'utf8'); } catch { return null; }
  const m = /^resourcePacks:(.*)$/m.exec(text);
  if (!m) return null;
  try { const a = JSON.parse(m[1]); return Array.isArray(a) ? a.map(String) : []; } catch { return []; }
}
const write = (dir, list) => require('./presets').writeOptions(dir, { resourcePacks: JSON.stringify(list) });

const isOn = (dir) => { const f = present(dir); return !!f && (enabled(dir) || []).includes('file/' + f); };

function copyIn(dir) {
  const from = bundled();
  if (!from) return null;
  fs.mkdirSync(path.join(dir, 'resourcepacks'), { recursive: true });
  const to = path.join(dir, 'resourcepacks', FILE), part = to + '.part';
  fs.copyFileSync(from, part); fs.renameSync(part, to); // never half a pack
  return FILE;
}

/** Turns Nocturne on or off for one setup. Turning it on brings the file back if it was deleted. */
function set(dir, on) {
  const file = present(dir) || (on ? copyIn(dir) : null);
  if (on && !file) throw new Error("Nocturne didn't come with this copy of Flower. Reinstall Flower to get it back.");
  const rest = (enabled(dir) || ['vanilla']).filter((p) => !(p.startsWith('file/') && ANY.test(p.slice(5))));
  write(dir, on ? [...rest, 'file/' + file] : rest);
  return isOn(dir);
}

/**
 * Puts this version in place, once. dirs[0] is the first setup; all of them share one folder of packs.
 * Returns 'on' (new player), 'updated' (an older Nocturne was on), 'added' or null (nothing to do).
 */
function place(dirs, had) {
  if (had === VERSION || !bundled()) return null;
  if (!present(dirs[0])) copyIn(dirs[0]);
  const file = present(dirs[0]);
  let what = 'added';
  dirs.forEach((dir, i) => {
    const on = enabled(dir);
    if (on === null) { if (i === 0) { set(dir, true); what = 'on'; } return; }
    const next = on.map((p) => { const v = p.startsWith('file/') ? versionOf(p.slice(5)) : null; return v && older(v, VERSION) ? 'file/' + file : p; });
    if (next.join('\n') !== on.join('\n')) { write(dir, [...new Set(next)]); if (what === 'added') what = 'updated'; }
  });
  return what;
}

/* ---------------------------------------------------------------- skies */
const SKY = /(^|\/)(optifine|mcpatcher)\/sky\/world-?\d+\/[^/]+\.properties$/i;
const seen = new Map();
function zipHasSky(file) {
  return new Promise((resolve) => {
    yauzl.open(file, { lazyEntries: true, autoClose: true, validateEntrySize: false }, (err, zip) => {
      if (err) return resolve(false);
      const end = (v) => { try { zip.close(); } catch { /* closed */ } resolve(v); };
      zip.on('entry', (e) => (SKY.test(e.fileName) ? end(true) : zip.readEntry()));
      zip.on('end', () => resolve(false)); zip.on('error', () => resolve(false));
      zip.readEntry();
    });
  });
}
function folderHasSky(d) {
  for (const root of ['', ...(() => { try { return fs.readdirSync(d); } catch { return []; } })()]) for (const kind of ['optifine', 'mcpatcher']) {
    const sky = path.join(d, root, 'assets', 'minecraft', kind, 'sky');
    try { if (fs.readdirSync(sky).some((w) => /^world/.test(w))) return true; } catch { /* none */ }
  }
  return false;
}
/** True when any pack in the folder, on or not, has a sky that needs a mod to show. Packs can be switched in game. */
async function needSky(dir) {
  for (const f of files(dir)) {
    const p = path.join(dir, 'resourcepacks', f);
    let st; try { st = fs.statSync(p); } catch { continue; }
    if (st.isDirectory()) { if (folderHasSky(p)) return true; continue; }
    if (!/\.zip$/i.test(f)) continue;
    const key = `${p}|${st.size}|${st.mtimeMs}`;
    if (!seen.has(key)) seen.set(key, await zipHasSky(p));
    if (seen.get(key)) return true;
  }
  return false;
}

module.exports = { FILE, VERSION, bundled, present, enabled, isOn, set, place, needSky };
