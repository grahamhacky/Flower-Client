'use strict';
const fs = require('fs');
const { Client } = require('minecraft-launcher-core');
const store = require('./store');
const auth = require('./auth');
const { ensureJava } = require('./java');
const { ensureFabric } = require('./fabric');
const { syncMods } = require('./mods');
const versions = require('./versions');
const jvm = require('./jvm');
const boost = require('./boost');
const path = require('path');
const instances = require('./instances');

const MC_VERSION = versions.DEFAULT;
let running = null;

/** Weighted stages so the progress bar moves smoothly across the whole launch. */
const STAGES = { auth: [0, 0.04], java: [0.04, 0.2], fabric: [0.2, 0.24], mods: [0.24, 0.36], game: [0.36, 1] };

/** Split a stored "host" / "host:port" address into { host, port }. Null if unusable. */
function parseServer(addr) {
  const v = String(addr || '').trim();
  if (!v) return null;
  const m = v.match(/^(\[[0-9a-fA-F:]+\]|[^:]+):(\d{1,5})$/);
  let host = v, port = 25565;
  if (m) { host = m[1]; port = Number(m[2]); }
  host = host.replace(/^\[|\]$/g, '').trim();
  if (!host || port < 1 || port > 65535) return null;
  return { host, port };
}

/**
 * Game-side args that make Minecraft connect to a self-hosted server on launch.
 * Modern versions (1.20+) use --quickPlayMultiplayer; older ones use --server/--port.
 */
function serverLaunchArgs(s, mcVersion) {
  if (!s.joinOnLaunch) return { args: [], target: '' };
  const sv = parseServer(s.server);
  if (!sv) return { args: [], target: '' };
  const target = sv.port === 25565 ? sv.host : `${sv.host}:${sv.port}`;
  if (versions.supportsQuickPlay(mcVersion)) return { args: ['--quickPlayMultiplayer', target], target };
  return { args: ['--server', sv.host, '--port', String(sv.port)], target };
}

async function launch(emit, opts = {}) {
  if (running) throw new Error('Minecraft is already running.');
  const s = store.load();
  const mcVersion = versions.resolve(s.mcVersion);
  const progress = (stage, p, text) => {
    const [a, b] = STAGES[stage];
    emit('progress', { pct: a + (b - a) * Math.max(0, Math.min(1, p)), text });
  };

  progress('auth', 0, 'Signing in');
  const authorization = await auth.authorization();
  progress('auth', 1, 'Signed in');

  await fs.promises.mkdir(s.gameDir, { recursive: true });
  const instanceDir = instances.ensure(s);
  const javaMajor = versions.javaFor(mcVersion);
  const javaPath = await ensureJava(s.javaPath, progress, javaMajor);
  emit('log', `[flower] graphics card: ${await boost.gpu(javaPath, s.boost !== false)}`);
  const custom = await ensureFabric(s.gameDir, mcVersion, progress);
  const tMods = Date.now();
  const warnings = await syncMods(instanceDir, mcVersion, s.performanceMods, progress);
  warnings.forEach((w) => emit('log', '[warn] ' + w));
  if (warnings.updated && warnings.updated.length) emit('updated', warnings.updated);
  if (warnings.parked && warnings.parked.length) emit('parked', warnings.parked);
  const time = { mods: (Date.now() - tMods) / 1000 }, tFiles = Date.now();

  const launcher = new Client();
  running = launcher;
  let lastPct = 0;

  const tail = [];
  const keep = (line) => { tail.push(line); if (tail.length > 80) tail.shift(); };
  launcher.on('debug', (m) => { keep(String(m)); emit('log', String(m)); });
  launcher.on('data', (m) => { const l = String(m).trimEnd(); keep(l); emit('log', l); });
  launcher.on('progress', (e) => {
    if (!e || !e.total) return;
    const p = e.task / e.total;
    const kind = { assets: 'Downloading assets', natives: 'Preparing natives', classes: 'Downloading libraries', 'assets-copy': 'Copying assets' }[e.type] || 'Downloading game files';
    lastPct = Math.max(lastPct, p * 0.95);
    progress('game', lastPct, `${kind}  ${e.task}/${e.total}`);
  });
  launcher.on('download-status', () => {});

  let started = false;
  launcher.on('data', (m) => {
    if (time.at && !time.load && String(m).includes('[flower] title ready')) {
      time.load = (Date.now() - time.at) / 1000;
      store.save({ lastLaunch: { mods: time.mods, files: time.files, load: time.load } });
      emit('timed', store.load().lastLaunch);
    }
    if (!started) { started = true; progress('game', 1, 'Game running'); emit('state', 'running'); }
  });
  launcher.on('close', (code) => {
    running = null;
    emit('state', 'closed');
    // 1.x only reported a bad exit before the game had started; a crash mid-game vanished silently.
    if (code !== 0 && code !== null && code !== undefined) {
      const report = crashReport(code, tail, instanceDir, mcVersion);
      emit('crash', report);
      emit('log', `[flower] Minecraft exited with code ${code}. Saved ${report.file}`);
    }
  });

  progress('game', 0, 'Preparing Minecraft ' + mcVersion);
  const mem = jvm.effective(s, jvm.totalMb(), javaMajor);
  let server = serverLaunchArgs(opts.server ? { joinOnLaunch: true, server: opts.server } : s, mcVersion);
  // Opening a world from the launcher's "Jump back in" goes straight into it (1.20+).
  if (opts.world && versions.supportsQuickPlay(mcVersion)) server = { args: ['--quickPlaySingleplayer', String(opts.world)], target: '' };
  if (server.target) emit('log', `[flower] Joining server on launch: ${server.target}`);
  const proc = await launcher.launch({
    authorization,
    root: s.gameDir,
    // Shared downloads stay in gameDir; mods, worlds and settings live in the instance.
    version: { number: mcVersion, type: 'release', custom },
    memory: { max: `${mem.ramMb}M`, min: `${mem.minMb}M` },
    javaPath,
    customArgs: String(mem.jvmArgs || '').split(/\s+/).filter(Boolean),
    customLaunchArgs: server.args,
    window: s.fullscreen ? { fullscreen: true } : { width: s.width, height: s.height },
    overrides: { maxSockets: 8, detached: false, gameDirectory: instanceDir },
  });
  if (!proc) { running = null; throw new Error('Minecraft failed to start. Check the log for details.'); }
  if (s.boost !== false) boost.priority(proc.pid);
  time.at = Date.now();
  time.files = (time.at - tFiles) / 1000;
  store.save({ profiles: store.load().profiles.map((p) => (p.id === s.profile ? { ...p, lastPlayed: Date.now() } : p)) });
  emit('state', 'starting');
  return true;
}

const WIN_CODES = {
  '-1073741819': 'Java hit an access violation (0xC0000005)',
  '3221225477': 'Java hit an access violation (0xC0000005)',
  '-1073740791': 'Java stopped itself after a native crash (0xC0000409)',
  '3221226505': 'Java stopped itself after a native crash (0xC0000409)',
  '-1073740940': 'Java ran out of native memory (0xC0000374)',
};

/** Explains a crash in plain words and saves the last lines of the log next to the instance. */
function crashReport(code, tail, instanceDir, mcVersion) {
  const text = tail.join('\n');
  let cause = WIN_CODES[String(code)] || `Minecraft exited with code ${code}`;
  let hint = 'Open the log to see the last thing the game did before it closed.';
  if (/OpenAL|SoundEngine|Sound engine|audio device/i.test(text)) hint = 'It crashed while starting sound. Bluetooth headphones (especially AirPods) are a known trigger: switch Windows to speakers or wired headphones and try again.';
  else if (/OutOfMemoryError|Java heap space/i.test(text)) hint = 'The game ran out of memory. Raise memory in Settings, or turn on automatic memory.';
  else if (/Mixin apply|MixinApplyError|Incompatible mod set|requires/i.test(text)) hint = 'A mod is not compatible with this version. Turn off the mod you added most recently in the Mods tab.';
  else if (/Unrecognized VM option|Could not create the Java Virtual Machine/i.test(text)) hint = 'Java rejected one of the launch flags. Turn on automatic memory and Java flags in Settings.';
  let file = '';
  try {
    const dir = path.join(instanceDir, 'logs');
    fs.mkdirSync(dir, { recursive: true });
    file = path.join(dir, `flower-crash-${new Date().toISOString().replace(/[:.]/g, '-')}.txt`);
    fs.writeFileSync(file, `Flower crash report\nMinecraft ${mcVersion}\nExit code ${code}\n${cause}\n\n${hint}\n\n--- last lines ---\n${text}\n`);
  } catch { /* best effort */ }
  return { code, cause, hint, file, tail: tail.slice(-30) };
}

module.exports = { crashReport, launch, isRunning: () => !!running, MC_VERSION };
