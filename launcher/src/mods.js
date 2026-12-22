'use strict';
const fs = require('fs');
const path = require('path');
const { app } = require('electron');
const { getJson, download, sha1File } = require('./net');
const versions = require('./versions');

/** Optional performance mods (Modrinth slugs) the user can toggle in the launcher. */
const PERFORMANCE = {
  sodium: { name: 'Sodium', desc: 'A much faster renderer, the biggest FPS gain' },
  lithium: { name: 'Lithium', desc: 'Faster game logic and physics' },
  'ferrite-core': { name: 'FerriteCore', desc: 'Lower memory usage' },
  immediatelyfast: { name: 'ImmediatelyFast', desc: 'Batches HUD, text and entity rendering' },
  badoptimizations: { name: 'BadOptimizations', desc: 'Trims per-frame CPU overhead' },
  entityculling: { name: 'Entity Culling', desc: "Skips rendering entities you can't see" },
  'better-block-entities': { name: 'Better Block Entities', desc: 'Chests, signs and beds stop slowing you down' },
  scalablelux: { name: 'ScalableLux', desc: 'Faster light updates, fewer stutters when blocks change' },
  ixeris: { name: 'Ixeris', desc: 'Stops fast gaming mice from eating frames' },
  krypton: { name: 'Krypton', desc: 'Faster, lighter networking stack' },
};
const REQUIRED = ['fabric-api'];

/** In-game Flower modules: [id, name, description, on by default, group]. Ids and defaults match the mod. */
const MODULES = [
  ["target", "Target HUD", "Health and armor of who you're fighting", false, "PvP"],
  ["reach", "Reach display", "How far away your last hit was", true, "PvP"],
  ["combo", "Combo counter", "Hits you land in a row", true, "PvP"],
  ["pops", "Totem pops", "Totems used by you and them", true, "PvP"],
  ["hitcolor", "Hit color", "Change the red flash when something is hit", false, "PvP"],
  ["crosshair", "Crosshair", "Make your own crosshair", false, "PvP"],
  ["cps", "CPS", "How fast you're clicking", true, "PvP"],
  ["keystrokes", "Keystrokes", "Shows the keys you press", true, "PvP"],
  ["counter", "Item counter", "Totems, pearls, gapples and crystals left", false, "PvP"],
  ["armor", "Armor status", "How worn out your armor is", true, "PvP"],
  ["fps", "FPS", "How smooth the game is running", true, "HUD"],
  ["ping", "Ping", "Your delay to the server", true, "HUD"],
  ["coords", "Coordinates", "Where you are in the world", true, "HUD"],
  ["direction", "Direction", "Which way you're facing", false, "HUD"],
  ["speed", "Speed", "How fast you're moving", false, "HUD"],
  ["effects", "Potion effects", "Your potions and time left", true, "HUD"],
  ["biome", "Biome", "The biome you're in", false, "World"],
  ["server", "Server", "The server you're on", false, "World"],
  ["day", "Day counter", "How many days you've survived", false, "World"],
  ["clock", "Clock", "Real-life time", false, "Utility"],
  ["memory", "Memory", "Memory the game is using", false, "Utility"],
  ["togglesprint", "Toggle sprint", "Sprint without holding a key", true, "Utility"],
  ["discord", "Discord presence", "Show friends you're playing Flower", false, "Utility"],
  ["zoom", "Zoom", "Hold C to zoom in", true, "Utility"],
].map(([id, name, desc, def, category]) => ({ id, name, desc, def, category }));

/** One-click screens for people who don't want to go through the list. Same lists as Modules.STYLES in the mod. */
const STYLES = {
  pvp: ['reach', 'combo', 'pops', 'cps', 'keystrokes', 'armor', 'counter', 'fps', 'ping', 'effects', 'togglesprint', 'zoom'],
  survival: ['coords', 'direction', 'biome', 'day', 'armor', 'effects', 'fps', 'togglesprint', 'zoom'],
  clean: ['fps', 'zoom'],
};
/** A style never touches these: they're personal rather than something on the screen. */
const STYLE_SKIPS = ['discord', 'crosshair', 'hitcolor'];

function bundledModDirs() {
  return [
    path.join(process.resourcesPath || '', 'mods'),
    path.join(app.getAppPath(), 'resources', 'mods'),
    path.join(app.getAppPath(), '..', 'mod', 'build', 'libs'),
  ];
}

/**
 * Finds the bundled Flower jar for a specific Minecraft version.
 *
 * Multi-version builds are named `flowerclient-<modver>+<mcver>.jar` (and older
 * `flowerclient-<mcver>-*.jar` is also accepted), so the version token is matched
 * with a trailing `[-+]<mcver>.jar` anchor — that keeps 1.21 from matching 1.21.1
 * and vice-versa. If no per-version jar is found but exactly one Flower jar is
 * present (the single-build case), that one is used; if several are present and
 * none matches, nothing is returned so a wrong-version jar can never be loaded.
 */
function findBundledFlowerJar(mcVersion) {
  const esc = (s) => String(s).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  for (const dir of bundledModDirs()) {
    let files = [];
    try { files = fs.readdirSync(dir); } catch { continue; }
    const jars = files.filter((f) => /^flowerclient-.*\.jar$/.test(f) && !f.includes('-sources'));
    if (!jars.length) continue;
    const exact = mcVersion && jars.find((f) => new RegExp(`[-+]${esc(mcVersion)}\\.jar$`).test(f));
    if (exact) return path.join(dir, exact);
    if (jars.length === 1) return path.join(dir, jars[0]);
    // several builds present but none for this version → don't guess
  }
  return null;
}

/** True when a Flower HUD jar is bundled for this exact Minecraft version. */
function hasFlowerJar(mcVersion) { return !!findBundledFlowerJar(mcVersion); }

/** Modrinth answers are reused for ten minutes, so pressing Play right after opening the launcher doesn't ask twice. */
const CACHE_MS = 10 * 60 * 1000;
const lookups = new Map();
function modrinthFile(slug, mcVersion) {
  const key = `${slug}@${mcVersion}`, hit = lookups.get(key);
  if (hit && Date.now() - hit.at < CACHE_MS) return hit.p;
  const p = lookupFile(slug, mcVersion);
  lookups.set(key, { at: Date.now(), p });
  p.catch((e) => { if (!e.noBuild) lookups.delete(key); });
  return p;
}
async function lookupFile(slug, mcVersion) {
  const q = `loaders=${encodeURIComponent('["fabric"]')}&game_versions=${encodeURIComponent(JSON.stringify([mcVersion]))}`;
  const versions = await getJson(`https://api.modrinth.com/v2/project/${slug}/version?${q}`);
  const v = versions.find((x) => x.version_type === 'release') || versions[0];
  if (!v) { const e = new Error(`${slug} has no build for Minecraft ${mcVersion}.`); e.noBuild = true; throw e; }
  const f = v.files.find((x) => x.primary) || v.files[0];
  return { url: f.url, filename: f.filename, sha1: f.hashes.sha1, version: v.version_number, published: v.date_published };
}

/**
 * Makes gameDir/mods match what the launcher manages: required + enabled performance mods + Flower.
 * Mods the user dropped in by hand are never touched.
 */
/** Runs `fn` over `items` with at most `limit` in flight, preserving the item order in the result. */
async function mapLimit(items, limit, fn) {
  const out = new Array(items.length);
  let next = 0;
  const workers = Array.from({ length: Math.min(limit, items.length) }, async () => {
    while (true) {
      const i = next++;
      if (i >= items.length) return;
      out[i] = await fn(items[i], i);
    }
  });
  await Promise.all(workers);
  return out;
}

const MOD_ID = { 'ferrite-core': 'ferritecore', 'better-block-entities': 'betterblockentities' };
/** Fabric ids of the jars in modsDir that Flower didn't put there. */
async function modIds(modsDir, managed) {
  const { readModJson } = require('./compat');
  const ids = new Set();
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar') && !managed.has(f)); } catch { return ids; }
  await mapLimit(files, 6, async (f) => { const r = await readModJson(path.join(modsDir, f)); if (r.json && r.json.id) ids.add(r.json.id); });
  return ids;
}

async function syncMods(instanceDir, mcVersion, perf, progress) {
  const modsDir = path.join(instanceDir, 'mods');
  const updated = [];
  await fs.promises.mkdir(modsDir, { recursive: true });
  const manifestPath = path.join(modsDir, '.flower-managed.json');
  let managed = {};
  try { managed = JSON.parse(await fs.promises.readFile(manifestPath, 'utf8')); } catch { /* first run */ }

  // A modpack may bring its own Sodium, Fabric API and so on. Two copies clash, so the pack's one wins.
  const have = await modIds(modsDir, new Set(Object.values(managed)));
  const wanted = [...REQUIRED, ...Object.keys(PERFORMANCE).filter((s) => perf[s])].filter((s) => !have.has(MOD_ID[s] || s));
  const warnings = [];

  for (const [slug, file] of Object.entries(managed)) {
    if (slug !== 'flowerclient' && !wanted.includes(slug)) {
      await fs.promises.rm(path.join(modsDir, file), { force: true });
      delete managed[slug];
    }
  }

  // Check and fetch in parallel: with nine mods this is the slowest part of a launch, and
  // every one of them is an independent HTTP request plus a hash check.
  const slots = wanted.length + 1;
  const fraction = new Map(wanted.map((s) => [s, 0]));
  const report = (label) => {
    let sum = 0;
    for (const f of fraction.values()) sum += f;
    progress('mods', Math.min(0.99, sum / slots), label);
  };
  const results = await mapLimit(wanted, 4, async (slug) => {
    const label = slug === 'fabric-api' ? 'Fabric API' : PERFORMANCE[slug].name;
    try {
      fraction.set(slug, 0.15);
      report(`Checking ${label}`);
      const f = await modrinthFile(slug, mcVersion);
      const dest = path.join(modsDir, f.filename);
      const ok = fs.existsSync(dest) && (await sha1File(dest)) === f.sha1;
      if (!ok) {
        await download(f.url, dest, {
          sha1: f.sha1,
          onProgress: (p) => { fraction.set(slug, 0.15 + 0.85 * p); report(`Downloading ${label}`); },
        });
      }
      fraction.set(slug, 1);
      report(`Ready ${label}`);
      return { slug, file: f };
    } catch (e) {
      fraction.set(slug, 1);
      report(`${label} skipped`);
      return { slug, error: e };
    }
  });

  for (const { slug, file, error } of results) {
    const label = slug === 'fabric-api' ? 'Fabric API' : PERFORMANCE[slug].name;
    if (error) {
      if (managed[slug] && fs.existsSync(path.join(modsDir, managed[slug]))) warnings.push(`${label}: offline, using cached copy`);
      else if (slug === 'fabric-api') throw new Error(`Could not get Fabric API: ${error.message}`);
      else warnings.push(`${label} skipped: ${error.message}`);
      continue;
    }
    if (managed[slug] && managed[slug] !== file.filename) {
      await fs.promises.rm(path.join(modsDir, managed[slug]), { force: true });
      if (slug !== 'fabric-api') updated.push(`${label} ${file.version}`);
    }
    managed[slug] = file.filename;
  }

  // Use a Flower HUD jar for whatever version actually has one bundled — not a
  // hard-coded list — so each version lights up the moment its build ships.
  const jar = findBundledFlowerJar(mcVersion);
  if (jar) {
    const name = path.basename(jar);
    if (managed.flowerclient && managed.flowerclient !== name) await fs.promises.rm(path.join(modsDir, managed.flowerclient), { force: true });
    await fs.promises.copyFile(jar, path.join(modsDir, name));
    managed.flowerclient = name;
  } else {
    // Remove a Flower jar left over from a previous version so it can't break the
    // launch on a version it wasn't built for.
    if (managed.flowerclient) {
      await fs.promises.rm(path.join(modsDir, managed.flowerclient), { force: true });
      delete managed.flowerclient;
    }
    warnings.push(`Flower isn't built for Minecraft ${mcVersion} yet, so this instance runs with Fabric and the performance mods only.`);
  }

  await fs.promises.writeFile(manifestPath, JSON.stringify(managed, null, 2));

  // Flower 3 is 1.21.11 only: park any jar someone dropped in that was built for another version.
  progress('mods', 0.99, 'Checking your mods are for 1.21.11');
  const parked = await require('./compat').enforce(modsDir, Object.values(managed));
  for (const p of parked) warnings.push(`Moved ${p.file} to mods/${require('./compat').PARKED} (${p.reason}). Flower only runs 1.21.11 mods.`);
  warnings.parked = parked;
  progress('mods', 1, 'Mods ready');
  warnings.updated = updated;
  return warnings;
}

/**
 * Where each performance mod stands for an instance: what's installed and what Modrinth has
 * for this exact game version. latest is null when the mod has no build for it yet.
 */
async function perfStatus(instanceDir, mcVersion, perf) {
  let managed = {};
  try { managed = JSON.parse(fs.readFileSync(path.join(instanceDir, 'mods', '.flower-managed.json'), 'utf8')); } catch { /* not launched yet */ }
  const slugs = Object.keys(PERFORMANCE);
  const have = await modIds(path.join(instanceDir, 'mods'), new Set(Object.values(managed)));
  return mapLimit(slugs, 4, async (slug) => {
    let latest = null, offline = false;
    try { latest = await modrinthFile(slug, mcVersion); } catch (e) { latest = null; offline = !e.noBuild; }
    const installed = managed[slug] || null;
    return {
      slug, ...PERFORMANCE[slug], enabled: !!perf[slug], fromPack: have.has(MOD_ID[slug] || slug), installed, offline,
      latest: latest && { version: latest.version, filename: latest.filename, published: latest.published },
      upToDate: !!(installed && latest && installed === latest.filename),
    };
  });
}

function configPath(gameDir) { return path.join(gameDir, 'config', 'flowerclient.json'); }

function modulesPath(gameDir) { return path.join(gameDir, 'config', 'flowerclient', 'modules.json'); }

function readModules(gameDir) {
  let cfg = {};
  try { cfg = JSON.parse(fs.readFileSync(modulesPath(gameDir), 'utf8')); } catch { /* defaults */ }
  return MODULES.map((m) => ({ ...m, enabled: cfg[m.id] && typeof cfg[m.id].enabled === 'boolean' ? cfg[m.id].enabled : m.def }));
}

/** Only touches "enabled" so HUD positions set in game survive. Accepts the module id or its name. */
function setModule(gameDir, key, enabled) {
  const m = MODULES.find((x) => x.id === key || x.name === key);
  if (!m) return readModules(gameDir);
  const file = modulesPath(gameDir);
  let cfg = {};
  try { cfg = JSON.parse(fs.readFileSync(file, 'utf8')); } catch { /* new */ }
  cfg[m.id] = { ...(cfg[m.id] || {}), enabled: !!enabled };
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(cfg, null, 2));
  return readModules(gameDir);
}

/** Switches the whole screen to one style. Colours, sizes and positions are left alone. */
function applyStyle(gameDir, key) {
  const on = STYLES[key];
  if (!on) throw new Error('Unknown style.');
  const file = modulesPath(gameDir);
  let cfg = {};
  try { cfg = JSON.parse(fs.readFileSync(file, 'utf8')); } catch { /* new */ }
  for (const m of MODULES) if (!STYLE_SKIPS.includes(m.id)) cfg[m.id] = { ...(cfg[m.id] || {}), enabled: on.includes(m.id) };
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(cfg, null, 2));
  return readModules(gameDir);
}

function readRawConfig(gameDir) {
  try { return JSON.parse(fs.readFileSync(configPath(gameDir), 'utf8')); } catch { return {}; }
}
function getDiscordAppId(gameDir) { return String(readRawConfig(gameDir).discordAppId || ''); }
function setDiscordAppId(gameDir, id) {
  const file = configPath(gameDir);
  const cfg = readRawConfig(gameDir);
  cfg.discordAppId = String(id || '').trim().replace(/[^0-9]/g, '');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(cfg, null, 2));
  return cfg.discordAppId;
}

function writeRawConfig(gameDir, cfg) {
  const file = configPath(gameDir);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(cfg, null, 2));
}

const CAPE_CODES = { RELEASE2027: 'flower' };

/** Returns { unlocked, cape }. */
function capeStatus(gameDir) {
  const c = readRawConfig(gameDir);
  return { unlocked: !!c.capeUnlocked, cape: c.cape || 'flower' };
}

/** Redeem a code. Returns { ok, cape?, message }. */
function redeemCape(gameDir, code) {
  const key = String(code || '').trim().toUpperCase();
  const cape = CAPE_CODES[key];
  if (!cape) return { ok: false, message: "That code isn't valid." };
  const cfg = readRawConfig(gameDir);
  cfg.capeUnlocked = true;
  cfg.cape = cape;
  writeRawConfig(gameDir, cfg);
  return { ok: true, cape, message: 'Flower cape unlocked!' };
}

/** Equip or unequip an unlocked cape. */
function setCape(gameDir, wear) {
  const cfg = readRawConfig(gameDir);
  if (!cfg.capeUnlocked) return { unlocked: false, cape: 'none' };
  cfg.cape = wear ? 'flower' : 'none';
  writeRawConfig(gameDir, cfg);
  return { unlocked: true, cape: cfg.cape };
}

function backgroundPath(gameDir) { return path.join(gameDir, 'config', 'flowerclient', 'background.png'); }
function hasBackground(gameDir) { try { return fs.existsSync(backgroundPath(gameDir)); } catch { return false; } }
function setBackground(gameDir, srcPath) {
  const dest = backgroundPath(gameDir);
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.copyFileSync(srcPath, dest);
  return true;
}
function clearBackground(gameDir) { fs.rmSync(backgroundPath(gameDir), { force: true }); return true; }

module.exports = { applyStyle, STYLES, perfStatus, syncMods, readModules, setModule, getDiscordAppId, setDiscordAppId, capeStatus, redeemCape, setCape, hasBackground, setBackground, clearBackground, PERFORMANCE, modIds, MOD_ID, findBundledFlowerJar, hasFlowerJar, mapLimit };
