'use strict';
const { contextBridge, ipcRenderer } = require('electron');

const call = async (channel, ...args) => {
  const r = await ipcRenderer.invoke(channel, ...args);
  if (!r.ok) throw new Error(r.error);
  return r.data;
};
const on = (channel, cb) => {
  const fn = (_e, payload) => cb(payload);
  ipcRenderer.on(channel, fn);
  return () => ipcRenderer.removeListener(channel, fn);
};

contextBridge.exposeInMainWorld('flower', {
  settings: { get: () => call('settings:get'), set: (p) => call('settings:set', p), pickFolder: () => call('settings:pickFolder'), pickJava: () => call('settings:pickJava'), openGameDir: () => call('settings:openGameDir') },
  account: { get: () => call('account:get'), login: () => call('account:login'), logout: () => call('account:logout') },
  modules: { get: () => call('modules:get'), set: (n, e) => call('modules:set', n, e), performance: () => call('mods:performance') },
  presets: { get: () => call('presets:get'), apply: (k) => call('presets:apply', k) },
  system: { get: () => call('system:get') },
  bench: { run: () => call('bench:run') },
  music: {
    get: () => call('music:get'),
    connectSpotify: (id) => call('music:connectSpotify', id),
    connectLastfm: (u, k) => call('music:connectLastfm', u, k),
    showLyrics: (on) => call('music:showLyrics', on),
    disconnect: () => call('music:disconnect'),
  },
  skins: { current: () => call('skins:current'), choose: () => call('skins:choose'), apply: (p, v) => call('skins:apply', p, v), reset: () => call('skins:reset') },
  app: { info: () => call('app:info') },
  versions: { get: () => call('versions:get') },
  cape: { status: () => call('cape:status'), redeem: (c) => call('cape:redeem', c), set: (w) => call('cape:set', w) },
  background: { has: () => call('bg:has'), choose: () => call('bg:choose'), clear: () => call('bg:clear') },
  discord: { getAppId: () => call('discord:getAppId'), setAppId: (id) => call('discord:setAppId', id) },
  modrinth: {
    search: (opts) => call('modrinth:search', opts),
    installed: () => call('modrinth:installed'),
    install: (id) => call('modrinth:install', id),
    uninstall: (id) => call('modrinth:uninstall', id),
    onProgress: (cb) => on('modrinth:progress', cb),
  },
  game: {
    launch: () => call('game:launch'),
    onProgress: (cb) => on('game:progress', cb),
    onState: (cb) => on('game:state', cb),
    onLog: (cb) => on('game:log', cb),
    onError: (cb) => on('game:error', cb),
  },
  updater: {
    download: () => call('update:download'),
    install: () => call('update:install'),
    onAvailable: (cb) => on('update:available', cb),
    onProgress: (cb) => on('update:progress', cb),
    onReady: (cb) => on('update:ready', cb),
  },
  window: {
    minimize: () => ipcRenderer.send('window:minimize'),
    maximize: () => ipcRenderer.send('window:maximize'),
    close: () => ipcRenderer.send('window:close'),
    onMaximized: (cb) => on('window:maximized', cb),
  },
});
