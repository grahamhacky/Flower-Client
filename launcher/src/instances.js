'use strict';
/*
 * Profiles. Every profile runs Minecraft 1.21.11 but has its own mods, config (HUD layout, keybinds) and
 * video settings. Worlds, resource packs, shaders and screenshots are shared by all of them.
 *
 *   <gameDir>/                               shared downloads: versions/, libraries/, assets/, runtime/
 *   <gameDir>/instances/1.21.11/             the "main" profile, which also holds the shared folders
 *   <gameDir>/instances/1.21.11-<id>/        every other profile; its shared folders are links into main
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const MC = '1.21.11';
const SHARED = ['saves', 'resourcepacks', 'shaderpacks', 'screenshots'];
const OWN = ['mods', 'config', 'options.txt', 'servers.dat'];
const MOVE_ON_MIGRATE = ['saves', 'config', 'options.txt', 'optionsof.txt', 'servers.dat', 'resourcepacks', 'shaderpacks', 'screenshots', 'logs', 'crash-reports'];
const ID = /^p[a-z0-9]{6,12}$/;

const root = (s) => path.join(s.gameDir, 'instances');
const folder = (id) => (!id || id === 'main' ? MC : ID.test(id) ? `${MC}-${id}` : id);
const dir = (s, id) => path.join(root(s), folder(id || s.profile));
const main = (s) => path.join(root(s), MC);
const profiles = (s) => (Array.isArray(s.profiles) && s.profiles.length ? s.profiles : [{ id: 'main', name: 'Main' }]);
const find = (s, id) => profiles(s).find((p) => p.id === id);

const isLink = (p) => { try { return fs.lstatSync(p).isSymbolicLink(); } catch { return false; } };

function ensure(s, id) {
  const d = dir(s, id), m = main(s);
  fs.mkdirSync(path.join(d, 'mods'), { recursive: true });
  if (d !== m) {
    for (const f of SHARED) {
      const link = path.join(d, f), target = path.join(m, f);
      fs.mkdirSync(target, { recursive: true });
      if (fs.existsSync(link)) continue;
      if (isLink(link)) fs.unlinkSync(link); // left over from a launcher folder that moved
      // junctions need no admin rights on Windows; if links aren't possible the profile keeps its own folder
      try { fs.symlinkSync(target, link, 'junction'); } catch { fs.mkdirSync(link, { recursive: true }); }
    }
  }
  return d;
}

function countJars(d) { try { return fs.readdirSync(d).filter((f) => f.endsWith('.jar')).length; } catch { return 0; } }

function worlds(s, id) {
  const saves = path.join(dir(s, id), 'saves');
  let names = [];
  try { names = fs.readdirSync(saves, { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name); } catch { return []; }
  const out = [];
  for (const name of names) { try { out.push({ name, lastPlayed: fs.statSync(path.join(saves, name, 'level.dat')).mtimeMs }); } catch { /* not a world */ } }
  return out.sort((a, b) => b.lastPlayed - a.lastPlayed);
}

function list(s) {
  return profiles(s).map((p) => ({ id: p.id, name: p.name, lastPlayed: p.lastPlayed || 0, from: p.from || '', selected: p.id === (s.profile || 'main'), mods: countJars(path.join(dir(s, p.id), 'mods')) }));
}

const newId = () => 'p' + Date.now().toString(36).slice(-6) + Math.random().toString(36).slice(2, 5);
function cleanName(s, name, except) {
  const base = String(name || '').replace(/[\u0000-\u001f]/g, '').trim().slice(0, 32) || 'New profile';
  const taken = new Set(profiles(s).filter((p) => p.id !== except).map((p) => p.name.toLowerCase()));
  let n = base;
  for (let i = 2; taken.has(n.toLowerCase()); i++) n = `${base} ${i}`;
  return n;
}

/** Makes a profile. copyFrom brings everything it owns; otherwise it starts with your controls and server list only. */
function create(s, { name, copyFrom, from, perf } = {}) {
  const src = copyFrom ? find(s, copyFrom) : null;
  if (copyFrom && !src) throw new Error('That profile no longer exists.');
  const p = { id: newId(), name: cleanName(s, name), perf: perf || (src && src.perf) || { ...s.performanceMods }, from: from || '' };
  const d = dir(s, p.id), base = dir(s, copyFrom || s.profile);
  fs.mkdirSync(d, { recursive: true });
  for (const f of copyFrom ? OWN : ['options.txt', 'servers.dat']) {
    const a = path.join(base, f);
    if (fs.existsSync(a)) fs.cpSync(a, path.join(d, f), { recursive: true });
  }
  ensure(s, p.id);
  return { profile: p, profiles: [...profiles(s), p] };
}

/** Unlinks the shared folders first, so removing a profile can never reach your worlds. Returns the folder left to bin. */
function detach(s, id) {
  if (id === 'main') throw new Error("The first profile holds your worlds, so it can't be deleted. You can rename it.");
  if (!find(s, id) || !ID.test(id)) throw new Error('That profile no longer exists.');
  const d = dir(s, id);
  for (const f of SHARED) if (isLink(path.join(d, f))) fs.unlinkSync(path.join(d, f));
  return d;
}

/* ---------------------------------------------------------------- share codes */
const PREFIX = 'flower1.';
function shareCode(s, id) {
  const p = find(s, id), d = dir(s, id);
  if (!p) throw new Error('That profile no longer exists.');
  let manifest = {}, hud = null;
  try { manifest = JSON.parse(fs.readFileSync(path.join(d, 'mods', '.flower-modrinth.json'), 'utf8')); } catch { /* none added */ }
  try { hud = JSON.parse(fs.readFileSync(path.join(d, 'config', 'flowerclient', 'modules.json'), 'utf8')); } catch { /* default HUD */ }
  const mods = Object.entries(manifest).filter(([, e]) => !e.dependency).map(([pid, e]) => [pid, e.versionId]);
  const body = { v: 1, name: p.name, perf: Object.keys(s.performanceMods).filter((k) => (id === s.profile ? s.performanceMods : p.perf || {})[k]), mods, hud };
  return PREFIX + zlib.deflateRawSync(Buffer.from(JSON.stringify(body)), { level: 9 }).toString('base64url');
}

function readCode(code) {
  const c = String(code || '').trim();
  const bad = new Error("That doesn't look like a Flower profile code. It starts with flower1.");
  if (!c.startsWith(PREFIX) || c.length > 60000) throw bad;
  let b;
  try { b = JSON.parse(zlib.inflateRawSync(Buffer.from(c.slice(PREFIX.length), 'base64url'), { maxOutputLength: 400000 }).toString('utf8')); } catch { throw bad; }
  if (!b || b.v !== 1) throw bad;
  const okId = (x) => typeof x === 'string' && /^[A-Za-z0-9]{8}$/.test(x);
  return {
    name: String(b.name || 'Shared profile'),
    perf: (Array.isArray(b.perf) ? b.perf : []).filter((x) => typeof x === 'string'),
    mods: (Array.isArray(b.mods) ? b.mods : []).filter((m) => Array.isArray(m) && okId(m[0]) && okId(m[1])).slice(0, 200),
    hud: b.hud && typeof b.hud === 'object' && !Array.isArray(b.hud) ? b.hud : null,
  };
}

/* ---------------------------------------------------------------- moving in from older versions */
function freeName(p) { if (!fs.existsSync(p)) return p; for (let i = 2; ; i++) if (!fs.existsSync(`${p}-${i}`)) return `${p}-${i}`; }
function moveSync(from, to) {
  try { fs.renameSync(from, to); } catch (e) {
    if (e.code !== 'EXDEV') throw e;
    fs.cpSync(from, to, { recursive: true });
    fs.rmSync(from, { recursive: true, force: true });
  }
}

/** 1.x kept everything in gameDir. Worlds and settings move into the main profile; old mods are kept aside. */
function migrate(s) {
  const g = s.gameDir, target = ensure(s, 'main'), moved = [];
  for (const name of MOVE_ON_MIGRATE) {
    const from = path.join(g, name), to = path.join(target, name);
    if (fs.existsSync(from) && !fs.existsSync(to)) { moveSync(from, to); moved.push(name); }
  }
  const oldMods = path.join(g, 'mods');
  let oldModsDir = null;
  if (fs.existsSync(oldMods)) { oldModsDir = freeName(path.join(g, 'mods-before-3.0')); moveSync(oldMods, oldModsDir); }
  return moved.length || oldModsDir ? { moved, oldModsDir } : null;
}

/** 2.x had a folder per game version. Copies worlds from versions 1.21.11 can open; originals stay put. */
function migrate3(s) {
  const target = ensure(s, 'main');
  const older = (id) => {
    if (!/^\d+\.\d+(\.\d+)?$/.test(id)) return false;
    const [a, b, c] = id.split('.').map((n) => parseInt(n, 10) || 0);
    return a === 1 && (b < 21 || (b === 21 && c < 11));
  };
  let ids = [];
  try { ids = fs.readdirSync(root(s), { withFileTypes: true }).filter((e) => e.isDirectory() && older(e.name)).map((e) => e.name); } catch { return null; }
  ids.sort((x, y) => y.localeCompare(x, undefined, { numeric: true }));
  const copied = [];
  for (const id of ids) {
    const src = path.join(root(s), id), saves = path.join(src, 'saves');
    let ws = [];
    try { ws = fs.readdirSync(saves, { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name); } catch { /* none */ }
    for (const w of ws) {
      if (!fs.existsSync(path.join(saves, w, 'level.dat'))) continue;
      const dest = freeName(path.join(target, 'saves', w));
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      fs.cpSync(path.join(saves, w), dest, { recursive: true });
      copied.push({ from: id, world: path.basename(dest) });
    }
    for (const f of ['servers.dat', 'options.txt']) if (fs.existsSync(path.join(src, f)) && !fs.existsSync(path.join(target, f))) fs.copyFileSync(path.join(src, f), path.join(target, f));
  }
  return copied.length ? { copied } : null;
}

module.exports = { MC, dir, main, ensure, list, find, profiles, worlds, create, detach, cleanName, shareCode, readCode, migrate, migrate3, root, isLink, SHARED };
