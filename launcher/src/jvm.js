'use strict';
const os = require('os');

function totalMb() { return Math.floor(os.totalmem() / 1024 / 1024); }
const round512 = (mb) => Math.max(1024, Math.floor(mb / 512) * 512);

/** A sensible Minecraft heap for the machine. Vanilla + performance mods rarely
 *  need more than ~8 GB, and over-allocating just wastes RAM and lengthens GC. */
function recommendRam(total) {
  let rec;
  if (total <= 4096) rec = 2048;
  else if (total <= 8192) rec = 3072;
  else if (total <= 16384) rec = 4096;
  else if (total <= 24576) rec = 6144;
  else rec = 8192;
  return round512(Math.min(rec, Math.floor(total * 0.5)));
}

// Aikar's well-tested G1 base flags.
const AIKAR = [
  '-XX:+UseG1GC', '-XX:+ParallelRefProcEnabled', '-XX:MaxGCPauseMillis=200',
  '-XX:+UnlockExperimentalVMOptions', '-XX:+DisableExplicitGC', '-XX:+AlwaysPreTouch',
  '-XX:G1HeapWastePercent=5', '-XX:G1MixedGCCountTarget=4', '-XX:G1MixedGCLiveThresholdPercent=90',
  '-XX:G1RSetUpdatingPauseTimePercent=5', '-XX:SurvivorRatio=32', '-XX:+PerfDisableSharedMem',
  '-XX:MaxTenuringThreshold=1',
];

function g1Flags(ramMb) {
  const big = ramMb >= 12288;
  return [
    ...AIKAR,
    `-XX:G1NewSizePercent=${big ? 40 : 30}`,
    `-XX:G1MaxNewSizePercent=${big ? 50 : 40}`,
    `-XX:G1HeapRegionSize=${big ? 16 : 8}M`,
    `-XX:G1ReservePercent=${big ? 15 : 20}`,
    `-XX:InitiatingHeapOccupancyPercent=${big ? 20 : 15}`,
  ];
}

// Generational ZGC (Java 21) — lowest pause times, best on large heaps.
function zgcFlags() {
  return [
    '-XX:+UseZGC', '-XX:+ZGenerational', '-XX:+AlwaysPreTouch',
    '-XX:+ParallelRefProcEnabled', '-XX:+DisableExplicitGC', '-XX:+PerfDisableSharedMem',
  ];
}

/** Picks heap size and the GC + flags that suit it. */
function recommend(total) {
  total = total || totalMb();
  const ramMb = recommendRam(total);
  const gc = ramMb >= 8192 ? 'ZGC' : 'G1'; // only the top tier (big RAM) gets ZGC
  const jvmArgs = (gc === 'ZGC' ? zgcFlags() : g1Flags(ramMb)).join(' ');
  return { ramMb, jvmArgs, gc };
}

/** What the game should actually launch with, honouring the auto toggle. */
function effective(settings, total) {
  if (settings.autoJvm) { const r = recommend(total); return { ramMb: r.ramMb, jvmArgs: r.jvmArgs }; }
  return { ramMb: settings.ramMb, jvmArgs: settings.jvmArgs };
}

module.exports = { totalMb, recommend, recommendRam, effective };
