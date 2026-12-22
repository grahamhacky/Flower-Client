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
/** Updates what's on the page to match new HTML without rebuilding it, so switches slide and nothing flickers. */
function morph(box, html) {
  const t = document.createElement('div'); t.innerHTML = html;
  const kids = (a, b) => {
    while (a.childNodes.length > b.childNodes.length) a.lastChild.remove();
    [...b.childNodes].forEach((n, i) => { const o = a.childNodes[i]; if (!o) a.appendChild(n); else same(o, n); });
  };
  const same = (a, b) => {
    if (a.nodeName !== b.nodeName || (a.nodeName === 'IMG' && a.getAttribute('src') !== b.getAttribute('src'))) { a.replaceWith(b); return; }
    if (a.nodeType !== 1) { if (a.data !== b.data) a.data = b.data; return; }
    for (const { name } of [...a.attributes]) if (name !== 'style' && !b.hasAttribute(name)) a.removeAttribute(name);
    for (const { name, value } of b.attributes) if (a.getAttribute(name) !== value) a.setAttribute(name, value);
    kids(a, b);
  };
  kids(box, t);
}
/** Lets the items in a list come in one after another, once. */
function fresh(box) { box.classList.remove('fresh'); void box.offsetWidth; box.classList.add('fresh'); clearTimeout(box.freshT); box.freshT = setTimeout(() => box.classList.remove('fresh'), 900); }
/** Slides the lit pill behind the chosen button of a nav or a row of tabs. */
function slide(box) {
  const b = $('[aria-current],[aria-pressed=true]', box); let i = $(':scope>.ind', box);
  if (!i) { i = document.createElement('i'); i.className = 'ind now'; box.prepend(i); }
  if (!b || !b.offsetWidth) { i.style.width = '0'; i.classList.add('now'); return; }
  i.style.top = b.offsetTop + 'px'; i.style.height = b.offsetHeight + 'px'; i.style.width = b.offsetWidth + 'px'; i.style.transform = `translateX(${b.offsetLeft}px)`;
  if (i.classList.contains('now')) requestAnimationFrame(() => requestAnimationFrame(() => i.classList.remove('now')));
}
const slides = () => [$('#nav'), ...$$('.page.on .seg')].forEach(slide);
addEventListener('resize', slides); document.fonts.ready.then(slides);
document.addEventListener('pointermove', (e) => { const c = e.target.closest && e.target.closest('.card,.tile,.job'); if (!c) return; const r = c.getBoundingClientRect(); c.style.setProperty('--mx', e.clientX - r.left + 'px'); c.style.setProperty('--my', e.clientY - r.top + 'px'); }, { passive: true });

const state = { settings: null, account: null, info: null, profiles: [], modules: [], perf: null, perfMeta: {}, presets: [], system: null, page: 'play', busy: false, playing: false, server: { state: 'stopped' }, worlds: [], installed: {}, tab: 'screen' };
const on = (id, ev, fn) => $('#' + id).addEventListener(ev, fn);
const busyBtn = async (b, text, fn) => { const t = b.textContent; b.disabled = true; b.textContent = text; try { return await fn(); } catch (e) { fail(e); } finally { b.disabled = false; b.textContent = t; } };

function toast(title, sub = '', kind = 'ok', ms = 5000) {
  const t = document.createElement('div');
  t.className = 'toast ' + kind;
  t.innerHTML = `<b>${esc(title)}</b>${sub ? `<span>${esc(sub)}</span>` : ''}`;
  $('#toasts').appendChild(t);
  while ($('#toasts').childElementCount > 2) $('#toasts').firstChild.remove();
  setTimeout(() => { t.classList.add('out'); setTimeout(() => t.remove(), 240); }, ms);
}
const fail = (e) => toast(e.message || String(e), '', 'error', 8000);
$$('[data-win]').forEach((b) => b.addEventListener('click', () => api.window[b.dataset.win]()));

/* ------------------------------------------------------------- pages + sheets */
const PAGES = ['play', 'discover', 'profiles', 'gallery', 'wardrobe', 'server', 'settings'];
const NAMES = { play: 'Play', discover: 'Mods', profiles: 'My setup', gallery: 'Photos', wardrobe: 'You', server: 'Friends', settings: 'Settings' };
function go(page) {
  const from = PAGES.indexOf(state.page), to = PAGES.indexOf(page), moved = page !== state.page;
  document.body.style.setProperty('--dir', to >= from ? 1 : -1);
  state.page = page;
  document.body.dataset.page = page;
  $$('.page').forEach((p) => p.classList.toggle('on', p.id === page));
  const mark = (b, on) => b && (on ? b.setAttribute('aria-current', 'page') : b.removeAttribute('aria-current'));
  $$('#nav button').forEach((b) => mark(b, b.dataset.page === page));
  mark($('#who'), page === 'wardrobe');
  Art.page(page); slides();
  if (moved && page === 'profiles') fresh($('#pf-body')); if (moved && page === 'discover' && mr.loaded) fresh($('#mr-list'));
  ({ play: renderPlayPage, profiles: renderProfiles, discover: renderDiscover, gallery: loadGallery, wardrobe: startWardrobe, server: renderSrv, settings: renderSettings })[page]();
}
$('#nav').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) { go(b.dataset.page); b.blur(); } });
function sheet(id, show = true) {
  const o = $('#' + id); clearTimeout(o.closeT);
  if (show) { o.classList.remove('out'); o.classList.add('on'); return; }
  if (!o.classList.contains('on')) return;
  o.classList.add('out'); o.closeT = setTimeout(() => o.classList.remove('on', 'out'), 160);
}
const openSheet = () => $('.over.on:not(.out)');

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
    play: { enter: () => play() }, discover: { '/': () => $('#mr-q').focus() },
    gallery: { arrowleft: () => step(-1), arrowright: () => step(1), delete: binShot },
  }[p];
  if (act && act[k]) { e.preventDefault(); act[k](); }
});

/* ------------------------------------------------------------- find anything */
let finds = [], findAt = 0;
function openFind() { if (openSheet()) return; sheet('find'); $('#find-q').value = ''; renderFind(); $('#find-q').focus(); }
function renderFind() {
  const q = $('#find-q').value.trim().toLowerCase(), all = [];
  PAGES.forEach((p) => all.push([NAMES[p], 'page', () => go(p)]));
  state.profiles.forEach((p) => all.push([p.name, p.selected ? 'setup in use' : 'use this setup', () => useProfile(p.id)]));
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
$$('.over').forEach((o) => o.addEventListener('mousedown', (e) => { if (e.target === o && ['find', 'launch', 'hit'].includes(o.id)) sheet(o.id, false); }));

/* ------------------------------------------------------------- account */
function renderAccount() {
  const a = state.account;
  $('#account').innerHTML = a ? `<button class="who" id="who"><img alt="" src="https://mc-heads.net/avatar/${esc(a.name)}/24" />${esc(a.name)}</button>` : '<button class="hb" id="login">Sign in</button>';
  if (a) on('who', 'click', () => go('wardrobe')); else on('login', 'click', login);
  renderPlay();
  if (state.page === 'wardrobe') renderSkinPanel();
}
async function logout() { try { await api.account.logout(); state.account = null; renderAccount(); toast('Signed out'); } catch (e) { fail(e); } }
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
  const s = state.settings, p = cur(), act = perfOn(), st = state.perf;
  $('#go-label').textContent = state.playing ? 'Playing' : state.busy ? 'Starting' : state.account ? 'Play' : 'Sign in';
  $('#go-sub').textContent = !state.account ? 'with your Microsoft account' : `Minecraft 1.21.11${state.profiles.length > 1 ? ', ' + p.name : ''}${s.joinOnLaunch && s.server ? '\njoins ' + s.server : ''}`;
  let t = 'Getting your game ready.', warn = false;
  if (st === false || (act.length && act.every((m) => m.offline))) { warn = true; t = "You're offline, so Flower will use the mods you already have."; }
  else if (st) t = act.some((m) => m.latest && !m.installed) ? 'The first start takes a few minutes while Flower downloads what it needs.' : act.some((m) => m.installed && m.latest && !m.upToDate) ? 'A few updates will install when you press Play.' : "Everything is up to date. You're ready to play.";
  const now = new Date(), left = Math.ceil((new Date(now.getFullYear(), 11, 25) - now) / 864e5);
  $('#xmas').textContent = now.getMonth() !== 11 ? (now.getMonth() === 0 && now.getDate() < 3 ? 'Happy New Year' : '') : left > 1 ? `${left} days until Christmas` : left === 1 ? 'Christmas is tomorrow' : now.getDate() === 25 ? 'Merry Christmas' : '';
  $('#ready').textContent = t; $('#ready').classList.toggle('warn', warn);
}
async function refreshPerf() {
  state.perf = null; renderPlay();
  try { state.perf = await api.modules.status(); } catch { state.perf = false; }
  renderPlay(); if (state.page === 'profiles' && state.tab === 'speed') renderDetail();
}
async function renderPlayPage() {
  renderPlay(); renderServers();
  try { state.worlds = await api.worlds.list(); } catch { state.worlds = []; }
  renderPlay(); renderServers();
}
on('go', 'click', (e) => { Art.puff(e.currentTarget, 44); play(); });
document.addEventListener('click', (e) => { const b = e.target.closest('.btn.main'); if (b && !b.disabled) Art.puff(b, 12); });

const pings = new Map();
function renderServers() {
  const list = state.settings.servers, w = state.worlds[0];
  const rm = (i, n) => `<button class="rm" data-del="${i}" aria-label="Remove ${esc(n)}"><i></i></button>`;
  const bars = (p) => { const n = p && !p.err ? (p.ms < 60 ? 4 : p.ms < 120 ? 3 : p.ms < 220 ? 2 : 1) : 0; return `<span class="bars" aria-hidden="true">${[6, 10, 14, 18].map((h, i) => `<i class="${i < n ? 'on' : ''}" style="height:${h}px"></i>`).join('')}</span>`; };
  morph($('#jump'), (w ? `<div class="job" role="button" tabindex="0" data-world="${esc(w.name)}"><span><b>${esc(w.name)}</b><span class="t2">Your world, ${ago(w.lastPlayed)}</span></span></div>` : '') + list.map((s, i) => {
    const p = pings.get(s.address), n = s.name || s.address;
    return `<div class="job" role="button" tabindex="0" data-join="${i}"><span><b>${esc(n)}</b><span class="t2">${!p ? 'Checking' : p.err ? 'Offline right now' : `${num(p.online)} playing, ${p.ms} ms`}</span></span>${bars(p)}${rm(i, n)}</div>`;
  }).join('') + '<button class="job add" data-add><span><b>Add a server</b><span class="t2">Join it in one click</span></span></button>');
  for (const s of list) {
    const p = pings.get(s.address);
    if (p && Date.now() - p.at < 30000) continue;
    pings.set(s.address, { ...(p || {}), at: Date.now() }); if (!p) pings.delete(s.address);
    api.servers.ping(s.address).then((r) => pings.set(s.address, { ...r, at: Date.now() }), (e) => pings.set(s.address, { err: e.message, at: Date.now() })).then(() => { if (state.page === 'play') renderServers(); });
  }
}
async function jump(e) {
  const d = e.target.closest('[data-del]'), t = e.target.closest('.job'); if (!t) return;
  if (d) return saveServers(state.settings.servers.filter((_, i) => i !== +d.dataset.del));
  if (t.dataset.world) play({ world: t.dataset.world });
  else if (t.dataset.join) play({ server: state.settings.servers[+t.dataset.join].address });
  else addServer();
}
$('#jump').addEventListener('click', jump);
$('#jump').addEventListener('keydown', (e) => { if ((e.key === 'Enter' || e.key === ' ') && e.target.matches('div.job')) { e.preventDefault(); jump(e); } });
async function saveServers(list) { try { state.settings.servers = await api.servers.save(list); renderServers(); return true; } catch (e) { fail(e); } }
async function addServer() {
  const before = state.settings.servers;
  const a = await ask({ title: 'Add a server', text: 'Type the address you would use in Minecraft, like play.hypixel.net.', value: '', ok: 'Add server', check: (v) => (before.some((s) => s.address === v) ? 'You already added that one.' : '') });
  if (a && await saveServers([...before, { name: '', address: a }]) && state.settings.servers.length === before.length) toast("That address doesn't look right", 'It should look like play.example.net', 'error');
}

/* ------------------------------------------------------------- launching */
const STEPS = ['Signing you in', 'Getting Java', 'Setting up mods', 'Checking your mods', 'Opening Minecraft'];
function renderSteps(pct, text) {
  const k = pct < 0.04 ? 0 : pct < 0.2 ? 1 : pct < 0.24 ? 2 : pct < 0.36 ? 3 : 4;
  morph($('#steps'), STEPS.map((t, n) => `<div class="step ${n < k ? 'done' : n === k ? 'now' : ''}">${t}</div>`).join(''));
  $('#launch-bar').style.width = pct * 100 + '%'; $('#launch-pct').textContent = Math.round(pct * 100) + '%';
  if (text) $('#launch-text').textContent = text;
}
async function play(opts = {}) {
  if (state.playing) { toast('Minecraft is already running'); return; }
  if (state.busy) { sheet('launch'); return; }
  if (!state.account) return login();
  state.busy = true; renderPlay(); Art.storm(true);
  $('#launch-title').textContent = opts.world ? `Opening ${opts.world}` : opts.server ? `Joining ${opts.server}` : `Starting ${cur().name}`;
  renderSteps(0.01, 'Getting ready'); sheet('launch');
  appendLog(`-- Launch ${new Date().toLocaleTimeString()} (${cur().name}) --`);
  try { await api.game.launch(opts); }
  catch (e) {
    state.busy = false; Art.storm(false); renderPlay(); sheet('launch', false); fail(e); appendLog('[error] ' + e.message);
    if (/sign in/i.test(e.message)) { state.account = await api.account.get().catch(() => null); renderAccount(); }
  }
}
on('launch-hide', 'click', () => sheet('launch', false));
on('launch-log', 'click', () => { sheet('launch', false); go('settings'); showSec('log'); });
api.game.onProgress(({ pct, text }) => renderSteps(pct, text));
api.game.onState((s) => {
  if (s === 'starting') renderSteps(0.97, 'Minecraft is opening');
  if (s === 'running') { state.playing = true; renderSteps(1, 'Have fun'); setTimeout(() => { sheet('launch', false); Art.storm(false); Art.pause(true); }, 1200); renderPlay(); }
  if (s === 'closed') { state.busy = state.playing = false; Art.storm(false); Art.pause(state.settings.animatedBackground === false); sheet('launch', false); api.profiles.list().then((r) => { takeProfiles(r); return api.modules.get(); }).then((m) => { state.modules = m; go(state.page); refreshPerf(); }).catch(fail); }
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
const STYLE = { pvp: ['PvP', 'Combos, reach, totems and keys'], survival: ['Survival', 'Coordinates, biome and days'], clean: ['Clean', 'Just FPS and zoom'] };
const styleOn = (k) => { const on = state.styles && state.styles[k]; return on && state.modules.every((m) => ['discord', 'crosshair', 'hitcolor'].includes(m.id) || m.enabled === on.includes(m.id)); };
/** What each one looks like in game, so nobody has to guess from the name. */
const ICON = {"armor": "<path d=\"M12 3l7.5 2.5v6c0 4.7-3.2 7.8-7.5 9.5-4.3-1.7-7.5-4.8-7.5-9.5v-6z\"/>", "biome": "<path d=\"M12 3l5 6.5h-2.5L19 16H5l4.5-6.5H7zM12 16v5\"/>", "clock": "<circle cx=\"12\" cy=\"12\" r=\"9\"/><path d=\"M12 7v5l3.3 2\"/>", "combo": "<path d=\"M12.5 3c.8 3.6 5.5 5.6 5.5 11a6 6 0 0 1-12 0c0-2.4 1.2-3.8 2.2-5 .5 1.4 1.2 2 2 2.2C10 8 10.6 5 12.5 3z\"/>", "coords": "<path d=\"M12 21s7-6.2 7-11.3a7 7 0 0 0-14 0C5 14.8 12 21 12 21z\"/><circle cx=\"12\" cy=\"9.8\" r=\"2.4\"/>", "counter": "<path d=\"M5 8.5h14l1 11.5H4z\"/><path d=\"M8.5 8.5a3.5 3.5 0 0 1 7 0\"/>", "cps": "<rect x=\"6\" y=\"3\" width=\"12\" height=\"18\" rx=\"6\"/><path d=\"M12 3v7M6 10h12\"/>", "crosshair": "<path d=\"M12 3v6M12 15v6M3 12h6M15 12h6\"/>", "day": "<circle cx=\"12\" cy=\"12\" r=\"4\"/><path d=\"M12 3v1.5M12 19.5V21M3 12h1.5M19.5 12H21M5.6 5.6l1 1M17.4 17.4l1 1M18.4 5.6l-1 1M6.6 17.4l-1 1\"/>", "direction": "<circle cx=\"12\" cy=\"12\" r=\"9\"/><path d=\"M15.5 8.5l-2 5-5 2 2-5z\"/>", "discord": "<path d=\"M4 5h16v11.5h-8.5L7 20.5v-4H4z\"/><path d=\"M8.5 10.7h.01M12 10.7h.01M15.5 10.7h.01\"/>", "effects": "<path d=\"M9.5 3h5M10.5 3v6L5.3 17.5A2.3 2.3 0 0 0 7.3 21h9.4a2.3 2.3 0 0 0 2-3.5L13.5 9V3M7.5 15h9\"/>", "fps": "<path d=\"M4.2 17.5a9 9 0 1 1 15.6 0\"/><path d=\"M12 13.5l4-4.5\"/>", "heart": "<path class=\"f\"  d=\"M12 20.5s-9-5.2-9-11.4A5 5 0 0 1 12 6.3a5 5 0 0 1 9 2.8c0 6.2-9 11.4-9 11.4z\"/>", "hitcolor": "<path d=\"M12 3.5s6.5 6.6 6.5 11a6.5 6.5 0 0 1-13 0c0-4.4 6.5-11 6.5-11z\"/>", "memory": "<rect x=\"6.5\" y=\"6.5\" width=\"11\" height=\"11\" rx=\"2\"/><path d=\"M10 3v3.5M14 3v3.5M10 17.5V21M14 17.5V21M3 10h3.5M3 14h3.5M17.5 10H21M17.5 14H21\"/>", "ping": "<path d=\"M4.5 19v-3M9.5 19v-6.5M14.5 19V9M19.5 19V5\"/>", "pops": "<path d=\"M12 20s-8-4.7-8-10.2A4.3 4.3 0 0 1 12 7.5a4.3 4.3 0 0 1 8 2.3C20 15.3 12 20 12 20z\"/><path d=\"M12.5 8.5L10.5 12h3l-2 3.5\"/>", "reach": "<path d=\"M3 12h18M6.5 8L3 12l3.5 4M17.5 8l3.5 4-3.5 4\"/>", "server": "<rect x=\"3.5\" y=\"4\" width=\"17\" height=\"6.5\" rx=\"2\"/><rect x=\"3.5\" y=\"13.5\" width=\"17\" height=\"6.5\" rx=\"2\"/><path d=\"M7.5 7.3h.01M7.5 16.8h.01\"/>", "speed": "<path d=\"M13 3L5 13.5h6L10 21l8-10.5h-6z\"/>", "togglesprint": "<path d=\"M5 6l6 6-6 6M13 6l6 6-6 6\"/>", "zoom": "<circle cx=\"10.5\" cy=\"10.5\" r=\"6.5\"/><path d=\"M15.5 15.5L21 21M10.5 8v5M8 10.5h5\"/>"};
const LOOK = Object.fromEntries(Object.entries({"target": "<div class=\"hud tgt\"><i>@heart@</i><div><b>Opponent</b><em></em></div></div>", "reach": "<div class=\"hud\">@reach@<b>2.84</b><s>blocks</s></div>", "combo": "<div class=\"hud\">@combo@<b>7</b><s>hits</s></div>", "pops": "<div class=\"hud\">@pops@<s>You</s><b>0</b><s>Them</s><b>1</b></div>", "cps": "<div class=\"hud\">@cps@<b>9 | 2</b><s>CPS</s></div>", "counter": "<div class=\"hud\">@counter@<b>3</b><s>totems</s></div>", "armor": "<div class=\"hud\">@armor@<b>81%</b></div>", "fps": "<div class=\"hud\">@fps@<b>240</b><s>FPS</s></div>", "ping": "<div class=\"hud\">@ping@<b>41</b><s>ms</s></div>", "coords": "<div class=\"hud\">@coords@<b>12  64  -208</b></div>", "direction": "<div class=\"hud\">@direction@<b>North</b></div>", "speed": "<div class=\"hud\">@speed@<b>5.6</b><s>blocks/s</s></div>", "effects": "<div class=\"hud\">@effects@<b>Speed II</b><s>0:48</s></div>", "biome": "<div class=\"hud\">@biome@<b>Cherry grove</b></div>", "server": "<div class=\"hud\">@server@<b>play.example.net</b></div>", "day": "<div class=\"hud\">@day@<b>Day 128</b></div>", "clock": "<div class=\"hud\">@clock@<b>3:12 PM</b></div>", "memory": "<div class=\"hud\">@memory@<b>1.4 / 4.0</b><s>GB</s></div>", "togglesprint": "<div class=\"hud\">@togglesprint@<b>Always sprinting</b></div>", "discord": "<div class=\"hud\">@discord@<b>Playing Flower</b></div>", "zoom": "<div class=\"hud\">@zoom@<b>Hold C</b></div>", "hitcolor": "<div class=\"hud\">@hitcolor@<b>Ouch</b></div>", "crosshair": "<div class=\"hud bare\">@crosshair@</div>", "keystrokes": "<div class=\"hk\"><b class=\"d\">W</b><span><b>A</b><b>S</b><b>D</b></span></div>"}).map(([k, v]) => [k, v.replace(/@(\w+)@/g, (_, n) => `<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]}</svg>`)]));
$('#tabs').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; const box = $('#pf-body'); box.style.setProperty('scroll-behavior', 'auto'); state.tab = b.dataset.v; box.innerHTML = ''; renderDetail(); box.scrollTop = 0; box.style.removeProperty('scroll-behavior'); fresh(box); });
function renderProfiles() { renderDetail(); }
function renderDetail() {
  $$('#tabs button').forEach((b) => b.setAttribute('aria-pressed', b.dataset.v === state.tab));
  slide($('#tabs'));
  const box = $('#pf-body'); morph(box, ({ screen: tabScreen, speed: tabSpeed, mods: tabMods, setups: tabSetups })[state.tab](!!$('details[open]', box)));
}
const tiles = (list) => `<div class="tiles">${list.map(([a, v, n, d, on]) => `<button class="tile ${on ? 'on' : ''}" data-${a}="${v}"><b>${esc(n)}</b><span>${esc(d)}</span></button>`).join('')}</div>`;
const tabScreen = () => `<p>Pick a style, or click anything below to turn it on or off. </p>
  ${tiles(Object.entries(STYLE).map(([k, [n, d]]) => ['style', k, n, d, styleOn(k)]))}
  ${[['PvP', 'For fighting'], ['HUD', 'Handy info'], ['World', 'About the world'], ['Utility', 'Extras']].map(([c, n]) => `<h2>${n}</h2><div class="mods">${state.modules.filter((m) => m.category === c).map((m) => `<button class="tile mod ${m.enabled ? 'on' : ''}" data-mod="${m.id}" aria-pressed="${m.enabled}"><div class="pv">${LOOK[m.id] || ''}</div><div class="ft"><span><b>${esc(m.name)}</b>${esc(m.desc)}</span><i class="tg ${m.enabled ? 'on' : ''}"></i></div></button>`).join('')}</div>`).join('')}
  <p>To change colors, sizes and where things sit, press <kbd>Right Shift</kbd> in game.</p>`;
function tabSpeed(open) {
  const s = state.settings, l = s.lastLaunch, sum = l ? l.mods + l.files + l.load : 1;
  const perf = Object.entries(state.perfMeta).map(([slug, m]) => ({ slug, ...m, ...((state.perf || []).find((x) => x.slug === slug) || {}) }));
  const tag = (m) => (m.fromPack ? 'comes with your modpack' : state.perf === null ? 'checking' : state.perf === false || m.offline ? 'offline' : !m.latest ? 'no 1.21.11 version yet' : m.latest.version);
  return `<p>Choose how Minecraft should run. Not sure? Let Flower check your PC and pick for you.</p>
  ${tiles(state.presets.map((x) => ['preset', x.key, x.name, x.desc, s.fpsPreset === x.key]))}
  <button class="btn main xl" data-a="bench">Check my PC</button>
  <div style="height:22px"></div>
  <details class="panel" ${open ? 'open' : ''}><summary>Speed mods Flower looks after</summary>${perf.map((m) => `<div class="tr"><span>${esc(m.name)}<small>${esc(m.desc)}, ${esc(tag(m))}</small></span>${m.fromPack ? '' : `<button class="tg ${s.performanceMods[m.slug] ? 'on' : ''}" data-perf="${esc(m.slug)}" aria-label="${esc(m.name)}"></button>`}</div>`).join('')}</details>
  ${l ? `<div class="panel"><b>Your last start took ${Math.round(sum)} seconds</b>${[['Checking mods', l.mods], ['Game files', l.files], ['Opening the game', l.load]].map(([n, t]) => `<div class="tr" style="padding:5px 0"><span style="width:150px">${n}</span><span class="cells"><i style="width:${Math.max(2, (t / sum) * 100)}%"></i></span><span>${t.toFixed(1)} s</span></div>`).join('')}</div>` : ''}`;
}
const tabMods = () => { const added = Object.entries(state.installed); return `<p>${added.length ? `Everything you've added to ${esc(cur().name)}.` : "You haven't added any mods yet. Flower already includes the ones that make the game faster."}</p>
  ${added.map(([id, x]) => `<div class="row"><span class="g"><b>${esc(x.title)}</b><span class="t2">${esc(x.dependency ? 'Needed by another mod' : KIND[x.type] || 'Mod')}</span></span><button class="btn" data-rm="${esc(id)}">Remove</button></div>`).join('')}
  <div class="acts"><button class="btn main" data-a="more">Find mods</button><button class="btn" data-a="open">Open mods folder</button></div>`; };
const tabSetups = () => `<p>A setup is a separate set of mods and settings. Make one for PvP and one for survival, and swap any time. Your worlds and photos are in all of them.</p>
  ${state.profiles.map((p) => `<div class="row ${p.selected ? 'on' : ''}" data-id="${esc(p.id)}"><span class="g"><b>${esc(p.name)}</b><span class="t2">${plural(p.mods, 'mod')}, ${ago(p.lastPlayed)}</span></span>${p.selected ? `<button class="btn" data-a="code">Share</button><button class="btn" data-a="dup">Copy</button><button class="btn" data-a="rename">Rename</button>${p.id === 'main' ? '' : '<button class="btn" data-a="del">Delete</button>'}` : '<button class="btn main" data-a="use">Use this</button>'}</div>`).join('')}
  <div class="acts"><button class="btn main" data-a="new">New setup</button><button class="btn" data-a="import">Use a friend's code</button><button class="btn" data-a="file">Open a modpack file</button></div>`;
async function useStyle(k) { try { state.modules = await api.modules.style(k); if (state.page === 'profiles') renderDetail(); return true; } catch (e) { fail(e); } }
const KIND = { mod: 'Mod', resourcepack: 'Resource pack', shader: 'Shader' };
async function loadInstalled() { try { state.installed = await api.modrinth.installed(); } catch { state.installed = {}; } }
async function afterSwitch(r) {
  takeProfiles(r);
  await Promise.all([api.modules.get().then((m) => { state.modules = m; }), loadInstalled()]);
  go(state.page); refreshPerf();
}
async function useProfile(id) { if (id === cur().id) return; try { await afterSwitch(await api.profiles.use(id)); toast(`Switched to ${cur().name}`); } catch (e) { fail(e); } }
async function newProfile() { const n = await ask({ title: 'New setup', text: 'It keeps your controls and starts with no added mods.', value: '', ok: 'Make setup' }); if (n) try { await afterSwitch(await api.profiles.create({ name: n })); toast(`Made ${cur().name}`); } catch (e) { fail(e); } }
async function duplicate() { const p = cur(), n = await ask({ title: `Copy ${p.name}`, text: 'Give the copy a name.', value: p.name + ' copy', ok: 'Copy' }); if (n) try { await afterSwitch(await api.profiles.create({ name: n, copyFrom: p.id })); toast(`Made ${cur().name}`); } catch (e) { fail(e); } }
async function copyCode() { try { await api.profiles.code(cur().id); toast('Share code copied', 'Send it to a friend. They paste it in My setup, under Setups. Your account and worlds are not in it.'); } catch (e) { fail(e); } }
async function importCode() {
  const c = await ask({ title: "Use a friend's code", text: 'Paste the code here. Your own setup stays as it is.', value: '', ok: 'Add setup', check: (v) => (v.startsWith('flower1.') ? '' : 'A Flower code starts with flower1.') });
  if (!c) return;
  toast('Adding the setup', 'Its mods are downloading');
  try { const r = await api.profiles.import(c); await afterSwitch(r); toast(`${r.name} is ready`, r.missed ? `${plural(r.missed, 'mod')} couldn't be downloaded` : `${plural(r.mods, 'mod')} installed`); } catch (e) { fail(e); }
}
async function packFile() { try { const r = await api.packs.file(); if (r) { await afterSwitch(r); toast(`${r.name} is ready`, `${plural(r.files, 'file')} added as its own setup`); } } catch (e) { fail(e); } }
async function removeProfile() {
  const p = cur();
  if (!(await ask({ title: `Delete ${p.name}?`, text: 'Its mods and settings go to the recycle bin. Worlds and screenshots are shared, so they stay.', ok: 'Delete' }))) return;
  try { await afterSwitch(await api.profiles.remove(p.id)); toast(`Deleted ${p.name}`); } catch (e) { fail(e); }
}
async function setModule(id, v) { try { state.modules = await api.modules.set(id, v); if (state.page === 'profiles') renderDetail(); else toast(`${state.modules.find((m) => m.id === id).name} ${v ? 'on' : 'off'}`); } catch (e) { fail(e); } }
async function setPerf(slug, v) { await save({ performanceMods: { [slug]: v }, fpsPreset: 'custom' }); if (state.perf) state.perf.forEach((m) => { if (m.slug === slug) m.enabled = v; }); if (state.page === 'profiles') renderDetail(); else toast(`${state.perfMeta[slug].name} ${v ? 'on' : 'off'}`); renderPlay(); }
$('#pf-body').addEventListener('click', async (e) => {
  const b = e.target.closest('button'); if (!b) return;
  const d = b.dataset;
  if (d.mod) return setModule(d.mod, !b.classList.contains('on'));
  if (d.style) { if (await useStyle(d.style)) toast(`${STYLE[d.style][0]} style is on`); return; }
  if (d.perf) return setPerf(d.perf, !b.classList.contains('on'));
  if (d.preset) { try { const r = await api.presets.apply(d.preset); state.settings = r.settings; await refreshPerf(); toast(`${$('b', b).textContent} is on`); } catch (x) { fail(x); } return; }
  if (d.rm) { b.disabled = true; try { await api.modrinth.uninstall(d.rm); await loadInstalled(); takeProfiles(await api.profiles.list()); renderProfiles(); } catch (x) { fail(x); } return; }
  ({ use: () => useProfile(b.closest('[data-id]').dataset.id), new: newProfile, import: importCode, file: packFile, dup: duplicate, code: copyCode, del: removeProfile, more: () => go('discover'), open: () => api.folders.open().catch(fail),
    rename: async () => { const p = cur(), n = await ask({ title: 'Rename this setup', value: p.name, ok: 'Rename' }); if (n) { takeProfiles(await api.profiles.rename(p.id, n)); renderProfiles(); } },
    bench: () => busyBtn(b, 'Testing...', async () => { const r = await api.bench.run(); if (await ask({ title: `${r.presetName} fits your PC`, text: `${r.cpu}, ${r.gpu}, ${gb(r.ramMb)}. ${r.reason}`, ok: `Use ${r.presetName}` })) { state.settings = (await api.presets.apply(r.preset)).settings; await refreshPerf(); } }) }[d.a] || (() => {}))();
});

/* ------------------------------------------------------------- discover */
const mr = { type: 'mod', sort: 'downloads', q: '', cat: '', hits: [], total: 0, id: 0, sel: null, data: null, busy: null, loaded: false };
const HINT = { mod: ['Search mods', 'Mods add new things to your game. Every one here works with 1.21.11.'], modpack: ['Search modpacks', 'A modpack is a whole set of mods in one click. It gets its own setup, so yours is safe.'], resourcepack: ['Search texture packs', 'Texture packs change how blocks and items look. Turn them on in game, in Options.'], shader: ['Search shaders', 'Shaders add realistic light and water. They need a good graphics card.'] };
function hint() { const h = HINT[mr.type]; $('#mr-q').placeholder = h[0]; $('#mr-hint').textContent = h[1]; }
function renderDiscover() { hint(); if (!mr.loaded) { loadCats(); search(true); } else renderHits(); }
const press = (box, b) => { $$('button', box).forEach((x) => x.setAttribute('aria-pressed', x === b)); slide(box); };
$('#mr-types').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; press($('#mr-types'), b); mr.type = b.dataset.v; mr.cat = ''; hint(); loadCats(); search(true); });
on('mr-sort', 'change', (e) => { mr.sort = e.target.value; search(true); });
on('mr-cat', 'change', (e) => { mr.cat = e.target.value; search(true); });
let mrTimer; on('mr-q', 'input', (e) => { clearTimeout(mrTimer); mrTimer = setTimeout(() => { mr.q = e.target.value.trim(); mr.sort = mr.q ? 'relevance' : 'downloads'; $('#mr-sort').value = mr.sort; search(true); }, 300); });
async function loadCats() { const t = mr.type; let c = []; try { c = await api.modrinth.categories(t); } catch { /* offline */ } if (t === mr.type) $('#mr-cat').innerHTML = '<option value="">Everything</option>' + c.map((x) => `<option value="${esc(x)}">${esc(x[0].toUpperCase() + x.slice(1).replace(/-/g, ' '))}</option>`).join(''); }
async function search(fresh0) {
  const id = ++mr.id;
  if (fresh0) { mr.hits = []; mr.loaded = false; mr.error = null; mr.sel = mr.data = null; renderHits(); }
  try {
    const r = await api.modrinth.search({ type: mr.type, query: mr.q, sort: mr.sort, category: mr.cat, offset: mr.hits.length, limit: 30 });
    if (id !== mr.id) return;
    mr.total = r.total; mr.hits = mr.hits.concat(r.hits);
  } catch (e) { if (id !== mr.id) return; mr.error = e.message; }
  mr.loaded = !mr.error; await loadInstalled(); renderHits(); if (fresh0) fresh($('#mr-list'));
}
const pic = (src) => (src ? `<img alt="" loading="lazy" src="${esc(src)}" />` : '<span class="ph"></span>');
const canRemove = (h) => state.installed[h.id] && mr.type !== 'modpack';
function hitBtn(h) {
  if (mr.busy && mr.busy.id === h.id) return `<button class="btn" disabled data-busy>${Math.round(mr.busy.pct * 100)}%</button>`;
  return h.managed ? '<span class="t2">Built in</span>' : canRemove(h) ? '<button class="btn" data-rm>Remove</button>' : `<button class="btn main" data-add>${mr.type === 'modpack' ? 'Install' : 'Add'}</button>`;
}
function renderHits() {
  const box = $('#mr-list');
  if (mr.error) { box.innerHTML = `<div class="empty full">Couldn't reach Modrinth, the site mods come from. Check your internet and try again.<div class="acts"><button class="btn main" data-again>Try again</button></div></div>`; return; }
  morph(box, !mr.loaded && !mr.hits.length ? Array.from({ length: 9 }, (_, i) => `<div class="card skel"><span style="width:60px;height:60px"></span><div class="tx"><span style="width:${50 + (i * 17) % 35}%;height:18px;margin-bottom:9px"></span><span style="height:12px;margin-bottom:6px"></span><span style="width:72%;height:12px"></span></div></div>`).join('') : mr.hits.map((h) => `<div class="card ${canRemove(h) || h.managed ? 'added' : ''}" role="button" tabindex="0" data-id="${esc(h.id)}">${pic(h.icon)}<div class="tx"><b>${esc(h.title)}</b><p>${esc(h.description)}</p></div>${hitBtn(h)}</div>`).join('') + (mr.hits.length < mr.total ? '<button class="btn full" data-more>Show more</button>' : '') || '<div class="empty full">Nothing found. Try another word.</div>');
}
$('#mr-list').addEventListener('click', (e) => {
  const b = e.target.closest('button'), c = e.target.closest('.card');
  if (c) { const h = mr.hits.find((x) => x.id === c.dataset.id); if (b) return 'add' in b.dataset ? addHit(h) : 'rm' in b.dataset ? removeHit(h) : null; return openHit(h.id); }
  if (!b) return;
  if ('more' in b.dataset) { b.disabled = true; search(false); } else search(true);
});
$('#mr-list').addEventListener('keydown', (e) => { if (e.key === 'Enter' && e.target.matches('.card')) { e.preventDefault(); openHit(e.target.dataset.id); } });
on('hit-x', 'click', () => sheet('hit', false));
document.addEventListener('error', (e) => { if (e.target.tagName === 'IMG') e.target.style.visibility = 'hidden'; }, true);
async function openHit(id) {
  mr.sel = id; mr.data = null;
  renderHit(); sheet('hit'); $('#mr-detail').scrollTop = 0;
  try { const d = await api.modrinth.project(id); if (mr.sel === id) { mr.data = d; renderHit(); } } catch (e) { if (mr.sel === id) $('#mr-detail').innerHTML = `<div class="empty">Couldn't load this one. ${esc(e.message)}</div>`; }
}
function renderHit() {
  const box = { set innerHTML(v) { morph($('#mr-detail'), v); } }, h = mr.hits.find((x) => x.id === mr.sel), p = mr.data; if (!h) return;
  box.innerHTML = `<div class="top">${pic(h.icon)}<div><h2 class="huge" style="margin:0">${esc(h.title)}</h2><span class="t2">by ${esc(h.author)}, ${num(h.downloads)} downloads</span></div></div><p style="font-size:18px;color:var(--ink)">${esc(h.description)}</p>
    <div class="acts" style="padding:4px 0 0">${hitBtn(h).replace('class="btn', 'class="btn xl')}<button class="btn xl" data-web>See it on Modrinth</button></div>
    ${mr.type === 'shader' ? '<p style="margin-top:12px">The first shader also adds Iris, the mod that runs them.</p>' : ''}
    ${p ? `${p.gallery[0] ? `<img class="shot1" alt="" src="${esc(p.gallery[0].url)}" />` : ''}<div class="md">${md(p.body)}</div>` : '<p style="margin-top:14px">Loading...</p>'}`;
}
$('#mr-detail').addEventListener('click', (e) => {
  const l = e.target.closest('[data-href]'); if (l) { window.open(l.dataset.href, '_blank'); return; }
  const b = e.target.closest('button'), h = mr.hits.find((x) => x.id === mr.sel); if (!b || !h) return;
  if ('web' in b.dataset) window.open(`https://modrinth.com/${mr.type}/${h.slug}`, '_blank'); else if ('add' in b.dataset) addHit(h); else if ('rm' in b.dataset) removeHit(h);
});
async function afterHit() { await loadInstalled(); takeProfiles(await api.profiles.list()); if (state.page === 'discover') { renderHits(); renderHit(); } }
async function removeHit(h) { try { await api.modrinth.uninstall(h.id); await afterHit(); toast(`Removed ${h.title}`); } catch (e) { fail(e); } }
async function addHit(h) {
  if (mr.busy) { toast('One at a time', `${mr.busy.title} is still installing`); return; }
  const type = mr.type;
  mr.busy = { id: h.id, title: h.title, pct: 0 }; renderHits(); renderHit();
  try {
    if (type === 'modpack') { const r = await api.packs.install(h.id); mr.busy = null; await afterSwitch(r); toast(`${r.name} is ready`, 'It has its own setup. Press Play to start it.'); }
    else { const got = await api.modrinth.install(h.id); mr.busy = null; toast(`Added ${h.title}`, got.length > 1 ? `It also needed ${got.slice(0, -1).join(', ')}` : 'It loads the next time you press Play'); }
  } catch (x) { mr.busy = null; fail(x); }
  await afterHit();
}
let busyAt = 0;
function busyTick(pct) { if (!mr.busy) return; mr.busy.pct = pct; const n = performance.now(); if (n - busyAt < 120 && pct < 1) return; busyAt = n; $$('[data-busy]').forEach((b) => { b.textContent = Math.round(pct * 100) + '%'; }); }
api.modrinth.onProgress(({ pct }) => busyTick(pct));
api.packs.onProgress(({ pct }) => busyTick(pct));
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
  $$('.stack button').forEach((b) => { b.disabled = !s; });
  $('#gl-when').textContent = s ? new Date(s.t).toLocaleString([], { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' }) : 'No photos yet'; $('#gl-place').textContent = s ? s.place : '';
  $$('#gl-strip button').forEach((b, i) => { b.classList.toggle('on', i === gl.at); if (i === gl.at) b.scrollIntoView({ block: 'nearest', inline: 'nearest' }); });
  if (!s) { $('#gl-empty').textContent = 'Press F2 while you play to take a photo. It shows up here.'; return; }
  try { const img = new Image(); img.src = await api.gallery.full(s.name); await img.decode(); if (id !== gl.n) return; gl.img = img; paintShot(); } catch { if (id === gl.n) fail(new Error("That screenshot couldn't be opened.")); }
}
function paintShot() {
  const cv = $('#gl-big'), i = gl.img; if (!i) return;
  cv.width = i.naturalWidth; cv.height = i.naturalHeight;
  const g = cv.getContext('2d'); g.drawImage(i, 0, 0); cv.animate([{ opacity: 0.25, transform: 'scale(.985)' }, { opacity: 1, transform: 'none' }], { duration: 260, easing: 'ease-out' });
  $('#gl-text').textContent = gl.art ? 'Back to the photo' : 'Turn into text art'; $('#gl-save').hidden = !gl.art;
  if (!gl.art) return;
  // each cell becomes one character, tinted with the picture's own colour
  const W = cv.width, H = cv.height, fs = Math.max(8, Math.round(W / 170)), cw = fs * 0.6, ch = fs * 1.1, C = Math.floor(W / cw), R = Math.floor(H / ch), o = document.createElement('canvas');
  o.width = C; o.height = R; const oc = o.getContext('2d'); oc.drawImage(i, 0, 0, C, R);
  const d = oc.getImageData(0, 0, C, R).data, L = new Float32Array(C * R); let lo = 1, hi = 0;
  for (let k = 0; k < L.length; k++) { L[k] = (d[k * 4] * 0.3 + d[k * 4 + 1] * 0.59 + d[k * 4 + 2] * 0.11) / 255; lo = Math.min(lo, L[k]); hi = Math.max(hi, L[k]); }
  g.fillStyle = '#0f0d0f'; g.fillRect(0, 0, W, H); g.font = `600 ${fs}px "Commit Mono"`; g.textBaseline = 'top';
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
async function binShot() { const s = shot(); if (!s || !(await ask({ title: 'Delete this photo?', text: 'It goes to your recycle bin, so you can still get it back.', ok: 'Delete' }))) return; try { await api.gallery.trash(s.name); loadGallery(); } catch (e) { fail(e); } }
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
  if (!state.account) { box.innerHTML = `<b>Your skin</b><p class="t2" style="margin:6px 0 14px">Sign in to see your skin here and change it.</p><button class="btn main" id="sk-login">Sign in</button>`; $('#sk-login').addEventListener('click', login); return; }
  box.innerHTML = `<b>Your skin</b><div class="t2" id="sk-status">Loading your skin</div>
    <div class="seg" id="sk-variant"><button aria-pressed="true" data-v="classic">Classic arms</button><button aria-pressed="false" data-v="slim">Slim arms</button></div>
    <div class="acts" style="padding:0"><button class="btn" id="sk-choose">Pick a skin file</button><button class="btn main" id="sk-apply" disabled>Wear it</button><button class="btn" id="sk-reset">Default skin</button><button class="btn" id="sk-out">Sign out</button></div>`;
  $('#sk-out').addEventListener('click', logout);
  
  const status = $('#sk-status');
  const setVar = (v) => { ward.slim = v === 'slim'; $$('#sk-variant button').forEach((b) => b.setAttribute('aria-pressed', b.dataset.v === v)); slide($('#sk-variant')); };
  try {
    const c = await api.skins.current();
    setVar(c.variant === 'slim' ? 'slim' : 'classic');
    if (c.texture) await loadSkin(c.texture);
    status.textContent = c.texture ? `Your current skin, ${c.variant === 'slim' ? 'slim' : 'classic'} arms` : 'Using the default skin';
  } catch (e) { status.textContent = e.message; }
  $$('#sk-variant button').forEach((b) => b.addEventListener('click', () => setVar(b.dataset.v)));
  $('#sk-choose').addEventListener('click', async () => {
    try { const r = await api.skins.choose(); if (!r) return; ward.pending = r.path; await loadSkin(r.texture); $('#sk-apply').disabled = false; status.textContent = 'This is a preview. Press Wear it to use it.'; } catch (e) { fail(e); }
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
  $('#srv-addr').textContent = a; $('#srv-copy').disabled = !run || !/[.:]\S/.test(a) || /\.\.\.$/.test(a); $('#srv-copy').dataset.v = a.split(',')[0];
}
on('srv-copy', 'click', async (e) => { try { await navigator.clipboard.writeText(e.currentTarget.dataset.v); toast('Address copied', 'Send it to your friends'); } catch (x) { fail(x); } });
on('eula-read', 'click', () => window.open('https://aka.ms/MinecraftEULA', '_blank'));
on('srv-toggle', 'click', async () => {
  if (state.server.state === 'running') { try { await api.server.stop(); } catch (e) { fail(e); } return; }
  if (!(state.settings.serverConfig || {}).eulaAccepted) { toast('Accept the Minecraft EULA first', "It's the switch under the steps"); $('#eula-row').scrollIntoView({ block: 'center' }); return; }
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
const SECS = { game: 'Game', java: 'Memory', discord: 'Discord', about: 'Updates', log: 'Game log' };
function showSec(s) { state.sec = s; $('#sec-title').textContent = SECS[s]; $$('#snav button').forEach((b) => b.classList.toggle('on', b.dataset.sec === s)); $$('.sec').forEach((x) => x.classList.toggle('on', x.dataset.sec === s)); if (s === 'log') logEl.scrollTop = logEl.scrollHeight; }
$('#snav').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) showSec(b.dataset.sec); });
const UPD = { idle: 'Up to date', checking: 'Checking', available: 'An update is available', downloading: 'Downloading', ready: 'Restart to install', error: "Couldn't check", unsupported: 'Updates work in the installed app' };
function renderSettings() {
  const s = state.settings, rec = state.system ? state.system.recommended : s, ram = $('#ram');
  showSec(state.sec || 'game');
  $('#width').value = s.width; $('#height').value = s.height; $('#server-addr').value = s.server || ''; $('#gameDir').textContent = s.gameDir;
  for (const k of ['fullscreen', 'closeOnLaunch', 'joinOnLaunch', 'autoJvm']) $('#' + k).classList.toggle('on', !!s[k]);
  $('#animatedBackground').classList.toggle('on', s.animatedBackground !== false); $('#boost').classList.toggle('on', s.boost !== false);
  ram.max = Math.max(4096, Math.floor((((state.system && state.system.totalMb) || 16384) * 0.75) / 512) * 512);
  ram.value = s.autoJvm ? rec.ramMb : s.ramMb; ram.disabled = !!s.autoJvm; range(ram);
  $('#ram-out').textContent = gb(+ram.value) + (s.autoJvm ? ', picked for your PC' : '');
  $('#jvmArgs').value = (s.autoJvm ? rec.jvmArgs : s.jvmArgs) || ''; $('#jvmArgs').disabled = !!s.autoJvm; $('#javaPath').textContent = s.javaPath || 'Java 21, downloaded for you';
  api.discord.getAppId().then((v) => { $('#discordAppId').value = v; }).catch(() => {});
  $('#about-ver').firstChild.textContent = `Flower ${state.info.version}`;
  api.updater.state().then((u) => { if (u && u.status) $('#update-status').textContent = UPD[u.status] || ''; }).catch(() => {});
}
for (const k of ['fullscreen', 'closeOnLaunch', 'autoJvm', 'animatedBackground', 'joinOnLaunch', 'boost']) on(k, 'click', async (e) => {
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
setTimeout(() => document.body.classList.remove('boot'), 3200);
const wStep = (n) => [1, 2, 3].forEach((k) => { $('.step' + k).hidden = k !== n; });
$('#w-styles').innerHTML = Object.entries(STYLE).map(([k, [n, d]]) => `<button class="tile" data-style="${k}"><b>${n}</b><span>${d}</span></button>`).join('');
$('#w-styles').addEventListener('click', async (e) => { const b = e.target.closest('[data-style]'); if (b && await useStyle(b.dataset.style)) wStep(2); });
on('w-auto', 'click', (e) => busyBtn(e.currentTarget, 'Checking...', async () => { const r = await api.bench.run(); state.settings = (await api.presets.apply(r.preset)).settings; $('#w-result').textContent = `${r.presetName} fits your PC, so that's what you'll get.`; refreshPerf(); wStep(3); }));
on('w-skip', 'click', () => { $('#w-result').textContent = 'You can check your PC later under My setup, Speed.'; wStep(3); });
on('welcome-go', 'click', () => { sheet('welcome', false); save({ seen3: true, seen31: true }); });
(async function boot() {
  try {
    const [info, settings, account, modules, perfMeta, pres, system, prof, mig] = await Promise.all([api.app.info(), api.settings.get(), api.account.get().catch(() => null), api.modules.get().catch(() => []), api.modules.performance(), api.presets.get(), api.system.get(), api.profiles.list(), api.migration.get().catch(() => null)]);
    Object.assign(state, { info, settings, account, modules, perfMeta, presets: pres.list, system });
    takeProfiles(prof);
    Art.pause(settings.animatedBackground === false);
    await loadInstalled(); state.styles = info.styles;
    renderAccount(); initServer(); go('play'); refreshPerf();
    if (!settings.seen3) {
      $('#mig').textContent = mig && mig.error ? `Moving your old files didn't finish: ${mig.error}. Nothing was deleted.` : mig && mig.copied ? `${plural(mig.copied.length, 'world')} from your older versions ${mig.copied.length === 1 ? 'was' : 'were'} copied in. The originals are still where they were.` : mig && mig.moved && mig.moved.length ? 'Your worlds and settings came along.' : '';
      wStep(1); sheet('welcome');
    } else if (!settings.seen31) { toast('Flower has a simpler look', 'Profiles moved to My setup. Nothing of yours changed.', 'ok', 9000); save({ seen31: true }); }
    if (!info.flowerBundled) appendLog('[warn] This build has no Flower mod inside.');
  } catch (e) { fail(new Error("Couldn't load your settings: " + e.message)); }
})();
