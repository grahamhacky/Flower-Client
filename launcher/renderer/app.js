'use strict';
/* Flower 3 launcher. Talks to the main process only through window.flower (preload.js). */
const api = window.flower;
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const gb = (mb) => (mb / 1024).toFixed(mb % 1024 ? 1 : 0) + ' GB';
const num = (n) => (n >= 1e6 ? (n / 1e6).toFixed(1) + 'M' : n >= 1e4 ? Math.round(n / 1e3) + 'K' : String(n));
const plural = (n, w) => `${n} ${w}${n === 1 ? '' : 's'}`;
function ago(ms) {
  if (!ms) return 'not played yet';
  const s = (Date.now() - ms) / 1000;
  if (s < 90) return 'just now';
  if (s < 3600) return Math.round(s / 60) + ' minutes ago';
  if (s < 86400) return plural(Math.round(s / 3600), 'hour') + ' ago';
  const d = Math.round(s / 86400);
  return d === 1 ? 'yesterday' : d < 30 ? d + ' days ago' : new Date(ms).toLocaleDateString();
}
const state = { settings: null, account: null, info: null, profiles: [], modules: [], perf: null, perfMeta: {}, presets: [], system: null, page: 'play', busy: false, playing: false, server: { state: 'stopped' }, worlds: [], installed: {} };
const on = (id, ev, fn) => $('#' + id).addEventListener(ev, fn);
const busyBtn = async (b, text, fn) => { const t = b.textContent; b.disabled = true; b.textContent = text; try { return await fn(); } catch (e) { fail(e); } finally { b.disabled = false; b.textContent = t; } };

function toast(title, sub = '', kind = 'ok', ms = 5000) {
  const t = document.createElement('div');
  t.className = 'toast ' + kind;
  t.innerHTML = `<b>${esc(title)}</b>${sub ? `<span>${esc(sub)}</span>` : ''}`;
  $('#toasts').appendChild(t);
  while ($('#toasts').childElementCount > 2) $('#toasts').firstChild.remove();
  setTimeout(() => t.remove(), ms);
}
const fail = (e) => toast(e.message || String(e), '', 'error', 8000);
$$('[data-win]').forEach((b) => b.addEventListener('click', () => api.window[b.dataset.win]()));

/* ------------------------------------------------------------- pages + sheets */
const FOOT = {
  play: [['Enter', 'play'], ['P', 'switch profile'], ['Ctrl 1-7', 'pages'], ['Ctrl K', 'find anything']],
  profiles: [['N', 'new'], ['D', 'duplicate'], ['C', 'copy share code'], ['Enter', 'play']],
  discover: [['/', 'search'], ['Ctrl K', 'find anything']],
  gallery: [['← →', 'browse'], ['C', 'copy'], ['T', 'text art'], ['Del', 'bin']],
  wardrobe: [['Drag', 'turn your player']], server: [['Ctrl K', 'find anything']], settings: [['Ctrl K', 'find anything']],
};
const PAGES = Object.keys(FOOT);
function go(page) {
  state.page = page;
  document.body.dataset.page = page;
  $$('.page').forEach((p) => p.classList.toggle('on', p.id === page));
  $$('#nav button').forEach((b) => (b.dataset.page === page ? b.setAttribute('aria-current', 'page') : b.removeAttribute('aria-current')));
  $('#foot').innerHTML = FOOT[page].map(([k, t]) => `<span><b>${k}</b> ${t}</span>`).join('');
  Art.page(page);
  ({ play: renderPlayPage, profiles: renderProfiles, discover: renderDiscover, gallery: loadGallery, wardrobe: startWardrobe, server: renderSrv, settings: renderSettings })[page]();
}
$('#nav').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) { go(b.dataset.page); b.blur(); } });
const sheet = (id, show = true) => $('#' + id).classList.toggle('on', show);
const openSheet = () => $('.over.on');

/** A small dialog that asks for one line of text, or just for a yes. Resolves to the text, true, or null. */
let asking = null;
function ask({ title, text = '', value = null, ok, check }) {
  $('#ask-title').textContent = title; $('#ask-text').textContent = text; $('#ask-ok').textContent = ok; $('#ask-err').textContent = '';
  const i = $('#ask-in'); i.hidden = value === null; i.value = value || '';
  sheet('ask'); (value === null ? $('#ask-ok') : i).focus(); i.select();
  return new Promise((res) => { asking = { res, check, input: value !== null }; });
}
function answer(v) { if (!asking) return; const a = asking; asking = null; sheet('ask', false); a.res(v); }
$('#ask form').addEventListener('submit', (e) => {
  e.preventDefault(); if (!asking) return;
  if (!asking.input) return answer(true);
  const v = $('#ask-in').value.trim(), err = !v ? 'Type something first.' : asking.check && asking.check(v);
  if (err) { $('#ask-err').textContent = err; return; }
  answer(v);
});
on('ask-no', 'click', () => answer(null));

document.addEventListener('keydown', (e) => {
  if (e.ctrlKey && !e.shiftKey && !e.altKey) {
    if (/^[1-7]$/.test(e.key)) { go(PAGES[+e.key - 1]); e.preventDefault(); return; }
    if (e.key.toLowerCase() === 'k') { openFind(); e.preventDefault(); return; }
  }
  if (e.key === 'Escape') { const o = openSheet(); if (!o) return; if (o.id === 'ask') answer(null); else if (o.id !== 'welcome') sheet(o.id, false); return; }
  if (openSheet() || e.ctrlKey || e.altKey || e.metaKey || /^(INPUT|TEXTAREA|SELECT|BUTTON)$/.test(e.target.tagName)) return;
  const k = e.key.toLowerCase(), p = state.page;
  const act = {
    play: { enter: () => play(), p: nextProfile }, profiles: { enter: () => play(), n: newProfile, d: duplicate, c: copyCode },
    discover: { '/': () => $('#mr-q').focus() },
    gallery: { arrowleft: () => step(-1), arrowright: () => step(1), c: copyShot, t: textArt, delete: binShot },
  }[p];
  if (act && act[k]) { e.preventDefault(); act[k](); }
});

/* ------------------------------------------------------------- find anything */
let finds = [], findAt = 0;
function openFind() { if (openSheet()) return; sheet('find'); $('#find-q').value = ''; renderFind(); $('#find-q').focus(); }
function renderFind() {
  const q = $('#find-q').value.trim().toLowerCase(), all = [];
  PAGES.forEach((p) => all.push([p[0].toUpperCase() + p.slice(1), 'page', () => go(p)]));
  state.profiles.forEach((p) => all.push([p.name, p.selected ? 'current profile' : 'switch to profile', () => useProfile(p.id)]));
  state.worlds.forEach((w) => all.push([w.name, 'open world', () => play({ world: w.name })]));
  state.settings.servers.forEach((s) => all.push([s.name || s.address, 'join server', () => play({ server: s.address })]));
  state.modules.forEach((m) => all.push([m.name, m.enabled ? 'turn off' : 'turn on', () => setModule(m.id, !m.enabled)]));
  Object.entries(state.perfMeta).forEach(([k, m]) => all.push([m.name, state.settings.performanceMods[k] ? 'turn off' : 'turn on', () => setPerf(k, !state.settings.performanceMods[k])]));
  [['Memory', 'java'], ['Java flags', 'java'], ['Window size', 'game'], ['Launcher folder', 'game'], ['Discord', 'discord'], ['Check for updates', 'about'], ['Game log', 'log']].forEach(([n, s]) => all.push([n, 'setting', () => { go('settings'); showSec(s); }]));
  finds = all.filter(([n, k]) => !q || (n + ' ' + k).toLowerCase().includes(q)).slice(0, 10); findAt = 0;
  paintFind();
}
function paintFind() {
  $('#find-list').innerHTML = finds.map(([n, k], i) => `<button class="r ${i === findAt ? 'on' : ''}" data-i="${i}"><span class="g">${esc(n)}</span><span class="t3">${esc(k)}</span></button>`).join('') || '<div class="empty">Nothing matches.</div>';
}
function runFind(i) { const f = finds[i]; if (!f) return; sheet('find', false); f[2](); }
on('find-q', 'input', renderFind);
on('find-q', 'keydown', (e) => { const d = e.key === 'ArrowDown' ? 1 : e.key === 'ArrowUp' ? -1 : 0; if (d && finds.length) { findAt = (findAt + d + finds.length) % finds.length; paintFind(); e.preventDefault(); } if (e.key === 'Enter') runFind(findAt); });
$('#find-list').addEventListener('click', (e) => { const b = e.target.closest('[data-i]'); if (b) runFind(+b.dataset.i); });
$$('.over').forEach((o) => o.addEventListener('mousedown', (e) => { if (e.target === o && ['find', 'launch'].includes(o.id)) sheet(o.id, false); }));

/* ------------------------------------------------------------- account */
function renderAccount() {
  const a = state.account;
  $('#account').innerHTML = a ? `<span>${esc(a.name)}</span><button class="link" id="logout">Sign out</button>` : '<button class="btn" id="login">Sign in</button>';
  if (a) on('logout', 'click', async () => { try { await api.account.logout(); state.account = null; renderAccount(); toast('Signed out'); } catch (e) { fail(e); } });
  else on('login', 'click', login);
  renderPlay();
  if (state.page === 'wardrobe') renderSkinPanel();
}
async function login() {
  try { $('#go-sub').textContent = 'Finish in the\nMicrosoft window'; state.account = await api.account.login(); renderAccount(); toast(`Signed in as ${state.account.name}`); }
  catch (e) { renderPlay(); fail(e); }
}

/* ------------------------------------------------------------- play */
const cur = () => state.profiles.find((p) => p.selected) || { id: 'main', name: 'Main', mods: 0 };
function takeProfiles(r) { state.profiles = r.list; if (r.settings) state.settings = r.settings; }
const perfOn = () => (state.perf || []).filter((m) => m.enabled && !m.fromPack);
function renderPlay() {
  if (!state.settings) return;
  const s = state.settings, p = cur(), l = s.lastLaunch;
  $('#go-label').textContent = state.playing ? 'Playing' : state.busy ? 'Starting' : state.account ? 'Play' : 'Sign in';
  const about = l ? `ready in about ${Math.round(l.mods + l.files + l.load)} s` : 'Minecraft 1.21.11';
  $('#go-sub').textContent = !state.account ? 'with Microsoft' : `${p.name}\n${s.joinOnLaunch && s.server ? 'joins ' + s.server : about}`;
  const w = state.worlds[0], c = $('#cont');
  c.hidden = !w || !state.account || state.busy;
  if (w) c.textContent = `Or continue ${w.name}, ${ago(w.lastPlayed)}`;
  const box = $('#ready'), st = state.perf, act = perfOn();
  let t = `Minecraft 1.21.11 with your ${p.name} profile. Checking its mods.`, warn = false;
  if (st === false || (act.length && act.every((m) => m.offline))) { warn = true; t = "Couldn't reach Modrinth. The mods you already have will be used."; }
  else if (st) {
    const none = act.filter((m) => !m.latest && !m.offline), up = act.filter((m) => m.installed && m.latest && !m.upToDate), fresh = act.filter((m) => !m.installed && m.latest);
    if (none.length) { warn = true; t = `${none.map((m) => m.name).join(' and ')} ${none.length === 1 ? 'has' : 'have'} no 1.21.11 build. Everything else is ready.`; }
    else if (up.length) t = `${up.map((m) => m.name).join(', ')} will update when you press Play.`;
    else if (fresh.length) t = `Your ${p.name} profile is ready. ${plural(fresh.length, 'performance mod')} will be added when you press Play.`;
    else t = `Your ${p.name} profile is ready: ${plural(p.mods, 'mod')}, all up to date.`;
  }
  box.textContent = t; box.classList.toggle('warn', warn);
}
async function refreshPerf() {
  state.perf = null; renderPlay();
  try { state.perf = await api.modules.status(); } catch { state.perf = false; }
  renderPlay(); if (state.page === 'profiles') renderDetail();
}
async function renderPlayPage() {
  renderPlay(); renderServers();
  try { state.worlds = await api.worlds.list(); } catch { state.worlds = []; }
  renderPlay();
}
on('go', 'click', () => play());
on('cont', 'click', () => state.worlds[0] && play({ world: state.worlds[0].name }));

const pings = new Map();
function renderServers() {
  const list = state.settings.servers;
  $('#sv-note').textContent = list.length ? `${list.length} saved` : '';
  $('#sv-list').innerHTML = list.map((s, i) => {
    const p = pings.get(s.address);
    const mid = !p ? 'checking' : p.err ? p.err.toLowerCase() : `${num(p.online)} online`;
    return `<div class="r"><span class="g"><b>${esc(s.name || s.address)}</b>${s.name ? ` <span class="t3">${esc(s.address)}</span>` : ''}</span><span class="t3">${esc(mid)}</span><span style="width:60px;text-align:right">${p && p.ms ? p.ms + ' ms' : ''}</span><button class="join" data-join="${i}">Join</button><button class="link" data-del="${i}" aria-label="Remove ${esc(s.name || s.address)}">×</button></div>`;
  }).join('') || '<div class="empty">Save a server here to see who\'s on and join in one click.</div>';
  for (const s of list) {
    const p = pings.get(s.address);
    if (p && Date.now() - p.at < 30000) continue;
    pings.set(s.address, { ...(p || {}), at: Date.now() }); if (!p) pings.delete(s.address);
    api.servers.ping(s.address).then((r) => pings.set(s.address, { ...r, at: Date.now() }), (e) => pings.set(s.address, { err: e.message, at: Date.now() })).then(() => { if (state.page === 'play') renderServers(); });
  }
}
$('#sv-list').addEventListener('click', async (e) => {
  const j = e.target.closest('[data-join]'), d = e.target.closest('[data-del]');
  if (j) play({ server: state.settings.servers[+j.dataset.join].address });
  if (d) await saveServers(state.settings.servers.filter((_, i) => i !== +d.dataset.del));
});
async function saveServers(list) { try { state.settings.servers = await api.servers.save(list); renderServers(); return true; } catch (e) { fail(e); } }
on('sv-form', 'submit', async (e) => {
  e.preventDefault();
  const a = $('#sv-addr').value.trim(), n = $('#sv-name').value.trim();
  if (!a) { $('#sv-addr').focus(); toast('Type the server address first', '', 'error'); return; }
  const before = state.settings.servers;
  if (before.some((s) => s.address === a)) { toast('That server is already saved'); return; }
  if (await saveServers([...before, { name: n, address: a }])) { if (state.settings.servers.length === before.length) toast("That address doesn't look right", '', 'error'); else { $('#sv-addr').value = $('#sv-name').value = ''; } }
});

/* ------------------------------------------------------------- launching */
const STEPS = ['Signing in', 'Java', 'Fabric loader', 'Mods', 'Minecraft'];
function renderSteps(pct, text) {
  const k = pct < 0.04 ? 0 : pct < 0.2 ? 1 : pct < 0.24 ? 2 : pct < 0.36 ? 3 : 4;
  $('#steps').innerHTML = STEPS.map((t, n) => `<div class="step ${n < k ? 'done' : n === k ? 'now' : ''}"><span>${n < k ? '[ok]' : n === k ? '[..]' : '[  ]'}</span>${t}</div>`).join('').replace(/\[ {2}\]/g, '[&nbsp;&nbsp;]');
  $('#launch-bar').style.width = pct * 100 + '%'; $('#launch-pct').textContent = Math.round(pct * 100) + '%';
  if (text) $('#launch-text').textContent = text;
}
async function play(opts = {}) {
  if (state.playing) { toast('Minecraft is already running'); return; }
  if (state.busy) { sheet('launch'); return; }
  if (!state.account) return login();
  state.busy = true; renderPlay();
  $('#launch-title').textContent = opts.world ? `Opening ${opts.world}` : opts.server ? `Joining ${opts.server}` : `Starting ${cur().name}`;
  renderSteps(0.01, 'Getting ready'); sheet('launch');
  appendLog(`-- Launch ${new Date().toLocaleTimeString()} (${cur().name}) --`);
  try { await api.game.launch(opts); }
  catch (e) {
    state.busy = false; renderPlay(); sheet('launch', false); fail(e); appendLog('[error] ' + e.message);
    if (/sign in/i.test(e.message)) { state.account = await api.account.get().catch(() => null); renderAccount(); }
  }
}
on('launch-hide', 'click', () => sheet('launch', false));
on('launch-log', 'click', () => { sheet('launch', false); go('settings'); showSec('log'); });
api.game.onProgress(({ pct, text }) => renderSteps(pct, text));
api.game.onState((s) => {
  if (s === 'starting') renderSteps(0.97, 'Minecraft is opening');
  if (s === 'running') { state.playing = true; renderSteps(1, 'Have fun'); Art.pause(true); setTimeout(() => sheet('launch', false), 1200); renderPlay(); }
  if (s === 'closed') { state.busy = state.playing = false; Art.pause(state.settings.animatedBackground === false); sheet('launch', false); api.profiles.list().then((r) => { takeProfiles(r); return api.modules.get(); }).then((m) => { state.modules = m; go(state.page); refreshPerf(); }).catch(fail); }
});
api.game.onError((m) => fail(new Error(m)));
api.game.onTimed((t) => { state.settings.lastLaunch = t; });
api.game.onUpdated((l) => toast(`${plural(l.length, 'mod')} updated`, l.join(', ')));
api.game.onParked((l) => toast(`${plural(l.length, 'mod')} set aside`, `Not built for 1.21.11: ${l.map((p) => p.file).join(', ')}`, 'ok', 9000));
let lastCrash = null;
api.game.onCrash((r) => { lastCrash = r; $('#crash-cause').textContent = r.cause; $('#crash-hint').textContent = 'Try this: ' + r.hint; $('#crash-tail').textContent = (r.tail || []).join('\n'); $('#crash-file').hidden = !r.file; sheet('crash'); });
on('crash-close', 'click', () => sheet('crash', false));
on('crash-file', 'click', () => lastCrash && api.game.openLog(lastCrash.file).catch(fail));
on('crash-log', 'click', () => { sheet('crash', false); go('settings'); showSec('log'); });

/* ------------------------------------------------------------- profiles */
function renderProfiles() {
  $('#pf-n').textContent = state.profiles.length;
  $('#pf-list').innerHTML = state.profiles.map((p) => `<button class="r tall ${p.selected ? 'on' : ''}" data-id="${esc(p.id)}"><span class="g"><b>${esc(p.name)}</b><span class="t3">${ago(p.lastPlayed)}</span></span><span>${plural(p.mods, 'mod')}</span></button>`).join('');
  const l = state.settings.lastLaunch, sum = l ? l.mods + l.files + l.load : 1;
  $('#lt').innerHTML = l ? [['Check mods', l.mods], ['Game files', l.files], ['Load game', l.load]].map(([n, t]) => `<div class="r"><span style="width:88px">${n}</span><span class="cells"><i style="width:${Math.max(2, (t / sum) * 100)}%"></i></span><span style="width:48px;text-align:right">${t.toFixed(1)} s</span></div>`).join('') : '<div class="empty">Shows where the time goes after your first launch.</div>';
  renderDetail();
}
async function renderDetail() {
  const p = cur(), s = state.settings;
  $('#pf-title').textContent = p.name;
  const perf = Object.entries(state.perfMeta).map(([slug, m]) => ({ slug, ...m, ...((state.perf || []).find((x) => x.slug === slug) || {}) }));
  const tag = (m) => (m.fromPack ? 'from the pack' : state.perf === null ? '' : state.perf === false || m.offline ? 'offline' : !m.latest ? 'no build yet' : m.installed && !m.upToDate ? `${m.latest.version} ready` : m.latest.version);
  const added = Object.entries(state.installed), top = $('#pf-detail').scrollTop;
  $('#pf-detail').innerHTML = `
    <div class="acts row" style="padding-top:2px"><button class="btn main" data-a="play">Play</button><button class="btn" data-a="rename">Rename</button><button class="btn" data-a="dup">Duplicate</button><button class="btn" data-a="code">Copy share code</button><button class="btn" data-a="open">Folder</button>${p.id === 'main' ? '' : '<button class="btn" data-a="del">Delete</button>'}</div>
    <div class="head"><span class="g">Performance mods</span><span>keep themselves updated</span></div>
    <div class="r" style="background:none"><span class="g seg" style="flex:none">${state.presets.map((x) => `<button data-preset="${esc(x.key)}" title="${esc(x.desc)}" aria-pressed="${s.fpsPreset === x.key}">${esc(x.name)}</button>`).join('')}</span><button class="link" data-a="bench">Test my PC</button></div>
    ${perf.map((m) => `<div class="r" title="${esc(m.desc)}"><span class="g">${esc(m.name)}</span><span class="t3">${esc(tag(m))}</span>${m.fromPack ? '' : `<button class="tg ${s.performanceMods[m.slug] ? 'on' : ''}" data-perf="${esc(m.slug)}" aria-label="${esc(m.name)}"></button>`}</div>`).join('')}
    <div class="head"><span class="g">Flower, in game</span><span>${state.modules.filter((m) => m.enabled).length} of ${state.modules.length} on</span></div>
    ${state.modules.map((m) => `<div class="r"><span class="g">${esc(m.name)} <span class="t3">${esc(m.desc)}</span></span><span class="t3">${esc(m.category)}</span><button class="tg ${m.enabled ? 'on' : ''}" data-mod="${esc(m.id)}" aria-label="${esc(m.name)}"></button></div>`).join('')}
    <div class="head"><span class="g">Added by you</span><button class="link" data-a="more">Find more</button></div>
    ${added.map(([id, x]) => `<div class="r"><span class="g">${esc(x.title)}</span><span class="t3">${esc(x.dependency ? 'needed by another mod' : KIND[x.type] || 'Mod')}</span><button class="link" data-rm="${esc(id)}">Remove</button></div>`).join('') || '<div class="empty">Nothing yet. Mods, packs and shaders you install show up here.</div>'}`;
  $('#pf-detail').scrollTop = top;
}
const KIND = { mod: 'Mod', resourcepack: 'Resource pack', shader: 'Shader' };
async function loadInstalled() { try { state.installed = await api.modrinth.installed(); } catch { state.installed = {}; } }
async function afterSwitch(r) {
  takeProfiles(r);
  await Promise.all([api.modules.get().then((m) => { state.modules = m; }), loadInstalled()]);
  go(state.page); refreshPerf();
}
async function useProfile(id) { if (id === cur().id) return; try { await afterSwitch(await api.profiles.use(id)); toast(`Switched to ${cur().name}`); } catch (e) { fail(e); } }
function nextProfile() { const i = state.profiles.findIndex((p) => p.selected); if (state.profiles.length > 1) useProfile(state.profiles[(i + 1) % state.profiles.length].id); else toast('You have one profile', 'Make another on the Profiles page'); }
async function newProfile() { const n = await ask({ title: 'New profile', text: 'Starts with your controls and server list, and no added mods.', value: '', ok: 'Make profile' }); if (n) try { await afterSwitch(await api.profiles.create({ name: n })); toast(`Made ${cur().name}`); } catch (e) { fail(e); } }
async function duplicate() { const p = cur(), n = await ask({ title: `Duplicate ${p.name}`, text: 'Copies its mods, HUD, keybinds and video settings.', value: p.name + ' copy', ok: 'Duplicate' }); if (n) try { await afterSwitch(await api.profiles.create({ name: n, copyFrom: p.id })); toast(`Made ${cur().name}`); } catch (e) { fail(e); } }
async function copyCode() { try { await api.profiles.code(cur().id); toast('Share code copied', 'A friend can paste it under Profiles. It holds your mod list and HUD, never your account or worlds.'); } catch (e) { fail(e); } }
async function importCode() {
  const c = await ask({ title: "Use a friend's code", text: 'Paste a Flower profile code. It becomes a new profile, so yours stay as they are.', value: '', ok: 'Make profile', check: (v) => (v.startsWith('flower1.') ? '' : 'A Flower code starts with flower1.') });
  if (!c) return;
  toast('Making the profile', 'Its mods are downloading');
  try { const r = await api.profiles.import(c); await afterSwitch(r); toast(`${r.name} is ready`, r.missed ? `${plural(r.missed, 'mod')} couldn't be downloaded` : `${plural(r.mods, 'mod')} installed`); } catch (e) { fail(e); }
}
async function packFile() { try { const r = await api.packs.file(); if (r) { await afterSwitch(r); toast(`${r.name} is ready`, `${plural(r.files, 'file')} installed into its own profile`); } } catch (e) { fail(e); } }
async function removeProfile() {
  const p = cur();
  if (!(await ask({ title: `Delete ${p.name}?`, text: 'Its mods and settings go to the recycle bin. Worlds and screenshots are shared, so they stay.', ok: 'Delete' }))) return;
  try { await afterSwitch(await api.profiles.remove(p.id)); toast(`Deleted ${p.name}`); } catch (e) { fail(e); }
}
$('#pf-list').addEventListener('click', (e) => { const b = e.target.closest('[data-id]'); if (b) useProfile(b.dataset.id); });
on('pf-new', 'click', newProfile); on('pf-import', 'click', importCode); on('pf-file', 'click', packFile);
async function setModule(id, v) { try { state.modules = await api.modules.set(id, v); if (state.page === 'profiles') renderDetail(); else toast(`${state.modules.find((m) => m.id === id).name} ${v ? 'on' : 'off'}`); } catch (e) { fail(e); } }
async function setPerf(slug, v) { await save({ performanceMods: { [slug]: v }, fpsPreset: 'custom' }); if (state.perf) state.perf.forEach((m) => { if (m.slug === slug) m.enabled = v; }); if (state.page === 'profiles') renderDetail(); else toast(`${state.perfMeta[slug].name} ${v ? 'on' : 'off'}`); renderPlay(); }
$('#pf-detail').addEventListener('click', async (e) => {
  const b = e.target.closest('button'); if (!b) return;
  const d = b.dataset;
  if (d.mod) return setModule(d.mod, !b.classList.contains('on'));
  if (d.perf) return setPerf(d.perf, !b.classList.contains('on'));
  if (d.preset) { try { const r = await api.presets.apply(d.preset); state.settings = r.settings; await refreshPerf(); toast(`${b.textContent} preset applied`, b.title); } catch (x) { fail(x); } return; }
  if (d.rm) { b.disabled = true; try { await api.modrinth.uninstall(d.rm); await loadInstalled(); takeProfiles(await api.profiles.list()); renderProfiles(); } catch (x) { fail(x); } return; }
  ({ play, dup: duplicate, code: copyCode, del: removeProfile, more: () => go('discover'), open: () => api.folders.open().catch(fail),
    rename: async () => { const p = cur(), n = await ask({ title: 'Rename profile', value: p.name, ok: 'Rename' }); if (n) { takeProfiles(await api.profiles.rename(p.id, n)); renderProfiles(); } },
    bench: () => busyBtn(b, 'Testing...', async () => { const r = await api.bench.run(); if (await ask({ title: `Use the ${r.presetName} preset?`, text: `${r.cpu}, ${r.gpu}, ${gb(r.ramMb)}. ${r.reason}`, ok: `Use ${r.presetName}` })) { state.settings = (await api.presets.apply(r.preset)).settings; await refreshPerf(); } }) }[d.a] || (() => {}))();
});

/* ------------------------------------------------------------- discover */
const mr = { type: 'mod', sort: 'relevance', q: '', cat: '', hits: [], total: 0, id: 0, sel: null, data: null, busy: null, loaded: false };
const TITLES = { mod: 'Mods', modpack: 'Modpacks', resourcepack: 'Resource packs', shader: 'Shaders' };
function renderDiscover() { if (!mr.loaded) { loadCats(); search(true); } else { renderHits(); renderHit(); } }
const press = (box, b) => $$('button', box).forEach((x) => x.setAttribute('aria-pressed', x === b));
$('#mr-types').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; press($('#mr-types'), b); mr.type = b.dataset.v; mr.cat = ''; $('#mr-title').textContent = TITLES[mr.type]; loadCats(); search(true); });
$('#mr-sorts').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; press($('#mr-sorts'), b); mr.sort = b.dataset.v; search(true); });
on('mr-cat', 'change', (e) => { mr.cat = e.target.value; search(true); });
let mrTimer; on('mr-q', 'input', (e) => { clearTimeout(mrTimer); mrTimer = setTimeout(() => { mr.q = e.target.value.trim(); search(true); }, 300); });
async function loadCats() { const t = mr.type; let c = []; try { c = await api.modrinth.categories(t); } catch { /* offline */ } if (t === mr.type) $('#mr-cat').innerHTML = '<option value="">All categories</option>' + c.map((x) => `<option value="${esc(x)}">${esc(x[0].toUpperCase() + x.slice(1).replace(/-/g, ' '))}</option>`).join(''); }
async function search(fresh) {
  const id = ++mr.id;
  if (fresh) { mr.hits = []; mr.loaded = false; mr.error = null; mr.sel = mr.data = null; renderHits(); renderHit(); }
  try {
    const r = await api.modrinth.search({ type: mr.type, query: mr.q, sort: mr.sort, category: mr.cat, offset: mr.hits.length, limit: 30 });
    if (id !== mr.id) return;
    mr.total = r.total; mr.hits = mr.hits.concat(r.hits);
  } catch (e) { if (id !== mr.id) return; mr.error = e.message; }
  mr.loaded = !mr.error; await loadInstalled(); renderHits(); mr.done = true;
  if (fresh && mr.hits[0]) openHit(mr.hits[0].id); else renderHit();
}
const pic = (src) => (src ? `<img alt="" loading="lazy" src="${esc(src)}" />` : '<span class="ph">*</span>');
function renderHits() {
  $('#mr-count').textContent = mr.loaded ? num(mr.total) + ' found' : '';
  const box = $('#mr-list');
  if (mr.error) { box.innerHTML = `<div class="empty">Couldn't reach Modrinth. Check your connection.<br /><br /><button class="btn" data-again>Try again</button></div>`; return; }
  box.innerHTML = !mr.loaded && !mr.hits.length ? '<div class="empty">Searching...</div>' : mr.hits.map((h) => `<button class="r tall ${h.id === mr.sel ? 'on' : ''}" data-id="${esc(h.id)}">${pic(h.icon)}<span class="g"><b>${esc(h.title)}</b><span class="t3">${esc(h.description)}</span></span><span class="t3">${state.installed[h.id] ? 'added' : num(h.downloads)}</span></button>`).join('') + (mr.hits.length < mr.total ? '<div class="acts"><button class="btn" data-more>Show more</button></div>' : '') || '<div class="empty">Nothing found for 1.21.11. Try another word or category.</div>';
}
$('#mr-list').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; if (b.dataset.id) openHit(b.dataset.id); else if ('more' in b.dataset) { b.disabled = true; search(false); } else search(true); });
document.addEventListener('error', (e) => { if (e.target.tagName === 'IMG') e.target.style.visibility = 'hidden'; }, true);
async function openHit(id) {
  mr.sel = id; mr.data = null;
  $$('#mr-list .r').forEach((r) => r.classList.toggle('on', r.dataset.id === id)); renderHit();
  try { const d = await api.modrinth.project(id); if (mr.sel === id) { mr.data = d; renderHit(); } } catch (e) { if (mr.sel === id) $('#mr-detail').innerHTML = `<div class="empty">Couldn't load this one. ${esc(e.message)}</div>`; }
}
function renderHit() {
  const box = $('#mr-detail'), h = mr.hits.find((x) => x.id === mr.sel), p = mr.data;
  if (!h) { box.innerHTML = '<div class="empty">Pick something on the left.</div>'; return; }
  const have = state.installed[h.id], b = mr.busy && mr.busy.id === h.id ? mr.busy : null, v = p && p.versions[0];
  box.innerHTML = `<h2>${esc(h.title)}</h2><p class="t3">by ${esc(h.author)}</p><p style="margin:8px 0 12px">${esc(h.description)}</p>
    ${b ? `<div>${esc(b.text)}</div><div class="pbar"><i style="width:${b.pct * 100}%"></i></div>` : `<div class="acts row" style="padding:0 0 12px">${h.managed ? '<span class="t3">Flower already looks after this one. Turn it on in Profiles.</span>' : have ? '<button class="btn" data-a="rm">Remove</button>' : `<button class="btn main" data-a="add">${mr.type === 'modpack' ? 'Install as a profile' : `Add to ${esc(cur().name)}`}</button>`}<button class="btn" data-a="web">Modrinth page</button></div>`}
    <dl class="kv" style="padding:0"><dt>Downloads</dt><dd>${num(h.downloads)}</dd>${p ? `<dt>Updated</dt><dd>${ago(Date.parse(p.updated))}</dd><dt>Version</dt><dd>${v ? esc(v.number) : 'no build'}</dd>${p.license ? `<dt>License</dt><dd>${esc(p.license)}</dd>` : ''}` : ''}</dl>
    ${mr.type === 'modpack' ? '<p class="t3" style="margin-top:10px">Goes into its own profile, so your others stay as they are.</p>' : mr.type === 'shader' ? '<p class="t3" style="margin-top:10px">Shaders need Iris, so the first one brings it along.</p>' : ''}
    ${p ? `${p.gallery[0] ? `<img class="shot" alt="" src="${esc(p.gallery[0].url)}" />` : '<br />'}<div class="md">${md(p.body)}</div>` : '<p class="t3" style="margin-top:12px">Loading...</p>'}`;
}
$('#mr-detail').addEventListener('click', async (e) => {
  const l = e.target.closest('[data-href]'); if (l) { window.open(l.dataset.href, '_blank'); return; }
  const a = (e.target.closest('[data-a]') || { dataset: {} }).dataset.a, h = mr.hits.find((x) => x.id === mr.sel); if (!a || !h) return;
  if (a === 'web') window.open(`https://modrinth.com/${mr.type}/${h.slug}`, '_blank');
  if (a === 'rm') { try { await api.modrinth.uninstall(h.id); await loadInstalled(); takeProfiles(await api.profiles.list()); toast(`Removed ${h.title}`); renderHits(); renderHit(); } catch (x) { fail(x); } }
  if (a === 'add') {
    if (mr.busy) { toast('One at a time', `${mr.busy.title} is still installing`); return; }
    mr.busy = { id: h.id, title: h.title, text: 'Starting', pct: 0 }; renderHit();
    try {
      if (mr.type === 'modpack') { const r = await api.packs.install(h.id); mr.busy = null; await afterSwitch(r); toast(`${r.name} is ready`, `${plural(r.files, 'file')} in its own profile. Press Play to start it.`); }
      else { const got = await api.modrinth.install(h.id); mr.busy = null; toast(`Added ${h.title}`, got.length > 1 ? `With ${got.slice(0, -1).join(', ')}` : `To ${cur().name}`); }
    } catch (x) { mr.busy = null; fail(x); }
    await loadInstalled(); takeProfiles(await api.profiles.list()); if (state.page === 'discover') { renderHits(); renderHit(); }
  }
});
let busyAt = 0;
function busyTick(text, pct) { if (!mr.busy) return; mr.busy.text = text; mr.busy.pct = pct; const n = performance.now(); if (n - busyAt > 120 || pct >= 1) { busyAt = n; if (state.page === 'discover' && mr.sel === mr.busy.id) { const i = $('#mr-detail .pbar i'); if (i) { i.style.width = pct * 100 + '%'; i.parentElement.previousElementSibling.textContent = text; } } } }
api.modrinth.onProgress(({ title, pct }) => busyTick(`Downloading ${title}`, pct));
api.packs.onProgress(({ text, pct }) => busyTick(`Downloading: ${text}`, pct));
function md(src) {
  const safe = (u) => /^https:\/\//.test(u) ? u : '';
  let s = String(src).replace(/\r/g, '').replace(/<br\s*\/?>/gi, '\n').replace(/<img[^>]*src="([^"]+)"[^>]*>/gi, '![]($1)').replace(/<[^>]+>/g, '');
  s = esc(s);
  const inline = (t) => t
    .replace(/!\[[^\]]*\]\(([^)\s]+)[^)]*\)/g, (m, u) => (/^https:\/\/cdn\.modrinth\.com\//.test(u) ? `<img alt="" loading="lazy" src="${u}" />` : ''))
    .replace(/\[([^\]]+)\]\(([^)\s]+)[^)]*\)/g, (m, t2, u) => (safe(u) ? `<a data-href="${u}">${t2}</a>` : t2))
    .replace(/\*\*([^*]+)\*\*/g, '<b>$1</b>').replace(/(^|\W)\*([^*\n]+)\*/g, '$1<i>$2</i>').replace(/`([^`]+)`/g, '<code>$1</code>');
  const out = []; let list = false;
  for (const line of s.split('\n')) {
    const l = line.trim();
    if (/^[-*] /.test(l)) { if (!list) { out.push('<ul>'); list = true; } out.push(`<li>${inline(l.slice(2))}</li>`); continue; }
    if (list) { out.push('</ul>'); list = false; }
    if (!l || /^(-{3,}|_{3,})$/.test(l)) continue;
    const hm = l.match(/^#{1,6}\s+(.*)/);
    out.push(hm ? `<h4>${inline(hm[1])}</h4>` : `<p>${inline(l)}</p>`);
  }
  if (list) out.push('</ul>');
  return out.join('');
}

/* ------------------------------------------------------------- gallery */
const gl = { all: [], place: '', at: 0, art: false, img: null, thumbs: new Map(), n: 0 };
const shown = () => gl.all.filter((s) => !gl.place || s.place === gl.place);
async function loadGallery() { try { gl.all = await api.gallery.list(); } catch (e) { fail(e); } if (gl.place && !gl.all.some((s) => s.place === gl.place)) gl.place = ''; renderGallery(); }
function renderGallery() {
  const l = shown(), by = new Map();
  gl.all.forEach((s) => by.set(s.place, (by.get(s.place) || 0) + 1));
  $('#gl-sub').textContent = gl.all.length ? `${plural(gl.all.length, 'screenshot')}, sorted by where you took them.` : 'Screenshots you take with F2 land here.';
  $('#gl-places').innerHTML = `<button class="r ${gl.place ? '' : 'on'}" data-p=""><span class="g">Everywhere</span><span>${gl.all.length}</span></button>` + [...by].sort((a, b) => b[1] - a[1]).map(([p, n]) => `<button class="r ${gl.place === p ? 'on' : ''}" data-p="${esc(p)}"><span class="g">${esc(p)}</span><span>${n}</span></button>`).join('');
  gl.at = Math.max(0, Math.min(gl.at, l.length - 1));
  $('#gl-strip').innerHTML = l.slice(0, 200).map((s, i) => `<button data-i="${i}" class="${i === gl.at ? 'on' : ''}" aria-label="Screenshot ${i + 1}"></button>`).join('');
  $$('#gl-strip button').forEach((b) => thumbs.observe(b));
  showShot();
}
const thumbs = new IntersectionObserver((es) => es.forEach(async (e) => {
  if (!e.isIntersecting) return; thumbs.unobserve(e.target);
  const s = shown()[+e.target.dataset.i]; if (!s) return;
  if (!gl.thumbs.has(s.name)) gl.thumbs.set(s.name, api.gallery.thumb(s.name).catch(() => ''));
  e.target.style.backgroundImage = `url(${await gl.thumbs.get(s.name)})`;
}), { rootMargin: '300px' });
async function showShot() {
  const l = shown(), s = l[gl.at], id = ++gl.n, cv = $('#gl-big');
  $('#gl-empty').hidden = !!s; cv.hidden = !s;
  $$('.stage .acts button').forEach((b) => { b.disabled = !s; });
  $('#gl-when').textContent = s ? new Date(s.t).toLocaleString([], { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' }) : 'Nothing yet'; $('#gl-place').textContent = s ? s.place : '';
  $$('#gl-strip button').forEach((b, i) => { b.classList.toggle('on', i === gl.at); if (i === gl.at) b.scrollIntoView({ block: 'nearest', inline: 'nearest' }); });
  if (!s) { $('#gl-empty').textContent = 'Press F2 in game to take a screenshot. It shows up here with the world or server you were on.'; return; }
  try { const img = new Image(); img.src = await api.gallery.full(s.name); await img.decode(); if (id !== gl.n) return; gl.img = img; paintShot(); } catch { if (id === gl.n) fail(new Error("That screenshot couldn't be opened.")); }
}
function paintShot() {
  const cv = $('#gl-big'), i = gl.img; if (!i) return;
  cv.width = i.naturalWidth; cv.height = i.naturalHeight;
  const g = cv.getContext('2d'); g.drawImage(i, 0, 0);
  $('#gl-text').textContent = gl.art ? 'Photo' : 'Text art'; $('#gl-save').hidden = !gl.art;
  if (!gl.art) return;
  // each cell becomes one character, tinted with the picture's own colour
  const W = cv.width, H = cv.height, fs = Math.max(8, Math.round(W / 170)), cw = fs * 0.6, ch = fs * 1.1, C = Math.floor(W / cw), R = Math.floor(H / ch), o = document.createElement('canvas');
  o.width = C; o.height = R; const oc = o.getContext('2d'); oc.drawImage(i, 0, 0, C, R);
  const d = oc.getImageData(0, 0, C, R).data, L = new Float32Array(C * R); let lo = 1, hi = 0;
  for (let k = 0; k < L.length; k++) { L[k] = (d[k * 4] * 0.3 + d[k * 4 + 1] * 0.59 + d[k * 4 + 2] * 0.11) / 255; lo = Math.min(lo, L[k]); hi = Math.max(hi, L[k]); }
  g.fillStyle = '#0c070d'; g.fillRect(0, 0, W, H); g.font = `600 ${fs}px "Commit Mono"`; g.textBaseline = 'top';
  for (let y = 0; y < R; y++) for (let x = 0; x < C; x++) {
    const k = y * C + x, v = Math.pow((L[k] - lo) / Math.max(0.05, hi - lo), 0.8), r = d[k * 4], gr = d[k * 4 + 1], b = d[k * 4 + 2];
    g.fillStyle = `rgba(${r},${gr},${b},.38)`; g.fillRect(x * cw, y * ch, cw + 0.5, ch + 0.5);
    g.fillStyle = `rgb(${Math.min(255, r * 1.4 + 20)},${Math.min(255, gr * 1.4 + 20)},${Math.min(255, b * 1.4 + 20)})`; g.fillText(' .:-=+*#%@'[Math.round(v * 9)], x * cw, y * ch);
  }
}
const step = (d) => { const n = shown().length; if (n) { gl.at = (gl.at + d + n) % n; showShot(); } };
const shot = () => shown()[gl.at];
function textArt() { if (gl.img) { gl.art = !gl.art; paintShot(); } }
async function copyShot() { if (!shot()) return; try { await api.gallery.copy(shot().name); toast('Copied', 'Paste it anywhere'); } catch (e) { fail(e); } }
async function binShot() { const s = shot(); if (!s || !(await ask({ title: 'Move this screenshot to the bin?', text: 'You can get it back from the recycle bin.', ok: 'Move to bin' }))) return; try { await api.gallery.trash(s.name); loadGallery(); } catch (e) { fail(e); } }
on('gl-copy', 'click', copyShot); on('gl-text', 'click', textArt); on('gl-del', 'click', binShot); on('gl-show', 'click', () => shot() && api.gallery.show(shot().name).catch(fail));
on('gl-save', 'click', async () => { try { if (await api.gallery.saveText(shot().name, $('#gl-big').toDataURL('image/png'))) toast('Text art saved'); } catch (e) { fail(e); } });
$('#gl-strip').addEventListener('click', (e) => { const b = e.target.closest('[data-i]'); if (b) { gl.at = +b.dataset.i; showShot(); b.blur(); } });
$('#gl-places').addEventListener('click', (e) => { const b = e.target.closest('[data-p]'); if (b) { gl.place = b.dataset.p; gl.at = 0; renderGallery(); } });

/* ------------------------------------------------------------- wardrobe */
const ward = { yaw: -0.5, vel: 0.35, drag: null, raf: 0, skin: null, slim: false, pending: null };
function startWardrobe() {
  renderSkinPanel();
  if (ward.raf) return;
  const cv = $('#wp'); let last = performance.now();
  cv.addEventListener('pointerdown', (e) => { ward.drag = e.clientX; });
  addEventListener('pointermove', (e) => { if (ward.drag !== null) { const d = e.clientX - ward.drag; ward.drag = e.clientX; ward.yaw += d * 0.012; ward.vel = d * 0.6; } });
  addEventListener('pointerup', () => { ward.drag = null; });
  const tick = (t) => {
    const dt = Math.min(0.05, (t - last) / 1000); last = t;
    if (state.page !== 'wardrobe') { ward.raf = 0; return; }
    if (ward.drag === null) { ward.vel += (0.35 - ward.vel) * 0.03; ward.yaw += ward.vel * dt; }
    const k = t / 1000;
    drawPlayer(cv, { yaw: ward.yaw, skin: ward.skin, slim: ward.slim, armL: 0.12 + 0.04 * Math.sin(k * 1.3), armR: -0.12 - 0.04 * Math.sin(k * 1.3) });
    ward.raf = requestAnimationFrame(tick);
  };
  ward.raf = requestAnimationFrame(tick);
}
function loadSkin(src) {
  return new Promise((res) => {
    const img = new Image();
    img.onload = () => { const c = document.createElement('canvas'); c.width = img.naturalWidth; c.height = img.naturalHeight; const g = c.getContext('2d'); g.drawImage(img, 0, 0); try { ward.skin = g.getImageData(0, 0, c.width, c.height); } catch { ward.skin = null; } res(); };
    img.onerror = () => { ward.skin = null; res(); };
    img.src = src;
  });
}
async function renderSkinPanel() {
  const box = $('#skin-panel');
  if (!state.account) { box.innerHTML = `<h3>Skin</h3><div class="t2">Sign in to see your own skin here and change it.</div><button class="btn main" id="sk-login">Sign in</button>`; $('#sk-login').addEventListener('click', login); return; }
  box.innerHTML = `<h3>Skin</h3><div class="t3" id="sk-status">Loading your skin</div>
    <div class="seg" id="sk-variant"><button aria-pressed="true" data-v="classic">Classic arms</button><button aria-pressed="false" data-v="slim">Slim arms</button></div>
    <div class="acts row"><button class="btn" id="sk-choose">Choose PNG</button><button class="btn main" id="sk-apply" disabled>Apply skin</button></div>
    <div class="acts row"><button class="btn" id="sk-reset">Reset to default</button></div>`;
  
  const status = $('#sk-status');
  const setVar = (v) => { ward.slim = v === 'slim'; $$('#sk-variant button').forEach((b) => b.setAttribute('aria-pressed', b.dataset.v === v));  };
  try {
    const c = await api.skins.current();
    setVar(c.variant === 'slim' ? 'slim' : 'classic');
    if (c.texture) await loadSkin(c.texture);
    status.textContent = c.texture ? `Your current skin, ${c.variant === 'slim' ? 'slim' : 'classic'} arms` : 'Using the default skin';
  } catch (e) { status.textContent = e.message; }
  $$('#sk-variant button').forEach((b) => b.addEventListener('click', () => setVar(b.dataset.v)));
  $('#sk-choose').addEventListener('click', async () => {
    try { const r = await api.skins.choose(); if (!r) return; ward.pending = r.path; await loadSkin(r.texture); $('#sk-apply').disabled = false; status.textContent = 'Preview. Press Apply to put it on your account.'; } catch (e) { fail(e); }
  });
  $('#sk-apply').addEventListener('click', async () => {
    if (!ward.pending) return;
    $('#sk-apply').disabled = true; status.textContent = 'Uploading';
    try { const c = await api.skins.apply(ward.pending, ward.slim ? 'slim' : 'classic'); ward.pending = null; await loadSkin(c.texture); status.textContent = 'Skin applied'; toast('Skin applied to your account'); }
    catch (e) { $('#sk-apply').disabled = false; status.textContent = e.message; fail(e); }
  });
  $('#sk-reset').addEventListener('click', async () => {
    try { const c = await api.skins.reset(); ward.pending = null; await loadSkin(c.texture); status.textContent = 'Back to the default skin'; toast('Skin reset'); } catch (e) { fail(e); }
  });
}

/* ------------------------------------------------------------- your server */
const SRV = { stopped: 'Stopped', installing: 'Installing', starting: 'Starting', running: 'Online', stopping: 'Stopping' };
const srvCon = $('#srv-console');
function addLine(el, line, cls) { const end = el.scrollTop + el.clientHeight >= el.scrollHeight - 30, s = document.createElement('span'); if (cls) s.className = cls; s.textContent = line + '\n'; el.appendChild(s); if (el.childElementCount > 4000) el.firstChild.remove(); if (end) el.scrollTop = el.scrollHeight; }
const srvLog = (l) => addLine(srvCon, String(l).trimEnd());
async function renderSrv() {
  const s = state.server, run = s.state === 'running', busy = ['installing', 'starting', 'stopping'].includes(s.state), c = state.settings.serverConfig || {};
  $('#srv-state').textContent = SRV[s.state] || s.state;
  const t = $('#srv-toggle'); t.textContent = run ? 'Stop server' : busy ? SRV[s.state] + '...' : 'Start server'; t.disabled = busy; t.classList.toggle('main', !run);
  $('#srv-cmd').disabled = !run; $('#srv-prog').hidden = !busy;
  $('#srv-players').textContent = run ? `${(s.players || []).length} of ${c.maxPlayers || 10} online` : '';
  $$('#srv-config select, #srv-config input').forEach((i) => { i.disabled = run || busy; });
  let a = 'Start the server to get one';
  if (run) { let ip = ''; try { ip = await api.server.localIp(); } catch { /* none */ } const lan = (c.port || 25565) === 25565 ? ip : `${ip}:${c.port}`, p = s.public; a = p && p.mapped && p.address ? p.address : p && p.disabled ? `${lan}, same Wi-Fi only` : p && p.error ? `${lan}, same Wi-Fi only (the tunnel failed)` : 'Opening a public address...'; }
  $('#srv-addr').textContent = a;
}
on('srv-toggle', 'click', async () => {
  if (state.server.state === 'running') { try { await api.server.stop(); } catch (e) { fail(e); } return; }
  if (!(state.settings.serverConfig || {}).eulaAccepted) { toast('Accept the Minecraft EULA first', "It's the last switch in Settings on this page"); $('#srv-eula').scrollIntoView({ block: 'center' }); return; }
  srvLog('-- Start ' + new Date().toLocaleTimeString() + ' --');
  try { await api.server.start(); } catch (e) { fail(e); srvLog('[error] ' + e.message); }
});
async function saveServer(patch) { try { await api.server.config(patch); state.settings = await api.settings.get(); renderSrvConfig(); } catch (e) { fail(e); } }
const SRV_IN = [['srv-type', 'type', 'vanilla'], ['srv-port', 'port', 25565, 1], ['srv-maxplayers', 'maxPlayers', 10, 1], ['srv-gamemode', 'gamemode', 'survival'], ['srv-difficulty', 'difficulty', 'normal'], ['srv-motd', 'motd', ''], ['srv-seed', 'seed', ''], ['srv-ram', 'ramMb', 2048, 1]];
const SRV_TG = [['srv-upnp', 'upnp', true], ['srv-whitelist', 'whitelist', false], ['srv-pvp', 'pvp', true], ['srv-online', 'onlineMode', true], ['srv-eula', 'eulaAccepted', false]];
function renderSrvConfig() {
  const c = state.settings.serverConfig || {};
  SRV_IN.forEach(([id, k, d]) => { $('#' + id).value = c[k] || d; });
  SRV_TG.forEach(([id, k, d]) => $('#' + id).classList.toggle('on', c[k] === undefined ? d : !!c[k]));
  range($('#srv-ram')); $('#srv-ram-out').textContent = gb(+$('#srv-ram').value); $('#srv-dir').textContent = c.dir || 'Files are in the launcher folder';
}
function initServer() {
  SRV_IN.forEach(([id, k, , n]) => on(id, 'change', (e) => saveServer({ [k]: n ? +e.target.value : e.target.value })));
  SRV_TG.forEach(([id, k]) => on(id, 'click', (e) => { if (['running', 'starting'].includes(state.server.state)) { toast('Stop the server to change this'); return; } saveServer({ [k]: !e.currentTarget.classList.contains('on') }); }));
  on('srv-ram', 'input', (e) => { range(e.target); $('#srv-ram-out').textContent = gb(+e.target.value); });
  on('srv-open', 'click', () => api.server.openFolder().catch(fail));
  on('srv-browse', 'click', async () => { try { if (await api.server.pickFolder()) { state.settings = await api.settings.get(); renderSrvConfig(); } } catch (e) { fail(e); } });
  on('srv-cmd-form', 'submit', async (e) => { e.preventDefault(); const i = $('#srv-cmd'), c = i.value.trim(); if (!c) return; try { await api.server.command(c); i.value = ''; } catch (x) { fail(x); } });
  api.server.onLog(srvLog);
  api.server.onState((s) => { state.server.state = s; renderSrv(); });
  api.server.onProgress((p) => { $('#srv-bar').style.width = Math.round((p || 0) * 100) + '%'; });
  api.server.onPlayers((l) => { state.server.players = l; renderSrv(); });
  api.server.onPublic((p) => { state.server.public = p; renderSrv(); if (p && p.mapped && p.address) toast('Your server is public', `Friends can join at ${p.address}`); });
  renderSrvConfig();
  api.server.status().then((s) => { state.server = { ...state.server, ...s }; renderSrv(); }).catch(() => {});
}

/* ------------------------------------------------------------- settings */
const range = (r) => r.style.setProperty('--f', ((r.value - r.min) / (r.max - r.min)) * 100 + '%');
async function save(patch) { try { state.settings = await api.settings.set(patch); } catch (e) { fail(e); } return state.settings; }
const SECS = { game: 'Game', java: 'Memory and Java', discord: 'Discord', about: 'About', log: 'Game log' };
function showSec(s) { state.sec = s; $('#sec-title').textContent = SECS[s]; $$('#snav button').forEach((b) => b.classList.toggle('on', b.dataset.sec === s)); $$('.sec').forEach((x) => x.classList.toggle('on', x.dataset.sec === s)); if (s === 'log') logEl.scrollTop = logEl.scrollHeight; }
$('#snav').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) showSec(b.dataset.sec); });
const UPD = { idle: 'Up to date', checking: 'Checking', available: 'An update is available', downloading: 'Downloading', ready: 'Restart to install', error: "Couldn't check", unsupported: 'Updates work in the installed app' };
function renderSettings() {
  const s = state.settings, rec = state.system ? state.system.recommended : s, ram = $('#ram');
  showSec(state.sec || 'game');
  $('#width').value = s.width; $('#height').value = s.height; $('#server-addr').value = s.server || ''; $('#gameDir').textContent = s.gameDir;
  for (const k of ['fullscreen', 'closeOnLaunch', 'joinOnLaunch', 'autoJvm']) $('#' + k).classList.toggle('on', !!s[k]);
  $('#animatedBackground').classList.toggle('on', s.animatedBackground !== false);
  ram.max = Math.max(4096, Math.floor((((state.system && state.system.totalMb) || 16384) * 0.75) / 512) * 512);
  ram.value = s.autoJvm ? rec.ramMb : s.ramMb; ram.disabled = !!s.autoJvm; range(ram);
  $('#ram-out').textContent = gb(+ram.value) + (s.autoJvm ? ', picked for your PC' : '');
  $('#jvmArgs').value = (s.autoJvm ? rec.jvmArgs : s.jvmArgs) || ''; $('#jvmArgs').disabled = !!s.autoJvm; $('#javaPath').textContent = s.javaPath || 'Java 21, downloaded for you';
  api.discord.getAppId().then((v) => { $('#discordAppId').value = v; }).catch(() => {});
  $('#about-ver').firstChild.textContent = `Flower ${state.info.version}`;
  api.updater.state().then((u) => { if (u && u.status) $('#update-status').textContent = UPD[u.status] || ''; }).catch(() => {});
}
for (const k of ['fullscreen', 'closeOnLaunch', 'autoJvm', 'animatedBackground', 'joinOnLaunch']) on(k, 'click', async (e) => {
  const v = !e.currentTarget.classList.contains('on');
  if (k === 'joinOnLaunch' && v && !state.settings.server) { toast('Type a server address first', '', 'error'); return; }
  await save({ [k]: v }); Art.pause(state.settings.animatedBackground === false); renderSettings();
});
on('width', 'change', (e) => save({ width: +e.target.value })); on('height', 'change', (e) => save({ height: +e.target.value }));
on('server-addr', 'change', async (e) => { await save({ server: e.target.value }); renderSettings(); });
on('ram', 'input', (e) => { range(e.target); $('#ram-out').textContent = gb(+e.target.value); }); on('ram', 'change', async (e) => { await save({ ramMb: +e.target.value }); renderSettings(); });
on('jvmArgs', 'change', async (e) => { await save({ jvmArgs: e.target.value.trim() }); });
on('open-dir', 'click', () => api.settings.openGameDir().catch(fail));
on('browse-dir', 'click', async () => { try { const d = await api.settings.pickFolder(); if (d) { await save({ gameDir: d }); await afterSwitch(await api.profiles.list()); } } catch (e) { fail(e); } });
on('browse-java', 'click', async () => { try { const p = await api.settings.pickJava(); if (p) { await save({ javaPath: p }); renderSettings(); } } catch (e) { fail(e); } }); on('clear-java', 'click', async () => { await save({ javaPath: '' }); renderSettings(); });
on('discordAppId', 'change', async (e) => { try { e.target.value = await api.discord.setAppId(e.target.value); toast('Saved'); } catch (x) { fail(x); } });
on('discord-help', 'click', () => window.open('https://discord.com/developers/applications', '_blank')); on('open-gh', 'click', () => window.open('https://github.com/grahamhacky/Flower-Client/releases', '_blank'));
const logEl = $('#log');
function appendLog(l) { addLine(logEl, l, /\b(ERROR|FATAL|Exception)\b|\[error\]/.test(l) ? 'err' : /\bWARN\b|\[warn\]/i.test(l) ? 'a' : ''); }
api.game.onLog(appendLog);
on('copy-log', 'click', async () => { try { await navigator.clipboard.writeText(logEl.textContent); toast('Log copied'); } catch (e) { fail(e); } }); on('clear-log', 'click', () => { logEl.textContent = ''; });

/* ------------------------------------------------------------- updates */
(function () {
  const box = $('#update'), text = $('#update-text'), btn = $('#update-action'); let mode = 'idle';
  const show = (t, b, m) => { mode = m; text.textContent = t; btn.textContent = b; btn.disabled = false; box.hidden = false; };
  api.updater.onAvailable((i) => show(`Flower ${i.version} is out`, 'Download', 'available'));
  api.updater.onProgress(({ percent }) => { if (mode === 'downloading') text.textContent = `Downloading ${Math.round(percent)}%`; });
  api.updater.onReady((i) => show(`Flower ${i.version || ''} is ready`, 'Restart and install', 'ready'));
  api.updater.onError(({ message }) => { if (mode === 'downloading') show(message, 'Try again', 'error'); });
  btn.addEventListener('click', async () => {
    btn.disabled = true;
    try { if (mode === 'ready') await api.updater.install(); else { mode = 'downloading'; text.textContent = 'Starting the download'; await api.updater.download(); } } catch (e) { mode = 'error'; btn.textContent = 'Try again'; btn.disabled = false; fail(e); }
  });
  on('update-dismiss', 'click', () => { box.hidden = true; });
  on('update-check', 'click', (e) => busyBtn(e.currentTarget, 'Checking...', async () => { const r = await api.updater.check(); $('#update-status').textContent = UPD[r && r.status] || ''; }));
})();

/* ------------------------------------------------------------- boot */
on('welcome-go', 'click', () => { sheet('welcome', false); save({ seen3: true }); });
(async function boot() {
  try {
    const [info, settings, account, modules, perfMeta, pres, system, prof, mig] = await Promise.all([api.app.info(), api.settings.get(), api.account.get().catch(() => null), api.modules.get().catch(() => []), api.modules.performance(), api.presets.get(), api.system.get(), api.profiles.list(), api.migration.get().catch(() => null)]);
    Object.assign(state, { info, settings, account, modules, perfMeta, presets: pres.list, system });
    takeProfiles(prof);
    Art.pause(settings.animatedBackground === false);
    await loadInstalled();
    renderAccount(); initServer(); go('play'); refreshPerf();
    if (!settings.seen3) {
      $('#mig').textContent = mig && mig.error ? `Moving your old files didn't finish: ${mig.error}. Nothing was deleted.` : mig && mig.copied ? `${plural(mig.copied.length, 'world')} from your older versions ${mig.copied.length === 1 ? 'was' : 'were'} copied in. The originals are still where they were.` : mig && mig.moved && mig.moved.length ? 'Your worlds and settings came along.' : '';
      sheet('welcome');
    }
    if (!info.flowerBundled) appendLog('[warn] This build has no Flower mod inside.');
  } catch (e) { fail(new Error("Couldn't load your settings: " + e.message)); }
})();
