'use strict';
const path = require('path');
const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const store = require('./src/store');
const auth = require('./src/auth');
const game = require('./src/game');
const mods = require('./src/mods');
const modrinth = require('./src/modrinth');
const versions = require('./src/versions');
const presets = require('./src/presets');
const mcserver = require('./src/server');
const skins = require('./src/skins');
const jvm = require('./src/jvm');
const hwinfo = require('./src/hwinfo');
const updater = require('./src/updater');
const instances = require('./src/instances');
const { getJson } = require('./src/net');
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
    backgroundColor: '#060a1f',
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
handle('cape:status', () => mods.capeStatus(inst()));
handle('cape:redeem', (code) => mods.redeemCape(inst(), code));
handle('cape:set', (wear) => mods.setCape(inst(), wear));
handle('bg:has', () => mods.hasBackground(inst()));
handle('bg:choose', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Images', extensions: ['png', 'jpg', 'jpeg'] }] });
  if (r.canceled || !r.filePaths[0]) return false;
  mods.setBackground(inst(), r.filePaths[0]);
  return true;
});
handle('bg:clear', () => mods.clearBackground(inst()));
handle('discord:getAppId', () => mods.getDiscordAppId(inst()));
handle('discord:setAppId', (id) => mods.setDiscordAppId(inst(), id));
handle('versions:get', () => ({ list: versions.list(), selected: store.load().mcVersion }));

/* ------------------------------- instances ------------------------------ */
handle('instances:list', () => instances.list(store.load()));
handle('instances:select', (id) => {
  if (!versions.has(id)) throw new Error(`Minecraft ${id} isn't available.`);
  const s = store.save({ mcVersion: id });
  instances.ensure(s, id);
  return { settings: s, list: instances.list(s) };
});
handle('instances:rename', (id, name) => {
  const names = { ...(store.load().instanceNames || {}) };
  const n = String(name || '').trim().slice(0, 40);
  if (n) names[id] = n; else delete names[id];
  store.save({ instanceNames: names });
  return instances.list(store.load());
});
handle('instances:worlds', (id) => instances.worlds(store.load(), id || store.load().mcVersion));
handle('instances:open', async (id, sub) => {
  const d = instances.ensure(store.load(), id || store.load().mcVersion);
  const p = sub ? path.join(d, sub) : d;
  await require('fs').promises.mkdir(p, { recursive: true });
  return shell.openPath(p);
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
    } catch (e) { console.error('[flower] migration', e); migrationReport = { error: friendly(e) }; }
    versions.refresh(getJson).then((added) => { if (added.length) send('versions:added', added); });
    createWindow();
  });
  app.on('before-quit', () => { if (mcserver.isRunning()) mcserver.stop(); });
  app.on('window-all-closed', () => { if (!game.isRunning() || process.platform !== 'darwin') app.quit(); });
}
