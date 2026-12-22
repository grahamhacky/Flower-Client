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

/**
 * G1, tuned for a game rather than a server: short pauses, room for the many small objects each frame makes, and
 * memory claimed up front. Measured four times each in the real game (ci/bench) against the server flags used
 * before 3.2 and against ZGC: average FPS is the same within the noise, the slowest 1% of frames are a little better.
 */
function g1Flags(ramMb) {
  return [
    '-XX:+UseG1GC', '-XX:MaxGCPauseMillis=37', '-XX:+UnlockExperimentalVMOptions', '-XX:+DisableExplicitGC', '-XX:+AlwaysPreTouch', '-XX:+PerfDisableSharedMem',
    '-XX:G1NewSizePercent=23', '-XX:G1ReservePercent=20', '-XX:SurvivorRatio=32', '-XX:G1MixedGCCountTarget=3', `-XX:G1HeapRegionSize=${ramMb >= 8192 ? 16 : 8}M`,
  ];
}

/** Picks heap size and the flags that suit it. minMb: claim it all at the start when there's memory to spare. */
function recommend(total) {
  total = total || totalMb();
  const ramMb = recommendRam(total);
  return { ramMb, minMb: total >= 12000 ? ramMb : 1024, jvmArgs: g1Flags(ramMb).join(' '), gc: 'G1' };
}

/** What the game should actually launch with, honouring the auto toggle. */
function effective(settings, total, javaMajor = 21) {
  if (settings.autoJvm) { const r = recommend(total); return { ramMb: r.ramMb, minMb: r.minMb, jvmArgs: r.jvmArgs }; }
  // Hand-written flags from older setups may still carry -XX:+ZGenerational, which newer Java rejects.
  const args = javaMajor >= 23 ? String(settings.jvmArgs || '').replace(/\s*-XX:[+-]ZGenerational\b/g, '') : settings.jvmArgs;
  return { ramMb: settings.ramMb, minMb: Math.min(1024, settings.ramMb), jvmArgs: args };
}

module.exports = { totalMb, recommend, recommendRam, effective };
