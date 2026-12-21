'use strict';
/*
 * Flower 2.0 instances: every Minecraft version gets its own folder with its own mods,
 * worlds, settings and resource packs, so switching versions can never mix them up.
 *
 *   <gameDir>/                    shared downloads: versions/, libraries/, assets/, runtime/
 *   <gameDir>/instances/<id>/     what the game sees as its game directory
 *       mods/  saves/  config/  options.txt  resourcepacks/  shaderpacks/  screenshots/ ...
 *
 * The instance id is the Minecraft version it runs (one instance per version).
 */
const fs = require('fs');
const path = require('path');

const MOVE_ON_MIGRATE = ['saves', 'config', 'options.txt', 'optionsof.txt', 'servers.dat', 'resourcepacks', 'shaderpacks', 'screenshots', 'logs', 'crash-reports'];

const root = (s) => path.join(s.gameDir, 'instances');
const dir = (s, id) => path.join(root(s), String(id || s.mcVersion));

function ensure(s, id) {
  const d = dir(s, id);
  fs.mkdirSync(path.join(d, 'mods'), { recursive: true });
  return d;
}

function countJars(d) {
  try { return fs.readdirSync(d).filter((f) => f.endsWith('.jar')).length; } catch { return 0; }
}

function worlds(s, id) {
  const saves = path.join(dir(s, id), 'saves');
  let names = [];
  try { names = fs.readdirSync(saves, { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name); } catch { return []; }
  const out = [];
  for (const name of names) {
    const w = path.join(saves, name);
    let mtime = 0;
    try { mtime = fs.statSync(path.join(w, 'level.dat')).mtimeMs; } catch { continue; }
    let icon = null;
    try {
      const buf = fs.readFileSync(path.join(w, 'icon.png'));
      if (buf.length < 256 * 1024) icon = 'data:image/png;base64,' + buf.toString('base64');
    } catch { /* no icon yet */ }
    out.push({ name, lastPlayed: mtime, icon });
  }
  return out.sort((a, b) => b.lastPlayed - a.lastPlayed);
}

function info(s, id) {
  const d = dir(s, id);
  const exists = fs.existsSync(d);
  const w = exists ? worlds(s, id) : [];
  const names = s.instanceNames || {};
  return {
    id,
    mcVersion: id,
    name: names[id] || `Minecraft ${id}`,
    exists,
    selected: id === s.mcVersion,
    mods: exists ? countJars(path.join(d, 'mods')) : 0,
    worlds: w.length,
    lastPlayed: w.length ? w[0].lastPlayed : 0,
    path: d,
  };
}

/** Every instance that exists on disk, plus the selected one even if it hasn't been created yet. */
function list(s) {
  let ids = [];
  try { ids = fs.readdirSync(root(s), { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name); } catch { /* none yet */ }
  if (!ids.includes(s.mcVersion)) ids.push(s.mcVersion);
  return ids.map((id) => info(s, id)).sort((a, b) => (b.selected - a.selected) || (b.lastPlayed - a.lastPlayed) || b.id.localeCompare(a.id, undefined, { numeric: true }));
}

function freeName(p) {
  if (!fs.existsSync(p)) return p;
  for (let i = 2; ; i++) if (!fs.existsSync(`${p}-${i}`)) return `${p}-${i}`;
}

function moveSync(from, to) {
  try { fs.renameSync(from, to); } catch (e) {
    if (e.code !== 'EXDEV') throw e;
    fs.cpSync(from, to, { recursive: true });
    fs.rmSync(from, { recursive: true, force: true });
  }
}

/**
 * One-time move from the 1.x layout (everything shared in gameDir) into the instance of the
 * version the player was using. Worlds and settings move; the old shared mods folder is kept
 * as mods-before-2.0 so nothing is ever deleted. Mods installed from the Modrinth tab were
 * installed for that version, so they come along into its instance.
 * Returns a short report, or null when there was nothing to migrate.
 */
function migrate(s) {
  const g = s.gameDir;
  const target = ensure(s, s.mcVersion);
  const moved = [];
  for (const name of MOVE_ON_MIGRATE) {
    const from = path.join(g, name), to = path.join(target, name);
    if (fs.existsSync(from) && !fs.existsSync(to)) { moveSync(from, to); moved.push(name); }
  }
  const oldMods = path.join(g, 'mods');
  let keptMods = 0, oldModsDir = null;
  if (fs.existsSync(oldMods)) {
    let manifest = {};
    try { manifest = JSON.parse(fs.readFileSync(path.join(oldMods, '.flower-modrinth.json'), 'utf8')); } catch { /* none */ }
    const keep = {};
    for (const [pid, e] of Object.entries(manifest)) {
      const src = path.join(oldMods, e.filename);
      if (!fs.existsSync(src)) continue;
      fs.copyFileSync(src, path.join(target, 'mods', e.filename));
      keep[pid] = e; keptMods++;
    }
    if (keptMods) fs.writeFileSync(path.join(target, 'mods', '.flower-modrinth.json'), JSON.stringify(keep, null, 2));
    oldModsDir = freeName(path.join(g, 'mods-before-2.0'));
    moveSync(oldMods, oldModsDir);
  }
  if (!moved.length && !oldModsDir) return null;
  return { instance: s.mcVersion, moved, keptMods, oldModsDir };
}

/**
 * Flower 3 runs only 1.21.11. The first time it starts, worlds from older instances (1.21.x and
 * below, which Minecraft can upgrade) are copied into the 1.21.11 instance, along with the server
 * list and settings if it doesn't have its own yet. Originals are left where they were, and worlds
 * from 26.x are skipped because a world can't be opened in an older version.
 */
function migrate3(s) {
  const target = ensure(s, '1.21.11');
  const older = (id) => {
    const [a, b, c] = String(id).split('.').map((n) => parseInt(n, 10) || 0);
    return a === 1 && (b < 21 || (b === 21 && c < 11));
  };
  let ids = [];
  try { ids = fs.readdirSync(root(s), { withFileTypes: true }).filter((e) => e.isDirectory() && e.name !== '1.21.11').map((e) => e.name); } catch { return null; }
  ids = ids.filter(older).sort((x, y) => y.localeCompare(x, undefined, { numeric: true }));
  const copied = [];
  for (const id of ids) {
    const src = path.join(root(s), id);
    const saves = path.join(src, 'saves');
    let worldsIn = [];
    try { worldsIn = fs.readdirSync(saves, { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name); } catch { /* none */ }
    for (const w of worldsIn) {
      if (!fs.existsSync(path.join(saves, w, 'level.dat'))) continue;
      const dest = freeName(path.join(target, 'saves', w));
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      fs.cpSync(path.join(saves, w), dest, { recursive: true });
      copied.push({ from: id, world: path.basename(dest) });
    }
    for (const f of ['servers.dat', 'options.txt']) {
      if (fs.existsSync(path.join(src, f)) && !fs.existsSync(path.join(target, f))) fs.copyFileSync(path.join(src, f), path.join(target, f));
    }
  }
  return copied.length ? { instance: '1.21.11', copied } : null;
}

module.exports = { dir, ensure, list, info, worlds, migrate, migrate3, root };
