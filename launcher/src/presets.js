'use strict';
const fs = require('fs');
const path = require('path');

/**
 * One-click FPS presets. Each writes a curated set of Minecraft video options
 * (options.txt) and the matching performance-mod set. Sodium honours the big
 * levers here — render/simulation distance, max FPS, graphics mode, entity
 * distance — so these make a real difference.
 */
/** Every toggle the launcher owns, so applying a preset always sets the full picture. */
const PERF_KEYS = ['sodium', 'lithium', 'ferrite-core', 'immediatelyfast', 'badoptimizations', 'entityculling', 'ixeris', 'krypton'];
const perf = (...off) => Object.fromEntries(PERF_KEYS.map((k) => [k, !off.includes(k)]));

/**
 * Minecraft 1.21.11 split the old "graphics" setting into separate ones and saves them as JSON values, so text
 * needs its own quotes ("off" as '"false"'). graphicsPreset has to be "custom" or the game puts its own set back.
 */
const PRESETS = {
  potato: {
    name: 'Most FPS',
    desc: 'Every setting that costs frames is down',
    perf: perf('ixeris', 'krypton'),
    options: {
      renderDistance: 5, simulationDistance: 5, particles: 2, entityShadows: false, mipmapLevels: 4, biomeBlendRadius: 0,
      entityDistanceScaling: 0.5, ao: false, maxFps: 260, enableVsync: false, inactivityFpsLimit: '"minimized"',
      graphicsPreset: '"custom"', cutoutLeaves: false, improvedTransparency: false, renderClouds: '"false"', cloudRange: 32,
      weatherRadius: 3, chunkSectionFadeInTime: 0, textureFiltering: 0, vignette: false, menuBackgroundBlurriness: 3,
    },
  },
  balanced: {
    name: 'Balanced',
    desc: 'Smooth, and still looks good',
    perf: perf('ixeris', 'krypton'),
    options: {
      renderDistance: 10, simulationDistance: 8, particles: 1, entityShadows: true, mipmapLevels: 4, biomeBlendRadius: 1,
      entityDistanceScaling: 1.0, ao: true, maxFps: 260, enableVsync: false, inactivityFpsLimit: '"minimized"',
      graphicsPreset: '"custom"', cutoutLeaves: true, improvedTransparency: false, renderClouds: '"fast"', cloudRange: 64,
      weatherRadius: 5, chunkSectionFadeInTime: 0, textureFiltering: 0, vignette: true, menuBackgroundBlurriness: 5,
    },
  },
  quality: {
    name: 'Best looks',
    desc: 'For strong gaming PCs',
    perf: perf('ixeris', 'krypton'),
    options: {
      renderDistance: 16, simulationDistance: 12, particles: 0, entityShadows: true, mipmapLevels: 4, biomeBlendRadius: 5,
      entityDistanceScaling: 1.0, ao: true, maxFps: 260, enableVsync: false, inactivityFpsLimit: '"minimized"',
      graphicsPreset: '"custom"', cutoutLeaves: true, improvedTransparency: true, renderClouds: '"true"', cloudRange: 128,
      weatherRadius: 10, chunkSectionFadeInTime: 0.75, textureFiltering: 0, vignette: true, menuBackgroundBlurriness: 5,
    },
  },
};
/** What earlier versions wrote in a way 1.21.11 ignores. */
const REPAIR = ['graphicsPreset', 'cutoutLeaves', 'improvedTransparency', 'renderClouds', 'cloudRange', 'weatherRadius', 'chunkSectionFadeInTime', 'textureFiltering', 'vignette'];
/**
 * For people already using a preset when 3.2 arrives. If the game still has one of its own graphics presets, ours never
 * took effect at all (the game put its own back over it), so all of it is written. Otherwise they've changed things by
 * hand since, and only the settings that never worked are put right.
 */
function repair(gameDir, key) {
  const p = PRESETS[key];
  if (!p) return 'no preset';
  let now = '';
  try { now = fs.readFileSync(path.join(gameDir, 'options.txt'), 'utf8'); } catch { return 'not played yet'; }
  const whole = !/^graphicsPreset:"custom"/m.test(now);
  writeOptions(gameDir, whole ? p.options : Object.fromEntries(REPAIR.map((k) => [k, p.options[k]])));
  return whole ? 'whole preset' : 'broken settings only';
}

function list() {
  return Object.entries(PRESETS).map(([key, p]) => ({ key, name: p.name, desc: p.desc }));
}

/** Merge keys into options.txt, preserving every other line the user has set. */
function writeOptions(gameDir, options) {
  fs.mkdirSync(gameDir, { recursive: true });
  const file = path.join(gameDir, 'options.txt');
  const map = new Map();
  try {
    for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
      const i = line.indexOf(':');
      if (i > 0) map.set(line.slice(0, i), line.slice(i + 1));
    }
  } catch { /* no options yet — Minecraft will fill in the rest on first run */ }
  map.delete('graphicsMode'); // gone since 1.21.11
  if (!map.has('version')) map.set('version', '4671'); // 1.21.11's own number: without it the game treats the file as ancient and converts it
  for (const [k, v] of Object.entries(options)) {
    map.set(k, typeof v === 'boolean' ? (v ? 'true' : 'false') : String(v));
  }
  fs.writeFileSync(file, [...map.entries()].map(([k, v]) => `${k}:${v}`).join('\n') + '\n');
}

module.exports = { PRESETS, PERF_KEYS, REPAIR, list, repair, writeOptions };
