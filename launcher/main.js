'use strict';
const path = require('path');
const { app, BrowserWindow, ipcMain, dialog, shell, clipboard, nativeImage } = require('electron');
const fsp = require('fs').promises;
const store = require('./src/store');
const auth = require('./src/auth');
const game = require('./src/game');
const mods = require('./src/mods');
const modrinth = require('./src/modrinth');
const versions = require('./src/versions');
const presets = require('./src/presets');
const packs = require('./src/packs');
let packNews = null; // what happened to Nocturne at this start, told once
const mcserver = require('./src/server');
const skins = require('./src/skins');
const jvm = require('./src/jvm');
const hwinfo = require('./src/hwinfo');
const updater = require('./src/updater');
const instances = require('./src/instances');
const modpack = require('./src/modpack');
const pinger = require('./src/ping');
const gallery = require('./src/gallery');
/** The folder the game uses for the selected version: its mods, worlds and settings. */
const inst = () => instances.ensure(store.load());
let autoUpdater = null;
try { autoUpdater = require('electron-updater').autoUpdater; } catch { /* dev without the dep */ }

let win;
let updates = null;
let migrationReport = null;

const AUTH_ERRORS = {
  'error.gui.closed': 'Sign-in window was closed.',
  'error.auth.xsts.userNotFound': 'This Microsoft account has no Xbox profile. Sign in at minecraft.net once, then try again.',
  'error.auth.xsts.child': 'Child accounts need to be added to a family by an adult first.',
  'error.auth.minecraft.profile': 'This account does not own Minecraft: Java Edition.',
};
const friendly = (e) => {
  let msg;
  if (typeof e === 'string') msg = e;
  else if (e && e.message) msg = e.message;
  else if (e && e.ts) msg = e.ts;
  else { try { msg = JSON.stringify(e); } catch { msg = String(e); } }
  console.error('[flower]', e);
  return AUTH_ERRORS[msg] || msg;
};

function createWindow() {
  win = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 1280,
    minHeight: 740,
    frame: false,
    backgroundColor: '#08080b',
    show: false,
    title: 'Flower Client',
    icon: path.join(__dirname, 'build', 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true },
  });
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.once('ready-to-show', () => {
    win.show();
    setTimeout(() => {
      updates = updater.createUpdater({
        send,
        isPackaged: app.isPackaged,
        updater: autoUpdater,
        log: (m) => send('game:log', '[update] ' + m),
      });
      updates.init();
    }, 2500);
  });
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https:\/\//.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });
  win.on('maximize', () => send('window:maximized', true));
  win.on('unmaximize', () => send('window:maximized', false));
}

auth.setLogger((line) => send('game:log', line));

function send(channel, payload) { if (win && !win.isDestroyed()) win.webContents.send(channel, payload); }

const handle = (channel, fn) => ipcMain.handle(channel, async (_e, ...args) => {
  try { return { ok: true, data: await fn(...args) }; } catch (e) { return { ok: false, error: friendly(e) }; }
});

handle('settings:get', () => store.load());
handle('settings:set', (patch) => store.save(patch || {}));
handle('settings:pickFolder', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'createDirectory'] });
  return r.canceled ? null : r.filePaths[0];
});
handle('settings:pickJava', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: process.platform === 'win32' ? [{ name: 'Java', extensions: ['exe'] }] : [] });
  return r.canceled ? null : r.filePaths[0];
});
handle('settings:openGameDir', () => shell.openPath(inst()));

handle('account:get', () => auth.publicAccount());
handle('account:login', () => auth.login());
handle('account:logout', () => auth.logout());

handle('modules:get', () => mods.readModules(inst()));
handle('modules:set', (name, enabled) => mods.setModule(inst(), name, enabled));
handle('mods:performance', () => mods.PERFORMANCE);

handle('system:get', () => ({ totalMb: jvm.totalMb(), recommended: jvm.recommend() }));
handle('bench:run', () => hwinfo.analyze());

handle('nocturne:get', () => { const r = { here: !!packs.bundled(), on: packs.isOn(inst()), version: packs.VERSION, news: packNews }; packNews = null; return r; });
handle('nocturne:set', (on) => {
  if (game.isRunning()) throw new Error('Close Minecraft first. It saves its own list of packs when it closes. You can also switch packs in game, under Options, Resource Packs.');
  return packs.set(inst(), !!on);
});

handle('presets:get', () => ({ list: presets.list(), selected: store.load().fpsPreset }));
handle('presets:apply', (key) => {
  const p = presets.PRESETS[key];
  if (!p) throw new Error('Unknown preset.');
  const s = store.load();
  presets.writeOptions(inst(), p.options);
  const settings = store.save({ performanceMods: p.perf, fpsPreset: key });
  return { selected: key, settings };
});

handle('skins:current', async () => {
  const t = await auth.mcToken();
  if (!t) throw new Error('Sign in first to manage your skin.');
  return skins.current(t);
});
handle('skins:choose', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Choose a skin PNG', properties: ['openFile'], filters: [{ name: 'Skin PNG', extensions: ['png'] }] });
  if (r.canceled) return null;
  const p = r.filePaths[0];
  const buf = await require('fs').promises.readFile(p);
  return { path: p, texture: 'data:image/png;base64,' + buf.toString('base64') };
});
handle('skins:apply', async (filePath, variant) => {
  const t = await auth.mcToken();
  if (!t) throw new Error('Sign in first to change your skin.');
  return skins.apply(t, filePath, variant);
});
handle('skins:reset', async () => {
  const t = await auth.mcToken();
  if (!t) throw new Error('Sign in first.');
  return skins.reset(t);
});
handle('modrinth:search', (opts) => modrinth.search(inst(), store.load().mcVersion, opts || {}));
handle('modrinth:installed', () => modrinth.installed(inst()));
handle('modrinth:install', (id, opts) => modrinth.install(inst(), store.load().mcVersion, id, (p) => send('modrinth:progress', p), opts || {}));
handle('modrinth:project', (id) => modrinth.project(inst(), store.load().mcVersion, id));
handle('modrinth:categories', (type) => modrinth.categories(type));
handle('modrinth:uninstall', (id) => modrinth.uninstall(inst(), id));

/**
 * Presets before 3.2 wrote settings that 1.21.11 ignores, so most of them never took effect. Puts those right in every
 * setup that uses a preset, and turns Entity Culling on where the mods are still the ones Flower picked.
 */
function fixSpeed() {
  const s = store.load(), was = { sodium: true, lithium: true, 'ferrite-core': true, immediatelyfast: true, badoptimizations: true, entityculling: false, krypton: false };
  const picked = (perf, key) => !perf || presets.PRESETS[key] || Object.entries(was).every(([k, v]) => !!perf[k] === v);
  const next = (perf, key) => (presets.PRESETS[key] ? { ...presets.PRESETS[key].perf } : picked(perf, key) ? { ...perf, entityculling: true } : perf);
  for (const p of s.profiles) {
    const key = p.id === s.profile ? s.fpsPreset : p.preset;
    if (presets.PRESETS[key]) try { presets.repair(instances.dir(s, p.id), key); } catch (e) { console.error('preset repair', e.message); }
  }
  store.save({ fps32: true, performanceMods: next(s.performanceMods, s.fpsPreset), profiles: s.profiles.map((p) => (p.perf ? { ...p, perf: next(p.perf, p.preset) } : p)) });
}

/* -------------------------------- profiles ------------------------------ */
const profileList = () => { const s = store.load(); return { list: instances.list(s), selected: s.profile, settings: s }; };
/** The performance toggles belong to the profile: put the current ones away and bring the next one's out. */
function useProfile(id, profiles) {
  const s = store.load();
  const list = (profiles || s.profiles).map((p) => (p.id === s.profile ? { ...p, perf: { ...s.performanceMods }, preset: s.fpsPreset } : p));
  const next = list.find((p) => p.id === id);
  if (!next) throw new Error('That profile no longer exists.');
  store.save({ profiles: list, profile: id, performanceMods: next.perf || s.performanceMods, fpsPreset: next.preset || 'custom' });
  instances.ensure(store.load());
  return profileList();
}
const notPlaying = () => { if (game.isRunning()) throw new Error('Close Minecraft first.'); };
handle('profiles:list', profileList);
handle('profiles:use', (id) => { notPlaying(); return useProfile(id); });
handle('profiles:create', (o) => { notPlaying(); const r = instances.create(store.load(), { name: o && o.name, copyFrom: o && o.copyFrom }); return useProfile(r.profile.id, r.profiles); });
handle('profiles:rename', (id, name) => { const s = store.load(); store.save({ profiles: s.profiles.map((p) => (p.id === id ? { ...p, name: instances.cleanName(s, name, id) } : p)) }); return profileList(); });
handle('profiles:remove', async (id) => {
  notPlaying();
  if (store.load().profile === id) useProfile('main');
  const d = instances.detach(store.load(), id);
  try { await shell.trashItem(d); } catch { /* no bin on this drive: the folder just stays */ }
  store.save({ profiles: store.load().profiles.filter((p) => p.id !== id) });
  return profileList();
});
handle('profiles:code', (id) => { const c = instances.shareCode(store.load(), id); clipboard.writeText(c); return c.length; });
handle('profiles:import', async (code) => {
  notPlaying();
  const c = instances.readCode(code), perf = Object.fromEntries(Object.keys(mods.PERFORMANCE).map((k) => [k, c.perf.includes(k)]));
  const r = instances.create(store.load(), { name: c.name, perf });
  const out = useProfile(r.profile.id, r.profiles);
  if (c.hud) { const f = path.join(inst(), 'config', 'flowerclient', 'modules.json'); await fsp.mkdir(path.dirname(f), { recursive: true }); await fsp.writeFile(f, JSON.stringify(c.hud)); }
  const missed = [];
  for (let i = 0; i < c.mods.length; i++) {
    send('pack:progress', { text: `Mod ${i + 1} of ${c.mods.length}`, pct: i / c.mods.length });
    try { await modrinth.install(inst(), instances.MC, c.mods[i][0], () => {}, { versionId: c.mods[i][1] }); } catch { missed.push(c.mods[i][0]); }
  }
  return { ...profileList(), name: r.profile.name, mods: c.mods.length - missed.length, missed: missed.length, first: out.selected };
});
let packBusy = false;
async function installPack(get) {
  notPlaying();
  if (packBusy) throw new Error('A modpack is already installing.');
  packBusy = true;
  let made = null, file = null;
  try {
    const p = await get();
    file = p.temp ? p.file : null;
    const s = store.load();
    made = instances.create(s, { name: p.title, from: 'modpack' });
    // the list is only saved once everything is in, so a failed install leaves no half profile behind
    const n = await modpack.unpack(p.file, instances.dir({ ...s, profiles: made.profiles }, made.profile.id), ({ done, total }) => send('pack:progress', { id: p.id, text: `${done} of ${total} files`, pct: total ? done / total : 1 }));
    useProfile(made.profile.id, made.profiles);
    return { ...profileList(), name: made.profile.name, files: n };
  } catch (e) {
    if (made) { const s = { ...store.load(), profiles: made.profiles }; try { await fsp.rm(instances.detach(s, made.profile.id), { recursive: true, force: true }); } catch { /* leftovers are harmless */ } }
    throw e;
  } finally { packBusy = false; if (file) fsp.rm(path.dirname(file), { recursive: true, force: true }).catch(() => {}); }
}
handle('pack:install', (id) => installPack(async () => { send('pack:progress', { id, text: 'Getting the pack', pct: 0 }); return { ...(await modpack.fetchPack(id, () => {})), id, temp: true }; }));
handle('pack:file', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Choose a modpack', properties: ['openFile'], filters: [{ name: 'Modrinth pack', extensions: ['mrpack'] }] });
  if (r.canceled || !r.filePaths[0]) return null;
  return installPack(async () => ({ file: r.filePaths[0], title: path.basename(r.filePaths[0], '.mrpack'), id: '' }));
});
handle('folders:open', async (sub) => {
  if (sub && !/^(mods|saves|config|screenshots|resourcepacks|shaderpacks|logs)$/.test(sub)) throw new Error('No such folder.');
  const p = sub ? path.join(inst(), sub) : inst();
  await fsp.mkdir(p, { recursive: true });
  return shell.openPath(p);
});
handle('worlds:list', () => instances.worlds(store.load()));

/* ----------------------------- saved servers ---------------------------- */
handle('servers:save', (list) => store.save({ servers: list }).servers);
handle('servers:ping', (address) => pinger.ping(address));

/* --------------------------------- gallery ------------------------------ */
const shotFile = (n) => gallery.file(store.load(), n);
handle('gallery:list', () => gallery.list(store.load()));
handle('gallery:thumb', (n) => { const i = nativeImage.createFromPath(shotFile(n)); if (i.isEmpty()) throw new Error('Not an image.'); return 'data:image/jpeg;base64,' + i.resize({ width: 260, quality: 'good' }).toJPEG(78).toString('base64'); });
handle('gallery:full', async (n) => 'data:image/png;base64,' + (await fsp.readFile(shotFile(n))).toString('base64'));
handle('gallery:copy', (n) => { const i = nativeImage.createFromPath(shotFile(n)); if (i.isEmpty()) throw new Error('Not an image.'); clipboard.writeImage(i); return true; });
handle('gallery:trash', (n) => shell.trashItem(shotFile(n)));
handle('gallery:show', (n) => shell.showItemInFolder(shotFile(n)));
handle('gallery:saveText', async (name, dataUrl) => {
  const m = String(dataUrl).match(/^data:image\/png;base64,([A-Za-z0-9+/=]+)$/);
  if (!m) throw new Error('Nothing to save.');
  const r = await dialog.showSaveDialog(win, { title: 'Save text art', defaultPath: path.join(app.getPath('pictures'), String(name).replace(/\.png$/i, '').replace(/[^\w. -]/g, '') + ' text art.png'), filters: [{ name: 'PNG', extensions: ['png'] }] });
  if (r.canceled || !r.filePath) return false;
  await fsp.writeFile(r.filePath, Buffer.from(m[1], 'base64'));
  return true;
});
handle('mods:status', () => { const s = store.load(); return mods.perfStatus(inst(), s.mcVersion, s.performanceMods); });
handle('migration:get', () => migrationReport);
handle('app:info', () => ({ version: app.getVersion(), mc: store.load().mcVersion, flowerBundled: !!mods.findBundledFlowerJar(store.load().mcVersion), flowerNative: mods.hasFlowerJar(store.load().mcVersion), platform: process.platform }));

handle('game:launch', (opts) => game.launch((type, payload) => {
  if (type === 'state' && payload === 'running' && store.load().closeOnLaunch) setTimeout(() => app.quit(), 1500);
  send('game:' + type, payload);
}, opts || {}));
handle('game:openLog', (file) => shell.showItemInFolder(file));

/* ----------------------------- hosted server ---------------------------- */
const emitServer = (type, payload) => send('server:' + type, payload);
handle('server:status', () => mcserver.status());
handle('server:config', (patch) => { store.save({ serverConfig: patch || {} }); return mcserver.status(); });
handle('server:start', () => mcserver.start(emitServer));
handle('server:stop', () => mcserver.stop());
handle('server:command', (cmd) => mcserver.command(cmd));
handle('server:localIp', () => mcserver.localIp());
handle('server:openFolder', async () => { await require('fs').promises.mkdir(mcserver.dir(), { recursive: true }); return shell.openPath(mcserver.dir()); });
handle('server:pickFolder', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'createDirectory'] });
  if (r.canceled || !r.filePaths[0]) return null;
  store.save({ serverConfig: { dir: r.filePaths[0] } });
  return r.filePaths[0];
});

const updaterOrThrow = () => {
  if (!updates) throw new Error('The updater is still starting up. Try again in a moment.');
  return updates;
};
handle('update:check', () => updaterOrThrow().check());
handle('update:state', () => updaterOrThrow().snapshot());
handle('update:download', () => updaterOrThrow().download());
handle('update:install', () => updaterOrThrow().install());

ipcMain.on('window:minimize', () => win && win.minimize());
ipcMain.on('window:maximize', () => win && (win.isMaximized() ? win.unmaximize() : win.maximize()));
ipcMain.on('window:close', () => win && win.close());

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus(); } });
  app.whenReady().then(() => {
    try {
      const s = store.load();
      if (!s.migrated2) { migrationReport = instances.migrate(s); store.save({ migrated2: true }); }
      if (!store.load().migrated3) { const r = instances.migrate3(store.load()); if (r) migrationReport = { ...(migrationReport || {}), ...r }; store.save({ migrated3: true }); }
      if (!store.load().fps32) fixSpeed();
    } catch (e) { console.error('[flower] migration', e); migrationReport = { error: friendly(e) }; }
    try {
      const now = store.load();
      packNews = packs.place([instances.ensure(now, 'main'), ...instances.profiles(now).filter((p) => p.id !== 'main').map((p) => instances.dir(now, p.id)).filter((d) => require('fs').existsSync(d))], now.nocturne);
      if (packNews) store.save({ nocturne: packs.VERSION });
    } catch (e) { console.error('[flower] nocturne', e); } // a texture pack is never worth not starting for
    createWindow();
  });
  app.on('before-quit', () => { if (mcserver.isRunning()) mcserver.stop(); });
  app.on('window-all-closed', () => { if (!game.isRunning() || process.platform !== 'darwin') app.quit(); });
}
