'use strict';
/*
 * Minecraft versions the launcher can install and run.
 *
 * Every id here has a stable Fabric loader plus Sodium / Lithium / FerriteCore
 * builds on Modrinth, so the whole performance stack works on all of them.
 * `flower: true` marks the versions the bundled Flower HUD mod is built against;
 * on the others the launcher still sets up Fabric and the performance mods, and
 * skips the Flower jar (so an incompatible build never crashes the game).
 */
const VERSIONS = [
  // 2026 year-based releases (Java 25).
  { id: '26.4', flower: true },
  { id: '26.3', flower: true },
  { id: '26.2', flower: false },
  { id: '26.1', flower: false },
  { id: '1.21.4', flower: false },
  { id: '1.21.3', flower: false },
  { id: '1.21.1', flower: true, recommended: true },
  { id: '1.21', flower: false },
  { id: '1.20.6', flower: false },
  { id: '1.20.4', flower: false },
  { id: '1.20.1', flower: false },
  { id: '1.19.4', flower: false },
  { id: '1.19.2', flower: false },
  { id: '1.18.2', flower: false },
  { id: '1.17.1', flower: false },
  { id: '1.16.5', flower: false },
];

const DEFAULT = '1.21.1';

/**
 * New Minecraft releases show up without a launcher update: on start the launcher asks the
 * Fabric meta for stable game versions and adds any that are newer than the newest one listed
 * here. Their performance mods are fetched from Modrinth for that exact version at launch.
 */
async function refresh(getJson) {
  try {
    const remote = await getJson('https://meta.fabricmc.net/v2/versions/game');
    const known = new Set(VERSIONS.map((v) => v.id));
    const fresh = [];
    for (const r of remote) {
      if (known.has(r.version)) break; // the meta lists newest first
      if (r.stable && /^\d+(\.\d+)+$/.test(r.version)) fresh.push({ id: r.version, flower: false, added: true });
    }
    if (fresh.length) VERSIONS.unshift(...fresh);
    return fresh.map((f) => f.id);
  } catch { return []; }
}

const ids = () => VERSIONS.map((v) => v.id);
const has = (id) => VERSIONS.some((v) => v.id === id);
const resolve = (id) => (has(id) ? id : DEFAULT);
const isFlowerNative = (id) => {
  const v = VERSIONS.find((x) => x.id === id);
  return !!(v && v.flower);
};
/**
 * 1.20+ ships the --quickPlayMultiplayer direct-connect flag; the older
 * --server/--port pair was removed in 1.20. Decides which to pass at launch.
 */
const supportsQuickPlay = (id) => {
  const [maj, min] = String(id).split('.').map((n) => parseInt(n, 10) || 0);
  return maj > 1 || (maj === 1 && min >= 20);
};
/**
 * The Java major version a Minecraft version needs. The 2026 year-based releases
 * (26.x) require Java 25; the 1.17–1.21.x line the launcher supports runs on Java 21.
 */
const javaFor = (id) => {
  const maj = parseInt(String(id).split('.')[0], 10) || 0;
  return maj >= 26 ? 25 : 21;
};
/** Public list for the renderer, newest first, each { id, flower, recommended? }. */
const list = () => VERSIONS.map((v) => ({ id: v.id, flower: !!v.flower, recommended: !!v.recommended, added: !!v.added }));

module.exports = { refresh, VERSIONS, DEFAULT, ids, has, resolve, isFlowerNative, supportsQuickPlay, javaFor, list };
