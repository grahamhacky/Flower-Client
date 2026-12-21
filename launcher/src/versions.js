'use strict';
/*
 * Minecraft versions the launcher can install and run.
 *
 * Flower 3 runs Minecraft 1.21.11 and nothing else: the Flower mod, the performance
 * mods and everything from the Modrinth page are all builds for 1.21.11.
 */
const VERSIONS = [
  // Flower 3 is built for one game version only.
  { id: '1.21.11', flower: true, recommended: true },
];

const DEFAULT = '1.21.11';

/** Kept for the IPC contract; Flower 3 never adds other game versions. */
async function refresh() { return []; } // locked to 1.21.11: never add other versions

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
