'use strict';
/*
 * Host a Minecraft server from the launcher.
 *
 * Downloads the server jar (vanilla from Mojang, or a runnable Fabric server jar
 * from the Fabric meta API), writes server.properties and eula.txt from the user's
 * config, then runs `java -jar <jar> nogui` as a child process. stdout/stderr stream
 * to the renderer's console, and commands typed there are piped to the server's stdin.
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const { app } = require('electron');
const net = require('./net');
const store = require('./store');
const upnp = require('./upnp');
const { ensureJava } = require('./java');

const MOJANG_MANIFEST = 'https://launchermeta.mojang.com/mc/game/version_manifest_v2.json';
const FABRIC_META = 'https://meta.fabricmc.net/v2';

let proc = null;              // the running java child process, or null
let state = 'stopped';        // stopped | installing | starting | running | stopping
let players = new Set();
let stopTimer = null;
let pub = null;               // last UPnP result: { mapped, externalIp, reachable, port, error }
let mappedPort = 0;           // port we opened on the router, so we can close it

function dir() {
  const c = store.load().serverConfig || {};
  return c.dir || path.join(app.getPath('userData'), 'server');
}
function jarPath() {
  const c = store.load().serverConfig || {};
  return path.join(dir(), c.type === 'fabric' ? 'fabric-server.jar' : 'server.jar');
}

/** Everything the renderer needs to paint the Server page. */
function status() {
  const c = store.load().serverConfig || {};
  return {
    state,
    installed: fs.existsSync(jarPath()),
    dir: dir(),
    version: c.mcVersion,
    type: c.type || 'vanilla',
    port: Number(c.port) || 25565,
    players: [...players],
    eulaAccepted: !!c.eulaAccepted,
    upnp: c.upnp !== false,
    public: pub,
  };
}

/* --------------------------- internet access --------------------------- */

/** Ask the router (UPnP) to forward the server port so friends outside the LAN can join. */
async function openToInternet(port, emit) {
  emit('log', '[flower] Opening the port on your router (UPnP)…');
  try {
    const r = await upnp.openPort({ port, description: 'Flower Client server' });
    mappedPort = port;
    const reachable = !!r.externalIp && !upnp.isPrivateIp(r.externalIp);
    pub = { mapped: true, externalIp: r.externalIp, reachable, port };
    if (reachable) emit('log', `[flower] Internet address ready: ${r.externalIp}:${port}`);
    else emit('log', `[warn] Router opened the port, but your public IP (${r.externalIp || 'unknown'}) looks like carrier-grade NAT. Friends outside your network may still not be able to join — a tunnel such as playit.gg would be needed.`);
  } catch (e) {
    pub = { mapped: false, port, error: e.message };
    emit('log', `[warn] Couldn't auto-open your router: ${e.message} Friends on your Wi-Fi can still join; for others, enable UPnP on your router or use a tunnel.`);
  }
  emit('public', pub);
}

async function closeInternet() {
  if (!mappedPort) return;
  const p = mappedPort; mappedPort = 0;
  try { await upnp.closePort(p); } catch { /* best-effort */ }
}

/* ----------------------------- jar install ----------------------------- */

async function vanillaServerUrl(mcVersion) {
  const manifest = await net.getJson(MOJANG_MANIFEST);
  const entry = manifest.versions.find((v) => v.id === mcVersion);
  if (!entry) throw new Error(`Minecraft ${mcVersion} was not found in Mojang's version list.`);
  const meta = await net.getJson(entry.url);
  if (!meta.downloads || !meta.downloads.server) throw new Error(`Mojang has no downloadable server for ${mcVersion}.`);
  return { url: meta.downloads.server.url, sha1: meta.downloads.server.sha1 };
}

async function fabricServerUrl(mcVersion) {
  const loaders = await net.getJson(`${FABRIC_META}/versions/loader/${mcVersion}`);
  const loader = (loaders.find((l) => l.loader && l.loader.stable) || loaders[0]);
  if (!loader) throw new Error(`Fabric has no loader for Minecraft ${mcVersion}.`);
  const installers = await net.getJson(`${FABRIC_META}/versions/installer`);
  const installer = (installers.find((i) => i.stable) || installers[0]);
  if (!installer) throw new Error('Fabric installer list was empty.');
  return { url: `${FABRIC_META}/versions/loader/${mcVersion}/${loader.loader.version}/${installer.version}/server/jar` };
}

/** Make sure the right server jar exists on disk; downloads it if missing or stale. */
async function ensureJar(emit) {
  const c = store.load().serverConfig || {};
  const mcVersion = c.mcVersion;
  if (!mcVersion) throw new Error('Choose a Minecraft version for the server first.');
  const jar = jarPath();
  const marker = path.join(dir(), `.installed-${c.type || 'vanilla'}-${mcVersion}`);
  if (fs.existsSync(jar) && fs.existsSync(marker)) return jar;

  await fs.promises.mkdir(dir(), { recursive: true });
  state = 'installing';
  emit('state', state);
  emit('log', `[flower] Downloading ${c.type === 'fabric' ? 'Fabric' : 'vanilla'} server for ${mcVersion}…`);
  const src = c.type === 'fabric' ? await fabricServerUrl(mcVersion) : await vanillaServerUrl(mcVersion);
  await net.download(src.url, jar, { sha1: src.sha1, onProgress: (p) => emit('progress', p) });
  // drop stale markers for other versions/types, then stamp this one
  for (const f of await fs.promises.readdir(dir())) if (f.startsWith('.installed-')) await fs.promises.rm(path.join(dir(), f), { force: true });
  await fs.promises.writeFile(marker, new Date().toISOString());
  emit('log', '[flower] Server files ready.');
  return jar;
}

/* --------------------------- config → files ---------------------------- */

const PROP_DEFAULTS = {
  motd: 'A Flower-hosted server',
  gamemode: 'survival',
  difficulty: 'normal',
  'max-players': 10,
  'online-mode': true,
  pvp: true,
  'white-list': false,
  'spawn-protection': 0,
  'view-distance': 10,
  'simulation-distance': 10,
  'level-name': 'world',
  'enable-command-block': false,
};

/** Merge the user's config into an existing server.properties (preserving unknown keys). */
async function writeProperties() {
  const c = store.load().serverConfig || {};
  const file = path.join(dir(), 'server.properties');
  const existing = {};
  try {
    for (const line of (await fs.promises.readFile(file, 'utf8')).split(/\r?\n/)) {
      const m = line.match(/^([^#=][^=]*)=(.*)$/);
      if (m) existing[m[1].trim()] = m[2];
    }
  } catch { /* first run — no file yet */ }

  const merged = {
    ...PROP_DEFAULTS,
    ...existing,
    motd: c.motd || PROP_DEFAULTS.motd,
    gamemode: c.gamemode || PROP_DEFAULTS.gamemode,
    difficulty: c.difficulty || PROP_DEFAULTS.difficulty,
    'max-players': Number(c.maxPlayers) || PROP_DEFAULTS['max-players'],
    'online-mode': c.onlineMode !== false,
    pvp: c.pvp !== false,
    'white-list': !!c.whitelist,
    'server-port': Number(c.port) || 25565,
    'query.port': Number(c.port) || 25565,
    'level-name': c.levelName || existing['level-name'] || 'world',
  };
  if (c.seed != null && String(c.seed).trim() !== '' && !existing['level-seed']) merged['level-seed'] = String(c.seed).trim();

  const body = '# Managed by Flower Client\n' +
    Object.entries(merged).map(([k, v]) => `${k}=${v}`).join('\n') + '\n';
  await fs.promises.writeFile(file, body);
}

async function writeEula(accepted) {
  await fs.promises.writeFile(path.join(dir(), 'eula.txt'),
    `# Minecraft EULA (https://aka.ms/MinecraftEULA)\neula=${accepted ? 'true' : 'false'}\n`);
}

/* ------------------------------ lifecycle ------------------------------ */

async function start(emit) {
  if (proc || state === 'running' || state === 'starting' || state === 'installing') {
    throw new Error('The server is already running.');
  }
  const s = store.load();
  const c = s.serverConfig || {};
  if (!c.eulaAccepted) throw new Error('You must accept the Minecraft EULA before starting a server.');

  const jar = await ensureJar(emit);
  await fs.promises.mkdir(dir(), { recursive: true });
  await writeEula(true);
  await writeProperties();

  const javaPath = await ensureJava(s.javaPath, () => {});
  const ramMb = Math.max(1024, Math.min(32768, Number(c.ramMb) || 2048));
  const args = [`-Xmx${ramMb}M`, `-Xms${Math.min(1024, ramMb)}M`, '-jar', path.basename(jar), 'nogui'];

  state = 'starting';
  players = new Set();
  pub = null;
  emit('state', state);
  emit('log', `[flower] Starting server: java ${args.join(' ')}`);

  proc = spawn(javaPath, args, { cwd: dir(), windowsHide: true });

  // In parallel with the JVM warming up, try to open the router port.
  if (c.upnp !== false) openToInternet(Number(c.port) || 25565, emit);
  else { pub = { mapped: false, port: Number(c.port) || 25565, disabled: true }; emit('public', pub); }

  const onLine = (buf) => String(buf).split(/\r?\n/).forEach((line) => {
    if (line === '') return;
    emit('log', line);
    if (/Done \([^)]*\)! For help/.test(line) && state !== 'running') { state = 'running'; emit('state', state); }
    let m = line.match(/\]:\s+(\w+) joined the game/);
    if (m) { players.add(m[1]); emit('players', [...players]); }
    m = line.match(/\]:\s+(\w+) left the game/);
    if (m) { players.delete(m[1]); emit('players', [...players]); }
  });
  proc.stdout.on('data', onLine);
  proc.stderr.on('data', onLine);
  proc.on('error', (e) => { emit('log', '[error] ' + e.message); });
  proc.on('close', (code) => {
    if (stopTimer) { clearTimeout(stopTimer); stopTimer = null; }
    proc = null;
    players = new Set();
    state = 'stopped';
    closeInternet();
    pub = null;
    emit('players', []);
    emit('public', null);
    emit('state', state);
    emit('log', `[flower] Server stopped${code ? ` (exit ${code})` : ''}.`);
  });
  return true;
}

/** Ask the server to stop gracefully (saves the world); force-kill if it hangs. */
function stop() {
  if (!proc) { state = 'stopped'; return false; }
  state = 'stopping';
  try { proc.stdin.write('stop\n'); } catch { /* already gone */ }
  if (stopTimer) clearTimeout(stopTimer);
  stopTimer = setTimeout(() => { if (proc) try { proc.kill(); } catch { /* ignore */ } }, 12000);
  return true;
}

/** Send a console command to a running server. */
function command(cmd) {
  if (!proc || state !== 'running') throw new Error('The server is not running.');
  const line = String(cmd || '').replace(/[\r\n]+/g, '');
  if (!line) return false;
  proc.stdin.write(line + '\n');
  return true;
}

/** First non-internal IPv4 address, for telling friends on the LAN how to connect. */
function localIp() {
  const ifaces = os.networkInterfaces();
  for (const list of Object.values(ifaces)) {
    for (const i of list || []) {
      if (i.family === 'IPv4' && !i.internal) return i.address;
    }
  }
  return '127.0.0.1';
}

function isRunning() { return !!proc; }

module.exports = { status, start, stop, command, localIp, isRunning, dir };
