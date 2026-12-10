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
let autoUpdater = null;
try { autoUpdater = require('electron-updater').autoUpdater; } catch { /* dev without the dep */ }

let win;
let updates = null;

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
    width: 1120,
    height: 700,
    minWidth: 940,
    minHeight: 600,
    frame: false,
    backgroundColor: '#0c0a0c',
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
handle('settings:openGameDir', () => shell.openPath(store.load().gameDir));

handle('account:get', () => auth.publicAccount());
handle('account:login', () => auth.login());
handle('account:logout', () => auth.logout());

handle('modules:get', () => mods.readModules(store.load().gameDir));
handle('modules:set', (name, enabled) => mods.setModule(store.load().gameDir, name, enabled));
handle('mods:performance', () => mods.PERFORMANCE);

handle('system:get', () => ({ totalMb: jvm.totalMb(), recommended: jvm.recommend() }));
handle('bench:run', () => hwinfo.analyze());

handle('presets:get', () => ({ list: presets.list(), selected: store.load().fpsPreset }));
handle('presets:apply', (key) => {
  const p = presets.PRESETS[key];
  if (!p) throw new Error('Unknown preset.');
  const s = store.load();
  presets.writeOptions(s.gameDir, p.options);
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
handle('modrinth:search', (opts) => modrinth.search(store.load().gameDir, store.load().mcVersion, opts || {}));
handle('modrinth:installed', () => modrinth.installed(store.load().gameDir));
handle('modrinth:install', (id) => modrinth.install(store.load().gameDir, store.load().mcVersion, id, (p) => send('modrinth:progress', p)));
handle('modrinth:uninstall', (id) => modrinth.uninstall(store.load().gameDir, id));
handle('cape:status', () => mods.capeStatus(store.load().gameDir));
handle('cape:redeem', (code) => mods.redeemCape(store.load().gameDir, code));
handle('cape:set', (wear) => mods.setCape(store.load().gameDir, wear));
handle('bg:has', () => mods.hasBackground(store.load().gameDir));
handle('bg:choose', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Images', extensions: ['png', 'jpg', 'jpeg'] }] });
  if (r.canceled || !r.filePaths[0]) return false;
  mods.setBackground(store.load().gameDir, r.filePaths[0]);
  return true;
});
handle('bg:clear', () => mods.clearBackground(store.load().gameDir));
handle('discord:getAppId', () => mods.getDiscordAppId(store.load().gameDir));
handle('discord:setAppId', (id) => mods.setDiscordAppId(store.load().gameDir, id));
handle('versions:get', () => ({ list: versions.list(), selected: store.load().mcVersion }));
handle('app:info', () => ({ version: app.getVersion(), mc: store.load().mcVersion, flowerBundled: !!mods.findBundledFlowerJar(store.load().mcVersion), flowerNative: versions.isFlowerNative(store.load().mcVersion), platform: process.platform }));

handle('game:launch', () => game.launch((type, payload) => {
  if (type === 'state' && payload === 'running' && store.load().closeOnLaunch) setTimeout(() => app.quit(), 1500);
  send('game:' + type, payload);
}));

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
  app.whenReady().then(createWindow);
  app.on('before-quit', () => { if (mcserver.isRunning()) mcserver.stop(); });
  app.on('window-all-closed', () => { if (!game.isRunning() || process.platform !== 'darwin') app.quit(); });
}
