'use strict';
const fs = require('fs');
const path = require('path');
const os = require('os');
const { app, safeStorage } = require('electron');
const versions = require('./versions');

function defaultGameDir() {
  if (process.platform === 'win32') return path.join(process.env.APPDATA || os.homedir(), '.flowerclient');
  if (process.platform === 'darwin') return path.join(os.homedir(), 'Library', 'Application Support', 'flowerclient');
  return path.join(os.homedir(), '.flowerclient');
}

const DEFAULTS = {
  mcVersion: versions.DEFAULT,
  ramMb: Math.min(4096, Math.max(2048, Math.floor(os.totalmem() / 1024 / 1024 / 4 / 512) * 512)),
  javaPath: '',
  gameDir: defaultGameDir(),
  width: 1280,
  height: 720,
  fullscreen: false,
  closeOnLaunch: false,
  performanceMods: {
    sodium: true, lithium: true, 'ferrite-core': true, immediatelyfast: true,
    badoptimizations: true, entityculling: true, ixeris: false, krypton: false,
  },
  fpsPreset: 'custom',
  // Flower 2.0
  menuBackground: 'aurora', // aurora | lagoon | bloom: behind the launcher and the in-game menus
  glass: 0.28,              // 0 = clear, 1 = frosted
  accent: 'petal',
  animatedBackground: true,
  instanceNames: {},
  migrated2: false,
  migrated3: false,
  seen3: false,
  seen31: false,
  seen40: false,
  nocturne: '',             // the version of the Nocturne pack that was put in place
  fps32: false,             // the presets were put right for 1.21.11
  boost: true,              // fast graphics card and processor priority on Windows
  // Flower 3
  profile: 'main',
  profiles: [{ id: 'main', name: 'Main' }], // { id, name, perf, lastPlayed, from }
  servers: [],                              // { name, address }
  lastLaunch: null,                         // { mods, files, load } in seconds
  seen2: false,
  autoJvm: true,
  bloomTheme: 'auto',
  jvmArgs: '-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200',
  server: '',          // address to connect to: "host" or "host:port"
  joinOnLaunch: false, // connect straight to `server` when the game opens
  // Config for a Minecraft server the user hosts from the launcher.
  serverConfig: {
    type: 'vanilla',   // 'vanilla' | 'fabric'
    mcVersion: versions.DEFAULT,
    ramMb: 2048,
    port: 25565,
    motd: 'A Flower-hosted server',
    gamemode: 'survival',
    difficulty: 'normal',
    maxPlayers: 10,
    onlineMode: true,
    pvp: true,
    whitelist: false,
    upnp: true,        // auto port-forward via the router so friends outside the LAN can join
    seed: '',
    levelName: 'world',
    dir: '',
    eulaAccepted: false,
  },
};

/**
 * Normalise a server address a user typed: drop any scheme/path, keep host[:port],
 * validate the port. Returns '' for anything unusable so a bad value can't break launch.
 */
function cleanServer(input) {
  let v = String(input == null ? '' : input).trim();
  if (!v) return '';
  v = v.replace(/^[a-z][a-z0-9+.-]*:\/\//i, '').replace(/\/.*$/, '').replace(/\s+/g, '');
  if (!v) return '';
  const m = v.match(/^(\[[0-9a-f:]+\]|[^:]+):(\d{1,5})$/i);
  if (m) {
    const port = Number(m[2]);
    if (port < 1 || port > 65535) return m[1];
    return port === 25565 ? m[1] : `${m[1]}:${port}`;
  }
  return v;
}

const file = () => path.join(app.getPath('userData'), 'settings.json');
const tokenFile = () => path.join(app.getPath('userData'), 'account.bin');

let cache = null;

function load() {
  if (cache) return cache;
  try {
    const raw = JSON.parse(fs.readFileSync(file(), 'utf8'));
    cache = { ...DEFAULTS, ...raw, servers: Array.isArray(raw.servers) ? raw.servers : [], performanceMods: { ...DEFAULTS.performanceMods, ...(raw.performanceMods || {}) }, serverConfig: { ...DEFAULTS.serverConfig, ...(raw.serverConfig || {}) } };
  } catch {
    cache = { ...DEFAULTS };
  }
  cache.mcVersion = versions.resolve(cache.mcVersion);
  return cache;
}

function save(patch) {
  const next = { ...load(), ...patch };
  if (patch.performanceMods) next.performanceMods = { ...load().performanceMods, ...patch.performanceMods };
  if (patch.serverConfig) {
    const sc = { ...load().serverConfig, ...patch.serverConfig };
    sc.type = sc.type === 'fabric' ? 'fabric' : 'vanilla';
    sc.mcVersion = versions.resolve(sc.mcVersion);
    sc.ramMb = Math.max(1024, Math.min(32768, Number(sc.ramMb) || 2048));
    sc.port = Math.max(1, Math.min(65535, Number(sc.port) || 25565));
    sc.maxPlayers = Math.max(1, Math.min(1000, Number(sc.maxPlayers) || 10));
    sc.onlineMode = !!sc.onlineMode;
    sc.pvp = !!sc.pvp;
    sc.whitelist = !!sc.whitelist;
    sc.upnp = sc.upnp !== false;
    sc.eulaAccepted = !!sc.eulaAccepted;
    sc.motd = String(sc.motd || '').slice(0, 120);
    next.serverConfig = sc;
  }
  next.mcVersion = versions.resolve(next.mcVersion);
  next.ramMb = Math.max(1024, Math.min(32768, Number(next.ramMb) || DEFAULTS.ramMb));
  next.width = Math.max(640, Number(next.width) || 1280);
  next.height = Math.max(480, Number(next.height) || 720);
  next.server = cleanServer(next.server);
  next.joinOnLaunch = !!next.joinOnLaunch && !!next.server;
  if (!['aurora', 'lagoon', 'bloom'].includes(next.menuBackground)) next.menuBackground = 'aurora';
  next.glass = Math.max(0, Math.min(1, Number(next.glass)));
  if (!Number.isFinite(next.glass)) next.glass = 0.28;
  if (!Array.isArray(next.profiles) || !next.profiles.some((p) => p.id === 'main')) next.profiles = [{ id: 'main', name: 'Main' }, ...(Array.isArray(next.profiles) ? next.profiles : [])];
  if (!next.profiles.some((p) => p.id === next.profile)) next.profile = 'main';
  next.servers = (Array.isArray(next.servers) ? next.servers : []).map((x) => ({ name: String(x.name || '').trim().slice(0, 40), address: cleanServer(x.address) })).filter((x) => x.address).slice(0, 50);
  if (!next.gameDir) next.gameDir = DEFAULTS.gameDir;
  cache = next;
  fs.mkdirSync(path.dirname(file()), { recursive: true });
  fs.writeFileSync(file(), JSON.stringify(next, null, 2));
  return next;
}

/** Account = { profile: {id,name}, refresh } — encrypted with the OS keychain when available. */
function saveAccount(acc) {
  const json = Buffer.from(JSON.stringify(acc));
  const data = safeStorage.isEncryptionAvailable() ? Buffer.concat([Buffer.from('E1'), safeStorage.encryptString(json.toString())]) : Buffer.concat([Buffer.from('P1'), json]);
  fs.mkdirSync(path.dirname(tokenFile()), { recursive: true });
  fs.writeFileSync(tokenFile(), data, { mode: 0o600 });
}

function loadAccount() {
  try {
    const buf = fs.readFileSync(tokenFile());
    const tag = buf.subarray(0, 2).toString();
    const body = buf.subarray(2);
    const text = tag === 'E1' ? safeStorage.decryptString(body) : body.toString();
    return JSON.parse(text);
  } catch {
    return null;
  }
}

function clearAccount() { fs.rmSync(tokenFile(), { force: true }); }

module.exports = { cleanServer, load, save, saveAccount, loadAccount, clearAccount, DEFAULTS };
