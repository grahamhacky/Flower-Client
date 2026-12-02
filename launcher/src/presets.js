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
const PERF_KEYS = ['sodium', 'lithium', 'ferrite-core', 'immediatelyfast', 'moreculling', 'badoptimizations', 'entityculling', 'krypton', 'indium'];
const perf = (...on) => Object.fromEntries(PERF_KEYS.map((k) => [k, on.includes(k)]));

const PRESETS = {
  potato: {
    name: 'Potato',
    desc: 'Every last frame on weak PCs',
    perf: perf('sodium', 'lithium', 'ferrite-core', 'immediatelyfast', 'moreculling', 'badoptimizations', 'entityculling'),
    options: {
      renderDistance: 5, simulationDistance: 5, maxFps: 260, graphicsMode: 0,
      particles: 2, entityShadows: false, mipmapLevels: 0, biomeBlendRadius: 0,
      entityDistanceScaling: 0.5, ao: false, renderClouds: false, enableVsync: false,
    },
  },
  balanced: {
    name: 'Balanced',
    desc: 'Smooth frames, still looks good',
    perf: perf('sodium', 'lithium', 'ferrite-core', 'immediatelyfast', 'moreculling', 'badoptimizations'),
    options: {
      renderDistance: 10, simulationDistance: 10, maxFps: 260, graphicsMode: 1,
      particles: 1, entityShadows: true, mipmapLevels: 4, biomeBlendRadius: 2,
      entityDistanceScaling: 1.0, ao: true, renderClouds: true, enableVsync: false,
    },
  },
  quality: {
    name: 'Quality',
    desc: 'Best visuals, strong rig',
    perf: perf('sodium', 'lithium', 'ferrite-core', 'immediatelyfast', 'moreculling'),
    options: {
      renderDistance: 16, simulationDistance: 12, maxFps: 260, graphicsMode: 2,
      particles: 0, entityShadows: true, mipmapLevels: 4, biomeBlendRadius: 5,
      entityDistanceScaling: 1.0, ao: true, renderClouds: true, enableVsync: false,
    },
  },
};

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
  for (const [k, v] of Object.entries(options)) {
    map.set(k, typeof v === 'boolean' ? (v ? 'true' : 'false') : String(v));
  }
  fs.writeFileSync(file, [...map.entries()].map(([k, v]) => `${k}:${v}`).join('\n') + '\n');
}

module.exports = { PRESETS, list, writeOptions };
