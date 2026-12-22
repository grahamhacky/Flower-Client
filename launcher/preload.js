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
  modules: { get: () => call('modules:get'), set: (n, e) => call('modules:set', n, e), style: (k) => call('modules:style', k), performance: () => call('mods:performance'), status: () => call('mods:status') },
  presets: { get: () => call('presets:get'), apply: (k) => call('presets:apply', k) },
  system: { get: () => call('system:get') },
  bench: { run: () => call('bench:run') },
  skins: { current: () => call('skins:current'), choose: () => call('skins:choose'), apply: (p, v) => call('skins:apply', p, v), reset: () => call('skins:reset') },
  app: { info: () => call('app:info') },
  profiles: {
    list: () => call('profiles:list'), use: (id) => call('profiles:use', id), create: (o) => call('profiles:create', o),
    rename: (id, n) => call('profiles:rename', id, n), remove: (id) => call('profiles:remove', id),
    code: (id) => call('profiles:code', id), import: (c) => call('profiles:import', c),
  },
  packs: { install: (id) => call('pack:install', id), file: () => call('pack:file'), onProgress: (cb) => on('pack:progress', cb) },
  folders: { open: (sub) => call('folders:open', sub) },
  worlds: { list: () => call('worlds:list') },
  servers: { save: (l) => call('servers:save', l), ping: (a) => call('servers:ping', a) },
  gallery: {
    list: () => call('gallery:list'), thumb: (n) => call('gallery:thumb', n), full: (n) => call('gallery:full', n), copy: (n) => call('gallery:copy', n),
    trash: (n) => call('gallery:trash', n), show: (n) => call('gallery:show', n), saveText: (n, d) => call('gallery:saveText', n, d),
  },
  migration: { get: () => call('migration:get') },
  server: {
    status: () => call('server:status'),
    config: (patch) => call('server:config', patch),
    start: () => call('server:start'),
    stop: () => call('server:stop'),
    command: (cmd) => call('server:command', cmd),
    localIp: () => call('server:localIp'),
    openFolder: () => call('server:openFolder'),
    pickFolder: () => call('server:pickFolder'),
    onLog: (cb) => on('server:log', cb),
    onState: (cb) => on('server:state', cb),
    onProgress: (cb) => on('server:progress', cb),
    onPlayers: (cb) => on('server:players', cb),
    onPublic: (cb) => on('server:public', cb),
  },
  discord: { getAppId: () => call('discord:getAppId'), setAppId: (id) => call('discord:setAppId', id) },
  modrinth: {
    search: (opts) => call('modrinth:search', opts),
    installed: () => call('modrinth:installed'),
    install: (id, opts) => call('modrinth:install', id, opts),
    project: (id) => call('modrinth:project', id),
    categories: (type) => call('modrinth:categories', type),
    uninstall: (id) => call('modrinth:uninstall', id),
    onProgress: (cb) => on('modrinth:progress', cb),
  },
  game: {
    launch: (opts) => call('game:launch', opts),
    onProgress: (cb) => on('game:progress', cb),
    onState: (cb) => on('game:state', cb),
    onLog: (cb) => on('game:log', cb),
    onError: (cb) => on('game:error', cb),
    onCrash: (cb) => on('game:crash', cb),
    onUpdated: (cb) => on('game:updated', cb),
    onTimed: (cb) => on('game:timed', cb),
    onParked: (cb) => on('game:parked', cb),
    openLog: (file) => call('game:openLog', file),
  },
  updater: {
    download: () => call('update:download'),
    install: () => call('update:install'),
    check: () => call('update:check'),
    state: () => call('update:state'),
    onChecking: (cb) => on('update:checking', cb),
    onAvailable: (cb) => on('update:available', cb),
    onProgress: (cb) => on('update:progress', cb),
    onReady: (cb) => on('update:ready', cb),
    onNone: (cb) => on('update:none', cb),
    onError: (cb) => on('update:error', cb),
    onState: (cb) => on('update:state', cb),
  },
  window: {
    minimize: () => ipcRenderer.send('window:minimize'),
    maximize: () => ipcRenderer.send('window:maximize'),
    close: () => ipcRenderer.send('window:close'),
    onMaximized: (cb) => on('window:maximized', cb),
  },
});
