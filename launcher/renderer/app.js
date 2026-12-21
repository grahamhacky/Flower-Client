'use strict';
/* Flower 2.0 launcher renderer. Talks to the main process only through window.flower (preload.js). */

const api = window.flower;
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const gb = (mb) => (mb / 1024).toFixed(mb % 1024 ? 1 : 0) + ' GB';
const fmtNum = (n) => (n >= 1e6 ? (n / 1e6).toFixed(n >= 1e7 ? 0 : 1) + 'M' : n >= 1e3 ? (n / 1e3).toFixed(n >= 1e4 ? 0 : 1) + 'K' : String(n));
function ago(ms) {
  if (!ms) return '';
  const s = (Date.now() - ms) / 1000;
  if (s < 90) return 'just now';
  if (s < 3600) return Math.round(s / 60) + ' minutes ago';
  if (s < 86400) { const h = Math.round(s / 3600); return h === 1 ? 'an hour ago' : h + ' hours ago'; }
  const d = Math.round(s / 86400);
  return d === 1 ? 'yesterday' : d < 30 ? d + ' days ago' : new Date(ms).toLocaleDateString();
}
const THEMES = { aurora: 'Frozen Aurora', lagoon: 'Sunset Lagoon', bloom: 'Cherry Dusk' };
const themeFor = (id) => { let h = 0; for (const c of String(id)) h = (h * 31 + c.charCodeAt(0)) >>> 0; return ['aurora', 'lagoon', 'bloom'][h % 3]; };

const state = { settings: null, account: null, info: null, versions: [], instances: [], modules: [], perfStatus: null, presets: [], system: null, page: 'home', busy: false, server: { state: 'stopped' }, worlds: [] };

/* ------------------------------------------------------------- toasts */
function toast(title, sub = '', kind = 'ok', ms = 5000) {
  if (kind === 'info') kind = 'ok';
  const t = document.createElement('div');
  t.className = 'toast lg pill ' + kind;
  t.style.setProperty('--ms', ms + 'ms');
  t.innerHTML = `<span class="ok">${ico(kind === 'error' ? 'x' : 'check')}</span><div><b>${esc(title)}</b>${sub ? `<span>${esc(sub)}</span>` : ''}</div><i class="tb"></i>`;
  $('#toasts').appendChild(t);
  requestAnimationFrame(() => requestAnimationFrame(() => t.classList.add('on')));
  setTimeout(() => { t.classList.remove('on'); setTimeout(() => t.remove(), 600); }, ms);
}
const fail = (e) => toast(e.message || String(e), '', 'error', 8000);

/* ------------------------------------------------------------- icons + chrome */
function paintIcons(root = document) {
  $$('[data-i]', root).forEach((el) => { if (!el.dataset.iDone) { el.insertAdjacentHTML('afterbegin', ico(el.dataset.i)); el.dataset.iDone = 1; } });
}
$('#mark').innerHTML = flowerMark(24);
$('#wmark').innerHTML = flowerMark(54);
$$('[data-win]').forEach((b) => b.addEventListener('click', () => api.window[b.dataset.win]()));

/* ------------------------------------------------------------- background */
const bgCanvas = $('#bg');
function applyLook() {
  const s = state.settings;
  FlowerBG.set(bgCanvas, s.menuBackground);
  FlowerBG.paused = s.animatedBackground === false;
  document.body.classList.remove('accent-mint', 'accent-ice', 'accent-sun');
  if (s.accent && s.accent !== 'petal') document.body.classList.add('accent-' + s.accent);
  document.body.style.setProperty('--frost', s.glass);
  document.body.classList.toggle('frosted', s.glass > 0.5);
  $$('.lens').forEach((el) => { el.dataset.blur = String(Math.round(3 + s.glass * 14 + (el.classList.contains('deep') ? 6 : 0))); el._lensKey = null; });
  applyLenses(document.getElementById(state.page) || document);
  applyLenses($('header.top'));
}

/* ------------------------------------------------------------- navigation */
const nav = $('#nav');
function go(page) {
  if (!document.getElementById(page)) page = 'home';
  state.page = page;
  $$('.page').forEach((p) => p.classList.toggle('on', p.id === page));
  $$('button', nav).forEach((b) => b.toggleAttribute('aria-current', b.dataset.page === page));
  UI.drop(nav);
  const el = document.getElementById(page);
  UI.segs(el); UI.count(el); UI.pour(el);
  requestAnimationFrame(() => applyLenses(el));
  if (page === 'home') renderHome();
  if (page === 'instances') renderInstances();
  if (page === 'mods') renderModsPage();
  if (page === 'modrinth') renderModrinth();
  if (page === 'wardrobe') startWardrobe();
  if (page === 'settings') renderSettings();
}
nav.addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) go(b.dataset.page); });
document.addEventListener('keydown', (e) => {
  if (e.ctrlKey && /^[1-7]$/.test(e.key)) go(['home', 'instances', 'mods', 'modrinth', 'wardrobe', 'server', 'settings'][+e.key - 1]);
  if (e.key === 'Escape') $$('.overlay.on').forEach((o) => { if (o.id !== 'welcome') o.classList.remove('on'); });
});
const sheet = (id, on = true) => { const o = $('#' + id); o.classList.toggle('on', on); if (on) { paintIcons(o); requestAnimationFrame(() => applyLenses(o)); } };

/* ------------------------------------------------------------- account */
function renderAccount() {
  const box = $('#account'), a = state.account;
  if (a) {
    box.innerHTML = `<img alt="" src="https://mc-heads.net/avatar/${esc(a.id)}/68" /><div class="who"><b>${esc(a.name)}</b><span>Microsoft account</span></div><button class="btn icon sm" id="logout" aria-label="Sign out" title="Sign out">${ico('exit')}</button>`;
    $('img', box).addEventListener('error', (e) => e.target.remove());
    $('#logout').addEventListener('click', async () => { await api.account.logout(); state.account = null; renderAccount(); toast('Signed out'); });
  } else {
    box.innerHTML = `<button class="btn sm" id="login"><span class="ms"><i style="background:#f25022"></i><i style="background:#7fba00"></i><i style="background:#00a4ef"></i><i style="background:#ffb900"></i></span>Sign in</button>`;
    $('#login').addEventListener('click', login);
  }
  renderPlay();
  renderGreeting();
}
async function login() {
  try {
    $('#play-sub').textContent = 'Finish signing in in the Microsoft window';
    state.account = await api.account.login();
    renderAccount();
    toast(`Signed in as ${state.account.name}`);
    renderSkinPanel();
  } catch (e) { renderPlay(); fail(e); }
}
function renderGreeting() {
  const h = new Date().getHours();
  const part = h < 5 ? 'Up late' : h < 12 ? 'Good morning' : h < 18 ? 'Good afternoon' : 'Good evening';
  const g = $('#greet');
  g.lastChild.nodeType === 3 ? (g.lastChild.textContent = state.account ? `${part}, ${state.account.name}` : 'Sign in to play') : g.append(part);
}

/* ------------------------------------------------------------- instances */
const cur = () => state.instances.find((i) => i.selected) || { id: state.settings.mcVersion, name: 'Minecraft ' + state.settings.mcVersion, mods: 0, worlds: 0 };
const verInfo = (id) => state.versions.find((v) => v.id === id) || {};
async function loadInstances() {
  try { state.instances = await api.instances.list(); } catch (e) { fail(e); }
}
async function selectInstance(id) {
  if (!id || id === state.settings.mcVersion) return;
  try {
    const r = await api.instances.select(id);
    state.settings = r.settings; state.instances = r.list;
    state.perfStatus = null; state.modules = await api.modules.get().catch(() => []);
    mr.loaded = false; mr.hits = []; mr.cats = null;
    toast(`Switched to ${cur().name}`, 'Its own mods, worlds and settings are loaded');
    renderPlay(); go(state.page);
    refreshPerfStatus();
  } catch (e) { fail(e); }
}
function instMenu(anchor) {
  closeMenus();
  const m = document.createElement('div');
  m.className = 'menu lg deep';
  m.innerHTML = state.instances.map((i) => `<button data-id="${esc(i.id)}" class="${i.selected ? 'on' : ''}">${esc(i.name)}<span>${esc(i.id)}</span></button>`).join('') + `<div class="sep" style="margin:4px 0"></div><button data-new>${ico('plus')}New instance</button><button data-all>${ico('stack')}Manage instances</button>`;
  document.body.appendChild(m);
  const r = anchor.getBoundingClientRect();
  m.style.left = r.left + 'px'; m.style.top = r.bottom + 10 + 'px';
  applyLenses(m);
  m.addEventListener('click', (e) => {
    const b = e.target.closest('button'); if (!b) return;
    closeMenus();
    if (b.dataset.id) selectInstance(b.dataset.id);
    else if (b.hasAttribute('data-new')) openNewInstance();
    else go('instances');
  });
  setTimeout(() => document.addEventListener('click', closeMenus, { once: true }), 0);
}
function closeMenus() { $$('.menu').forEach((m) => m.remove()); }
$('#inst-sw').addEventListener('click', (e) => { e.stopPropagation(); instMenu($('#inst-sw')); });

function openNewInstance() {
  const have = new Set(state.instances.filter((i) => i.exists).map((i) => i.id));
  $('#vlist').innerHTML = state.versions.map((v) => `<button data-id="${esc(v.id)}" class="${have.has(v.id) ? 'has' : ''}"><b>${esc(v.id)}</b><span>${have.has(v.id) ? 'Already an instance' : v.flower ? 'Flower built in' : v.added ? 'New release, performance mods' : 'Performance mods only'}</span></button>`).join('');
  sheet('newinst');
}
$('#vlist').addEventListener('click', async (e) => {
  const b = e.target.closest('button[data-id]'); if (!b) return;
  sheet('newinst', false);
  await selectInstance(b.dataset.id);
  await loadInstances();
  if (state.page === 'instances') renderInstances();
});
$('#newinst-x').addEventListener('click', () => sheet('newinst', false));

function renderInstances() {
  const grid = $('#igrid');
  grid.innerHTML = state.instances.map((i) => `<button class="inst lg lens ${i.selected ? 'sel' : ''}" data-blur="5" data-id="${esc(i.id)}"><canvas data-thumb="${themeFor(i.id)}"></canvas><div class="n"><b>${esc(i.name)}</b><span class="chip"><b>${esc(i.id)}</b></span></div><div class="facts"><span>${ico('mods')}${i.mods} mods</span><span>${ico('globe')}${i.worlds} ${i.worlds === 1 ? 'world' : 'worlds'}</span><span>${ico('clock')}${i.lastPlayed ? ago(i.lastPlayed) : 'not played'}</span></div></button>`).join('')
    + `<button class="inst lg clear new press lens" data-blur="4" id="inst-new"><div><div class="pl">${ico('plus')}</div><b class="h">New instance</b><div class="t3 sm" style="margin-top:4px">Any version from 1.16.5 to ${esc(state.versions[0] ? state.versions[0].id : '')}</div></div></button>`;
  $$('canvas[data-thumb]', grid).forEach((c, k) => FlowerBG.still(c, c.dataset.thumb, 3000 + k * 1700));
  $$('.inst[data-id]', grid).forEach((b) => b.addEventListener('click', () => selectInstance(b.dataset.id)));
  $('#inst-new').addEventListener('click', openNewInstance);
  const i = cur(), v = verInfo(i.id), mem = memNow();
  const java = parseInt(i.id, 10) >= 26 ? 25 : 21;
  $('#inst-detail').innerHTML = `<div class="card lg deep lens" data-blur="12" style="padding:20px">
      <div class="row" style="justify-content:space-between"><div style="min-width:0"><input class="field d3" id="inst-name" value="${esc(i.name)}" style="height:36px;width:220px;font:660 19px var(--display)" spellcheck="false" /><div class="t3 sm" style="margin-top:6px">${v.flower ? 'Flower is built in for this version' : 'Fabric and performance mods'}</div></div><button class="btn rose sm" id="inst-play">${ico('play')}Play</button></div>
      <div class="kv"><div><span>Minecraft</span><b>${esc(i.id)}</b></div><div><span>Loader</span><b>Fabric</b></div><div><span>Java</span><b>${java}, downloaded for you</b></div><div><span>Memory</span><b>${gb(mem)}</b></div></div>
      <div class="sep"></div>
      <div class="tree">${[['mods', 'mods', `${i.mods} mods, only for ${i.id}`], ['saves', 'globe', `${i.worlds} ${i.worlds === 1 ? 'world' : 'worlds'}`], ['config', 'gear', 'Keybinds, video and Flower HUD'], ['resourcepacks', 'image', 'Resource packs'], ['screenshots', 'image', 'Screenshots']].map(([sub, ic, d]) => `<div class="li" data-sub="${sub}"><span class="fi">${ico(ic)}</span><div class="grow"><b>${sub}</b><span>${esc(d)}</span></div>${ico('right')}</div>`).join('')}</div>
      <div class="row" style="gap:8px;margin-top:8px"><button class="btn sm" id="inst-open">${ico('folder')}Open instance folder</button></div>
    </div>`;
  $('#inst-play').addEventListener('click', () => play());
  $('#inst-open').addEventListener('click', () => api.instances.open(i.id).catch(fail));
  $$('#inst-detail .li[data-sub]').forEach((r) => r.addEventListener('click', () => api.instances.open(i.id, r.dataset.sub).catch(fail)));
  $('#inst-name').addEventListener('change', async (e) => { try { state.instances = await api.instances.rename(i.id, e.target.value); renderInstances(); renderPlay(); } catch (err) { fail(err); } });
  requestAnimationFrame(() => applyLenses($('#instances')));
}

/* ------------------------------------------------------------- home */
function memNow() {
  const s = state.settings;
  return s.autoJvm && state.system ? state.system.recommended.ramMb : s.ramMb;
}
function renderPlay() {
  if (!state.settings) return;
  const i = cur(), btn = $('#play');
  btn.classList.toggle('busy', state.busy);
  btn.classList.toggle('signin', !state.account && !state.busy);
  $('#play-label').textContent = state.busy ? 'Starting' : state.account ? 'Play' : 'Sign in';
  const joining = state.settings.joinOnLaunch && state.settings.server;
  $('#play-sub').textContent = !state.account ? 'with Microsoft' : joining ? `Joins ${state.settings.server}` : state.worlds[0] && verInfo(i.id).quickPlay !== false && quickPlayOk(i.id) ? `Or open ${state.worlds[0].name} below` : `Minecraft ${i.id}`;
  $('#inst-title').textContent = i.name;
  $('#sw-name').textContent = i.name;
  $('#sw-sub').textContent = `${i.id} instance`;
  FlowerBG.still($('#inst-thumb'), themeFor(i.id), 5000);
}
const quickPlayOk = (id) => { const [a, b] = String(id).split('.').map((n) => parseInt(n, 10) || 0); return a > 1 || (a === 1 && b >= 20); };
function renderReady() {
  const box = $('#ready'), st = state.perfStatus;
  const on = st ? st.filter((m) => m.enabled) : [];
  let cls = 'wait', icon = 'refresh', title = 'Checking mods', sub = 'Asking Modrinth for this version';
  if (st === false) { cls = 'warn'; icon = 'globe'; title = 'Offline'; sub = 'Cached mods will be used'; }
  else if (st && on.length && on.every((m) => m.offline)) { cls = 'warn'; icon = 'globe'; title = "Couldn't reach Modrinth"; sub = 'Mods you already have will be used'; }
  else if (st) {
    const missing = on.filter((m) => !m.latest && !m.offline), updates = on.filter((m) => m.latest && !m.upToDate);
    if (missing.length) { cls = 'warn'; icon = 'bolt'; title = `${on.length - missing.length} of ${on.length} performance mods`; sub = `${missing.map((m) => m.name).join(', ')} ${missing.length === 1 ? 'has' : 'have'} no build for ${cur().id} yet`; }
    else if (updates.length) { cls = ''; icon = 'download'; title = `${updates.length} ${updates.length === 1 ? 'update' : 'updates'} ready`; sub = `${updates.map((m) => `${m.name} ${m.latest.version}`).slice(0, 2).join(', ')} install when you press Play`; }
    else { cls = ''; icon = 'check'; title = 'Ready to play'; sub = on.length ? `All ${on.length} performance mods are current` : 'Performance mods are off'; }
    const b = $('#mods-badge'); b.hidden = !updates.length; b.textContent = updates.length;
  }
  box.className = 'ready ' + cls;
  box.innerHTML = `<span class="ok">${ico(icon)}</span><div><b>${esc(title)}</b><span>${esc(sub)}</span></div>`;
}
async function refreshPerfStatus() {
  state.perfStatus = null; renderReady();
  try { state.perfStatus = await api.modules.status(); } catch { state.perfStatus = false; }
  renderReady();
  if (state.page === 'mods' && mods.tab === 'perf') renderModList();
}
async function renderHome() {
  if (!state.settings) return;
  renderPlay(); renderReady();
  const i = cur(), v = verInfo(i.id), on = Object.values(state.settings.performanceMods).filter(Boolean).length;
  $('#home-chips').innerHTML = `<span class="chip">Minecraft <b>${esc(i.id)}</b></span><span class="chip">Fabric</span><span class="chip"><b>${i.mods}</b> mods</span><span class="chip"><b>${i.worlds}</b> ${i.worlds === 1 ? 'world' : 'worlds'}</span>${v.flower ? '<span class="chip"><span class="dot"></span>Flower built in</span>' : '<span class="chip">Performance only</span>'}`;
  $('#stats').innerHTML = `<div class="stat lg pill lens" data-blur="4"><div><div class="v num">${gb(memNow())}</div><div class="l">Memory${state.settings.autoJvm ? ', picked for your PC' : ''}</div></div></div><div class="stat lg pill lens" data-blur="4"><div><div class="v num">${parseInt(i.id, 10) >= 26 ? 'Java 25' : 'Java 21'}</div><div class="l">Downloaded for ${esc(i.id)}</div></div></div><div class="stat lg pill lens" data-blur="4"><div><div class="v num">${on}</div><div class="l">Performance mods on</div></div></div>`;
  try { state.worlds = await api.instances.worlds(i.id); } catch { state.worlds = []; }
  const w = $('#worlds');
  if (!state.worlds.length) {
    w.innerHTML = `<div class="world lg none lens" data-blur="5"><span class="tile" style="background:rgba(255,255,255,.14)">${ico('globe')}</span><div><b>No worlds in this instance yet</b><div class="t3 sm">Press Play and create one. Worlds from your older 1.21 instances were copied in here the first time Flower 3 started.</div></div></div>`;
  } else {
    w.innerHTML = state.worlds.slice(0, 3).map((x, k) => `<button class="world lg lens" data-blur="5" data-world="${esc(x.name)}"><div class="tw">${x.icon ? `<img alt="" src="${x.icon}" />` : `<canvas data-thumb="${['bloom', 'aurora', 'lagoon'][k % 3]}"></canvas>`}${quickPlayOk(i.id) ? `<span class="go">${ico('play')}</span>` : ''}</div><div class="meta"><b>${esc(x.name)}</b><span>${esc(ago(x.lastPlayed))}</span></div></button>`).join('');
    $$('canvas[data-thumb]', w).forEach((c, k) => FlowerBG.still(c, c.dataset.thumb, 2500 + k * 2100));
    if (quickPlayOk(i.id)) $$('.world[data-world]', w).forEach((b) => b.addEventListener('click', () => play({ world: b.dataset.world })));
  }
  renderPlay();
  renderHomeServer();
  renderHomeJoin();
  requestAnimationFrame(() => applyLenses($('#home')));
}
$('#open-saves').addEventListener('click', () => api.instances.open(cur().id, 'saves').catch(fail));
function renderHomeServer() {
  const s = state.server, running = s.state === 'running', busy = ['installing', 'starting', 'stopping'].includes(s.state);
  const pub = s.public && s.public.mapped && s.public.address;
  $('#home-server').innerHTML = `<div class="hd"><span class="h">Your server</span><button class="lnk" id="hs-manage">Manage</button></div>
    <div class="li srvmini"><span class="tile" style="background:linear-gradient(160deg,#ff9ac2,#e2457f)">${ico('server')}</span><div class="grow"><b class="st"><i class="dotst ${running ? 'on' : ''}"></i>${running ? 'Online' : busy ? 'Starting' : 'Stopped'}</b><span>${running ? esc(pub || 'Getting a public address') : `${esc((state.settings.serverConfig || {}).mcVersion || '')} ${esc((state.settings.serverConfig || {}).type || '')}, friends join for free`}</span></div><button class="btn sm ${running ? '' : 'rose'}" id="hs-toggle" ${busy ? 'disabled' : ''}>${running ? 'Stop' : 'Start'}</button></div>
    ${running && s.players && s.players.length ? `<div class="t3 sm" style="padding:4px 6px 0">${s.players.length} online: ${esc(s.players.slice(0, 4).join(', '))}</div>` : ''}`;
  $('#hs-manage').addEventListener('click', () => go('server'));
  $('#hs-toggle').addEventListener('click', toggleServer);
}
function renderHomeJoin() {
  const s = state.settings;
  $('#home-join').innerHTML = `<div class="hd"><span class="h">Jump into a server</span><span class="toggle ${s.joinOnLaunch ? 'on' : ''}" id="hj-toggle"></span></div>
    <input class="field" id="hj-addr" placeholder="play.example.net" value="${esc(s.server || '')}" style="width:100%" spellcheck="false" />
    <div class="t3 sm" style="margin-top:8px">${s.joinOnLaunch && s.server ? 'Play connects straight to this server.' : 'Turn on to skip the menus and connect when the game opens.'}</div>`;
  $('#hj-addr').addEventListener('change', async (e) => { await save({ server: e.target.value }); renderHomeJoin(); renderPlay(); });
  $('#hj-toggle').addEventListener('click', async (e) => {
    const on = e.currentTarget.classList.contains('on');
    if (on && !state.settings.server) { e.currentTarget.classList.remove('on'); toast('Enter a server address first'); return; }
    await save({ joinOnLaunch: on }); renderHomeJoin(); renderPlay();
  });
}
$('#whats-new').addEventListener('click', () => { renderMigration(); sheet('welcome'); });

/* ------------------------------------------------------------- play + launch sheet */
const STEPS = [
  ['auth', 'Signing in', 'Your Microsoft account'],
  ['java', 'Java', 'The version this instance needs'],
  ['fabric', 'Fabric loader', 'Installed once per version'],
  ['mods', 'Performance mods', 'Newest builds for this exact version'],
  ['game', 'Minecraft', 'Game files and libraries'],
];
function stageOf(pct) { return pct < 0.04 ? 0 : pct < 0.2 ? 1 : pct < 0.24 ? 2 : pct < 0.36 ? 3 : 4; }
function renderSteps(pct, text) {
  const k = stageOf(pct);
  $('#steps').innerHTML = STEPS.map(([, t, d], n) => `<div class="step ${n < k ? 'done' : n === k ? 'now' : ''}"><span class="s">${n < k ? ico('check') : ''}</span><div class="grow"><b>${t}</b><span>${esc(n === k && text ? text : d)}</span></div></div>`).join('');
  $('#rc').setAttribute('stroke-dashoffset', 97.4 * (1 - pct));
  $('#rp').textContent = Math.round(pct * 100) + '%';
}
async function play(opts = {}) {
  if (state.busy) { sheet('launch'); return; }
  if (!state.account) return login();
  state.busy = true; renderPlay();
  $('#launch-title').textContent = `Starting ${cur().name}`;
  $('#launch-text').textContent = opts.world ? `Opening ${opts.world}` : 'Checking every mod against Modrinth for this version';
  renderSteps(0.01, '');
  sheet('launch');
  appendLog(`— Launch ${new Date().toLocaleTimeString()} (${cur().id}) —`);
  try { await api.game.launch(opts); }
  catch (e) {
    state.busy = false; renderPlay(); sheet('launch', false); fail(e); appendLog('[error] ' + e.message);
    if (/sign in/i.test(e.message)) { state.account = await api.account.get().catch(() => null); renderAccount(); }
  }
}
$('#play').addEventListener('click', () => play());
$('#launch-hide').addEventListener('click', () => sheet('launch', false));
$('#launch-log').addEventListener('click', () => { sheet('launch', false); go('settings'); showSec('log'); });
api.game.onProgress(({ pct, text }) => renderSteps(pct, text));
api.game.onState((s) => {
  if (s === 'starting') { renderSteps(0.97, 'Starting the game'); $('#launch-text').textContent = 'Minecraft is opening'; }
  if (s === 'running') { renderSteps(1, 'Running'); $('#launch-text').textContent = 'Have fun'; setTimeout(() => sheet('launch', false), 1600); $('#play-label').textContent = 'Playing'; }
  if (s === 'closed') { state.busy = false; renderPlay(); sheet('launch', false); loadInstances().then(() => state.page === 'home' && renderHome()); refreshPerfStatus(); }
});
api.game.onError((m) => fail(new Error(m)));
api.game.onUpdated((list) => toast(`${list.length === 1 ? 'Updated' : list.length + ' mods updated'}`, list.join(', ')));
let lastCrash = null;
api.game.onParked((list) => toast(`${list.length === 1 ? '1 mod' : list.length + ' mods'} set aside`, `Not built for 1.21.11: ${list.map((p) => p.file).join(', ')}`));
api.game.onCrash((r) => {
  lastCrash = r;
  $('#crash-cause').textContent = r.cause;
  $('#crash-hint').innerHTML = `<b>What to try:</b> ${esc(r.hint)}`;
  $('#crash-tail').textContent = (r.tail || []).join('\n');
  $('#crash-file').hidden = !r.file;
  sheet('crash');
});
$('#crash-close').addEventListener('click', () => sheet('crash', false));
$('#crash-file').addEventListener('click', () => lastCrash && api.game.openLog(lastCrash.file).catch(fail));
$('#crash-log').addEventListener('click', () => { sheet('crash', false); go('settings'); showSec('log'); });

/* ------------------------------------------------------------- game log */
const logEl = $('#log');
let logLines = 0;
function appendLog(line) {
  const atBottom = logEl.scrollTop + logEl.clientHeight >= logEl.scrollHeight - 30;
  const span = document.createElement('span');
  if (/\bWARN\b|\[warn\]/i.test(line)) span.className = 'warn';
  if (/\b(ERROR|FATAL|Exception)\b|\[error\]/.test(line)) span.className = 'err';
  span.textContent = line + '\n';
  logEl.appendChild(span);
  if (++logLines > 4000) { logEl.firstChild.remove(); logLines--; }
  if (atBottom) logEl.scrollTop = logEl.scrollHeight;
}
api.game.onLog(appendLog);
$('#copy-log').addEventListener('click', async () => { await navigator.clipboard.writeText(logEl.textContent); toast('Log copied'); });
$('#clear-log').addEventListener('click', () => { logEl.textContent = ''; logLines = 0; });

/* ------------------------------------------------------------- mods page */
const mods = { tab: 'perf' };
function renderModsPage() {
  const i = cur();
  $('#mods-title').textContent = `Mods in ${i.name}`;
  const others = state.instances.filter((x) => !x.selected && x.exists).map((x) => x.name);
  $('#mods-sub').textContent = `Only the ${i.id} instance uses this list.${others.length ? ` ${others.slice(0, 2).join(' and ')} keep${others.length === 1 ? 's' : ''} ${others.length === 1 ? 'its' : 'their'} own.` : ''}`;
  const vs = state.instances.filter((x) => x.exists || x.selected).slice(0, 4);
  $('#vseg').innerHTML = vs.map((x) => `<button aria-pressed="${x.selected}" data-id="${esc(x.id)}">${esc(x.id)}</button>`).join('');
  $('#vseg').dataset.w = ''; $('#vseg .ind') && $('#vseg .ind').remove();
  $$('#vseg button').forEach((b) => b.addEventListener('click', () => selectInstance(b.dataset.id)));
  $('#n-perf').textContent = Object.values(state.settings.performanceMods).filter(Boolean).length;
  $('#n-flower').textContent = state.modules.filter((m) => m.enabled).length;
  api.modrinth.installed().then((m) => { mr.installed = m; $('#n-yours').textContent = Object.keys(m).length || ''; }).catch(() => {});
  UI.segs($('#mods'));
  renderModList();
}
$('#mtabs').addEventListener('click', (e) => {
  const b = e.target.closest('button'); if (!b) return;
  mods.tab = b.dataset.tab;
  renderModList();
});
function modsBanner() {
  const ban = $('#mods-banner'), st = state.perfStatus;
  const updates = st ? st.filter((m) => m.enabled && m.latest && !m.upToDate) : [];
  if (mods.tab === 'perf' && updates.length) {
    ban.hidden = false;
    ban.innerHTML = `<span class="tile" style="background:rgba(255,255,255,.9);color:#16a27a">${ico('refresh')}</span><div class="grow"><b>${updates.length} ${updates.length === 1 ? 'update' : 'updates'} ready for ${esc(cur().id)}</b><span>${esc(updates.map((m) => `${m.name} ${m.latest.version}`).join(', '))} ${updates.length === 1 ? 'installs' : 'install'} the next time you press Play.</span></div>`;
  } else ban.hidden = true;
  requestAnimationFrame(() => applyLenses($('#mods')));
}
function renderModList() {
  const list = $('#mlist'), side = $('#mods-side');
  modsBanner();
  if (mods.tab === 'perf') {
    const st = state.perfStatus;
    const rows = st || Object.entries(state.perfMeta || {}).map(([slug, p]) => ({ slug, ...p, enabled: !!state.settings.performanceMods[slug] }));
    list.innerHTML = rows.map((m) => {
      let tag = '<span class="vtag">Checking</span>';
      if (st === false || !st) tag = st === false ? '<span class="vtag">Offline</span>' : tag;
      if (st) tag = m.offline ? '<span class="vtag">Couldn\'t check</span>' : !m.latest ? `<span class="vtag no">No ${esc(cur().id)} build yet</span>` : m.upToDate ? `<span class="vtag">${esc(m.latest.version)}</span>` : m.enabled ? `<span class="vtag up">${esc(m.latest.version)} ready</span>` : `<span class="vtag">${esc(m.latest.version)}</span>`;
      return `<div class="mrow"><span class="tile" style="background:${tileColor(m.slug)}">${esc(m.name[0])}</span><div class="grow"><b>${esc(m.name)}</b><span>${esc(m.desc)}</span></div>${tag}<span class="toggle ${state.settings.performanceMods[m.slug] ? 'on' : ''}" data-perf="${esc(m.slug)}"></span></div>`;
    }).join('');
    $$('[data-perf]', list).forEach((t) => t.addEventListener('click', async () => {
      const on = t.classList.contains('on');
      await save({ performanceMods: { [t.dataset.perf]: on }, fpsPreset: 'custom' });
      $('#n-perf').textContent = Object.values(state.settings.performanceMods).filter(Boolean).length;
      renderReady(); renderPerfSide();
    }));
    renderPerfSide();
  } else if (mods.tab === 'flower') {
    const v = verInfo(cur().id);
    list.innerHTML = (v.flower ? '' : `<div class="empty"><b>Flower isn't built for ${esc(cur().id)} yet</b>These settings apply on versions where Flower is built in, like 26.4, 26.3 and 1.21.1.</div>`)
      + state.modules.map((m) => `<div class="mrow"><span class="tile" style="background:${{ HUD: 'linear-gradient(160deg,#c9a3ff,#7a3cff)', PvP: 'linear-gradient(160deg,#ff8a8a,#c42b2b)', World: 'linear-gradient(160deg,#9be36b,#3f8f22)' }[m.category] || 'linear-gradient(160deg,#7ff3f3,#1fa8b8)'}">${esc(m.name[0])}</span><div class="grow"><b>${esc(m.name)}<small>${esc(m.category)}</small></b><span>${esc(m.desc)}</span></div><span class="toggle ${m.enabled ? 'on' : ''}" data-mod="${esc(m.id)}"></span></div>`).join('');
    $$('[data-mod]', list).forEach((t) => t.addEventListener('click', async () => {
      try { state.modules = await api.modules.set(t.dataset.mod, t.classList.contains('on')); $('#n-flower').textContent = state.modules.filter((m) => m.enabled).length; }
      catch (e) { t.classList.toggle('on'); fail(e); }
    }));
    side.innerHTML = `<div class="card lg deep lens" data-blur="12"><div class="h">Flower modules</div><div class="t2 sm" style="margin:8px 0 10px">HUD widgets and tools inside the game. Press Right Shift in game for the Flower menu, where you can move the HUD, and K for the wardrobe.</div><div class="kv" style="margin-bottom:0"><div><span>Turned on</span><b>${state.modules.filter((m) => m.enabled).length} of ${state.modules.length}</b></div><div><span>Saved in</span><b>${esc(cur().id)} only</b></div></div></div>`;
  } else {
    api.modrinth.installed().then((m) => {
      mr.installed = m;
      const e = Object.entries(m);
      list.innerHTML = e.length ? e.map(([id, x]) => `<div class="mrow">${x.icon ? `<img class="tile" alt="" src="${esc(x.icon)}" />` : `<span class="tile" style="background:${tileColor(id)}">${esc((x.title || '?')[0])}</span>`}<div class="grow"><b>${esc(x.title)}<small>${esc(x.version || '')}</small></b><span>${x.dependency ? (x.type === 'mod' && x.slug === 'iris' ? 'Installed so shaders work' : 'Installed because another mod needs it') : esc(x.filename)}</span></div><span class="vtag">${esc(TYPE_NAME[x.type || 'mod'])}</span><button class="btn sm" data-remove="${esc(id)}">Remove</button></div>`).join('')
        : `<div class="empty"><b>Nothing added to ${esc(cur().name)} yet</b>Find mods, resource packs and shaders on the Modrinth page. They only go into this instance.</div>`;
      $$('[data-remove]', list).forEach((b) => b.addEventListener('click', async () => { b.disabled = true; try { await api.modrinth.uninstall(b.dataset.remove); toast('Removed'); } catch (err) { fail(err); } renderModList(); }));
    }).catch(fail);
    side.innerHTML = `<div class="card lg deep lens" data-blur="12"><div class="h">Added by you</div><div class="t2 sm" style="margin-top:8px">Mods, resource packs and shaders you installed from Modrinth for ${esc(cur().id)}. Flower never touches these when it updates the performance mods.</div><button class="btn sm" style="margin-top:12px" id="open-mods">${ico('folder')}Open mods folder</button></div>`;
    $('#open-mods').addEventListener('click', () => api.instances.open(cur().id, 'mods').catch(fail));
  }
  paintIcons(side);
  requestAnimationFrame(() => applyLenses($('#mods')));
}
function tileColor(key) {
  const C = ['#8fffb0,#2fb36a', '#ffe28a,#f0a030', '#c8b4ff,#7c5ce6', '#ff9ac2,#e2457f', '#9fd2ff,#4b86e6', '#a8ffe0,#2fbf8f', '#ffc49a,#e2703a'];
  let h = 0; for (const c of String(key)) h = (h * 31 + c.charCodeAt(0)) >>> 0;
  return `linear-gradient(160deg,${C[h % C.length]})`;
}
function renderPerfSide() {
  const sel = state.settings.fpsPreset || 'custom';
  $('#mods-side').innerHTML = `<div class="card lg deep lens" data-blur="12"><div class="h">FPS presets</div><div class="t3 sm" style="margin-top:4px">Sets the performance mods and video settings together.</div><div class="presets" style="margin-top:10px">${state.presets.map((p) => `<button class="preset ${p.key === sel ? 'on' : ''}" data-key="${esc(p.key)}"><b>${esc(p.name)}</b><span>${esc(p.desc)}</span></button>`).join('')}</div></div>
    <div class="card lg deep lens" data-blur="12"><div class="row" style="justify-content:space-between"><div><div class="h">Find the best preset</div><div class="t3 sm" style="margin-top:4px">A short test of your CPU and graphics</div></div><button class="btn sm" id="bench">Test my PC</button></div><div id="bench-out"></div></div>`;
  $$('#mods-side .preset').forEach((b) => b.addEventListener('click', () => applyPreset(b.dataset.key)));
  $('#bench').addEventListener('click', runBench);
  requestAnimationFrame(() => applyLenses($('#mods-side')));
}
async function applyPreset(key) {
  try {
    const r = await api.presets.apply(key);
    state.settings = r.settings;
    toast(`${(state.presets.find((p) => p.key === key) || {}).name || 'Preset'} preset applied`, 'Press Play to use it');
    renderModList(); renderReady();
  } catch (e) { fail(e); }
}
async function runBench() {
  const b = $('#bench'), out = $('#bench-out');
  b.disabled = true; b.textContent = 'Testing';
  try {
    const r = await api.bench.run();
    out.innerHTML = `<div class="kv"><div><span>CPU</span><b title="${esc(r.cpu)}">${esc(r.cpu)}</b></div><div><span>Graphics</span><b title="${esc(r.gpu)}">${esc(r.gpu)}</b></div><div><span>Memory</span><b>${gb(r.ramMb)}</b></div><div><span>CPU score</span><b>${r.mops} Mops/s</b></div></div><div class="t2 sm">${esc(r.reason)}</div><button class="btn rose sm" style="margin-top:10px" id="bench-apply">Use ${esc(r.presetName)}</button>`;
    $('#bench-apply').addEventListener('click', () => applyPreset(r.preset));
  } catch (e) { fail(e); }
  b.disabled = false; b.textContent = 'Test again';
}
/* ------------------------------------------------------------- modrinth page */
const TYPE_NAME = { mod: 'Mod', resourcepack: 'Resource pack', shader: 'Shader' };
const TYPE_PLURAL = { mod: 'mods', resourcepack: 'resource packs', shader: 'shaders' };
const mr = { type: 'mod', sort: 'relevance', q: '', category: '', offset: 0, total: 0, hits: [], busy: new Map(), installed: {}, loaded: false, reqId: 0, cats: null };
$('#to-modrinth').addEventListener('click', () => go('modrinth'));
const hue = (s) => { let h = 0; for (const c of String(s)) h = (h * 31 + c.charCodeAt(0)) >>> 0; return h % 360; };
const banVars = (h) => { const c = typeof h.color === 'number' ? '#' + h.color.toString(16).padStart(6, '0') : `hsl(${hue(h.id)} 55% 45%)`; return `--c1:${c};--c2:hsl(${hue(h.id + 'x')} 45% 14%)`; };
function renderModrinth() {
  $('#mr-sub').textContent = `${TYPE_NAME[mr.type] === 'Mod' ? 'Fabric mods' : TYPE_PLURAL[mr.type][0].toUpperCase() + TYPE_PLURAL[mr.type].slice(1)} built for Minecraft ${cur().id}. Everything you install goes into ${cur().name} only.`;
  UI.segs($('#modrinth'));
  if (!mr.cats) loadCats();
  if (!mr.loaded) mrLoad(true); else renderGrid();
}
async function loadCats() {
  mr.cats = [];
  try { mr.cats = await api.modrinth.categories(mr.type); } catch { mr.cats = []; }
  const box = $('#mr-cats');
  box.innerHTML = `<div class="lbl">Categories</div><button data-cat="" ${mr.category ? '' : 'aria-current="true"'}>All ${TYPE_PLURAL[mr.type]}</button>` + mr.cats.map((c) => `<button data-cat="${esc(c)}" ${mr.category === c ? 'aria-current="true"' : ''}>${esc(c.replace(/-/g, ' '))}</button>`).join('');
  $$('button', box).forEach((b) => b.addEventListener('click', () => { mr.category = b.dataset.cat; $$('button', box).forEach((x) => x.toggleAttribute('aria-current', x === b)); mrLoad(true); }));
  requestAnimationFrame(() => applyLenses($('#modrinth')));
}
$('#mr-types').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b || b.dataset.type === mr.type) return; mr.type = b.dataset.type; mr.category = ''; mr.cats = null; mr.loaded = false; renderModrinth(); });
$('#mr-sorts').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; mr.sort = b.dataset.sort; mrLoad(true); });
let mrTimer;
$('#mr-q').addEventListener('input', (e) => { clearTimeout(mrTimer); mrTimer = setTimeout(() => { mr.q = e.target.value.trim(); mrLoad(true); }, 320); });
async function mrLoad(reset) {
  const id = ++mr.reqId;
  if (reset) { mr.offset = 0; mr.hits = []; mr.loaded = false; mr.error = null; renderGrid(); }
  try {
    const [res, inst] = await Promise.all([api.modrinth.search({ type: mr.type, query: mr.q, sort: mr.sort, category: mr.category, offset: mr.offset, limit: 24 }), api.modrinth.installed()]);
    if (id !== mr.reqId) return;
    mr.installed = inst; mr.total = res.total;
    mr.hits = reset ? res.hits : mr.hits.concat(res.hits);
    mr.offset = mr.hits.length;
  } catch (e) { if (id !== mr.reqId) return; mr.error = e.message; }
  mr.loaded = true;
  renderGrid();
}
function mrButton(h, big) {
  const cls = big ? 'btn' : 'btn sm';
  if (h.managed) return `<span class="vtag">Managed in Mods</span>`;
  const b = mr.busy.get(h.id);
  if (b) return `<button class="${cls}" disabled>${esc(b.label)}${b.pct ? ' ' + Math.round(b.pct * 100) + '%' : ''}</button>`;
  return mr.installed[h.id] ? `<button class="${cls}" data-remove="${esc(h.id)}">${ico('check')}Installed</button>` : `<button class="${cls} rose" data-install="${esc(h.id)}">${ico('download')}Install</button>`;
}
function renderGrid() {
  const grid = $('#mr-grid');
  $('#mr-count').textContent = mr.loaded && !mr.error ? `${fmtNum(mr.total)} results` : '';
  if (!mr.loaded && !mr.hits.length) { grid.innerHTML = Array.from({ length: 6 }, () => '<div class="mcard lg skel"><div class="ban"></div><div class="bd"><i style="width:50%"></i><i></i><i style="width:80%"></i></div></div>').join(''); return; }
  if (mr.error && !mr.hits.length) { grid.innerHTML = `<div class="empty lg deep" style="grid-column:1/-1"><b>Couldn't reach Modrinth</b>${esc(mr.error)}<br><button class="btn sm" style="margin-top:10px" id="mr-retry">Try again</button></div>`; $('#mr-retry').addEventListener('click', () => mrLoad(true)); return; }
  if (!mr.hits.length) { grid.innerHTML = `<div class="empty lg deep" style="grid-column:1/-1"><b>Nothing found for ${esc(cur().id)}</b>Try another search or category</div>`; return; }
  grid.innerHTML = mr.hits.map((h) => `<div class="mcard lg lens" data-blur="5" data-id="${esc(h.id)}" style="${banVars(h)}"><div class="ban"><div class="bi">${h.banner ? `<img alt="" loading="lazy" src="${esc(h.banner)}" />` : ''}</div>${h.icon ? `<img class="ic" alt="" loading="lazy" src="${esc(h.icon)}" />` : `<span class="ic">${esc(h.title[0])}</span>`}</div>
    <div class="bd"><div class="ti"><b>${esc(h.title)}</b><span>by ${esc(h.author)}</span></div><p>${esc(h.description)}</p>
    <div class="ft"><span>${ico('download')}${fmtNum(h.downloads)}</span><span>${ico('heart')}${fmtNum(h.follows)}</span>${mrButton(h)}</div></div></div>`).join('')
    + (mr.hits.length < mr.total ? '<button class="btn mr-more" id="mr-more">Show more</button>' : '');
  $$('img', grid).forEach((img) => img.addEventListener('error', () => { if (img.classList.contains('ic')) img.replaceWith(Object.assign(document.createElement('span'), { className: 'ic', textContent: '•' })); else img.remove(); }));
  $$('.mcard[data-id]', grid).forEach((c) => c.addEventListener('click', (e) => { if (e.target.closest('button')) return; openProject(c.dataset.id); }));
  wireInstallButtons(grid);
  const more = $('#mr-more'); if (more) more.addEventListener('click', () => mrLoad(false));
  requestAnimationFrame(() => applyLenses(grid));
}
function wireInstallButtons(root) {
  $$('[data-install]', root).forEach((b) => b.addEventListener('click', (e) => { e.stopPropagation(); mrInstall(b.dataset.install, b.dataset.version); }));
  $$('[data-remove]', root).forEach((b) => b.addEventListener('click', async (e) => {
    e.stopPropagation();
    const id = b.dataset.remove;
    mr.busy.set(id, { label: 'Removing' }); refreshMr();
    try { await api.modrinth.uninstall(id); toast('Removed', `From ${cur().name}`); } catch (err) { fail(err); }
    mr.busy.delete(id); mr.installed = await api.modrinth.installed().catch(() => mr.installed); refreshMr();
  }));
}
function refreshMr() { renderGrid(); if ($('#mrp').classList.contains('on') && mrp.data) renderProject(); }
async function mrInstall(id, versionId) {
  mr.busy.set(id, { label: 'Installing', pct: 0 }); refreshMr();
  try {
    const added = await api.modrinth.install(id, versionId ? { versionId } : {});
    const main = added[added.length - 1];
    const extra = added.length - 1;
    toast(added.length ? `Installed ${main}` : 'Already up to date', extra ? `Plus ${added.slice(0, -1).join(', ')}, which ${extra === 1 ? 'it needs' : 'they need'}` : `In ${cur().name}. It loads the next time you press Play.`);
  } catch (e) { fail(e); }
  mr.busy.delete(id);
  mr.installed = await api.modrinth.installed().catch(() => mr.installed);
  refreshMr();
}
let mrTick = 0;
api.modrinth.onProgress(({ id, pct }) => {
  const b = mr.busy.get(id) || [...mr.busy.values()].find((x) => x.label === 'Installing');
  if (b) b.pct = pct;
  const now = performance.now();
  if (now - mrTick > 200) { mrTick = now; refreshMr(); }
});

/* project details sheet */
const mrp = { data: null, gi: 0 };
async function openProject(id) {
  mrp.data = null; mrp.gi = 0;
  const h = mr.hits.find((x) => x.id === id) || { id, title: '', color: null };
  $('#mrp-sheet').setAttribute('style', banVars(h));
  $('#mrp-sheet').innerHTML = `<div class="hero"></div><div class="empty" style="padding:60px">Loading ${esc(h.title)}</div>`;
  sheet('mrp');
  try { mrp.data = await api.modrinth.project(id); renderProject(); }
  catch (e) { $('#mrp-sheet').innerHTML = `<div class="empty" style="padding:60px"><b>Couldn't load this project</b>${esc(e.message)}</div>`; }
}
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
function renderProject() {
  const p = mrp.data, box = $('#mrp-sheet');
  const inst = mr.installed[p.id];
  const g = p.gallery;
  box.innerHTML = `<div class="hero">${g[0] ? `<img alt="" src="${esc(g[0].url)}" />` : ''}<button class="btn icon sm x" id="mrp-x" aria-label="Close">${ico('x')}</button>
      <div class="head">${p.icon ? `<img class="ic" alt="" src="${esc(p.icon)}" />` : `<span class="ic">${esc(p.title[0])}</span>`}<div class="grow"><b>${esc(p.title)}</b><span>${esc(p.description)}</span></div>
      <div class="row">${p.managed ? '<span class="vtag">Managed in Mods</span>' : inst ? `<button class="btn" data-remove="${esc(p.id)}">Remove</button>` : ''}${p.managed ? '' : mrButton({ id: p.id, managed: false }, true).replace('Installed', inst ? `Installed ${esc(inst.version || '')}` : 'Installed')}</div></div></div>
    <div class="cols"><div class="main">
      <div class="stats"><span>${ico('download')}${fmtNum(p.downloads)} downloads</span><span>${ico('heart')}${fmtNum(p.follows)} follows</span><span>${ico('clock')}Updated ${esc(ago(Date.parse(p.updated)))}</span>${p.license ? `<span>${ico('shield')}${esc(p.license)}</span>` : ''}</div>
      ${g.length ? `<div class="gal"><div class="big"><img alt="" src="${esc(g[mrp.gi].url)}" /></div>${g.length > 1 ? `<div class="thumbs">${g.map((x, i) => `<button data-gi="${i}" class="${i === mrp.gi ? 'on' : ''}"><img alt="" loading="lazy" src="${esc(x.url)}" /></button>`).join('')}</div>` : ''}</div>` : ''}
      <div class="md">${md(p.body) || `<p>${esc(p.description)}</p>`}</div>
    </div><div class="side">
      <div class="h" style="margin-top:0">Versions for ${esc(cur().id)}</div>
      ${p.versions.length ? p.versions.map((v) => `<div class="vrow"><span class="kind ${esc(v.kind)}">${esc(v.kind)}</span><div class="grow"><b title="${esc(v.name)}">${esc(v.number)}</b><span>${esc(ago(Date.parse(v.date)))}</span></div>${p.managed ? '' : inst && inst.versionId === v.id ? '<span class="vtag up">Installed</span>' : `<button class="btn sm" data-install="${esc(p.id)}" data-version="${esc(v.id)}">Install</button>`}</div>`).join('') : `<div class="t3 sm">No build for ${esc(cur().id)} yet.</div>`}
      <div class="h">Categories</div><div class="links">${p.categories.map((c) => `<span class="chip">${esc(c)}</span>`).join('')}</div>
      <div class="h">Links</div><div class="links">${Object.entries({ 'Modrinth page': p.links.page, Source: p.links.source, Issues: p.links.issues, Wiki: p.links.wiki, Discord: p.links.discord }).filter(([, u]) => u).map(([n, u]) => `<button class="btn sm" data-href="${esc(u)}">${ico('link')}${n}</button>`).join('')}</div>
      ${p.type === 'shader' ? '<div class="hint lg clear tight" style="margin-top:14px">Shaders need Iris, so Flower installs it with the first shader. Pick the shader in Options, Video, Shader Packs.</div>' : ''}
      ${p.type === 'resourcepack' ? '<div class="hint lg clear tight" style="margin-top:14px">Turn it on in Options, Resource Packs once the game is open.</div>' : ''}
    </div></div>`;
  $('#mrp-x').addEventListener('click', () => sheet('mrp', false));
  $$('[data-gi]', box).forEach((b) => b.addEventListener('click', () => { mrp.gi = +b.dataset.gi; renderProject(); }));
  $$('[data-href]', box).forEach((b) => b.addEventListener('click', () => window.open(b.dataset.href, '_blank')));
  $$('img', box).forEach((img) => img.addEventListener('error', () => img.remove()));
  wireInstallButtons(box);
  requestAnimationFrame(() => applyLenses($('#mrp')));
}
$('#mrp').addEventListener('click', (e) => { if (e.target.id === 'mrp') sheet('mrp', false); });

/* ------------------------------------------------------------- wardrobe */
const ward = { yaw: -0.5, vel: 0.35, drag: null, raf: 0, skin: null, slim: false, cape: false, pending: null };
function startWardrobe() {
  renderSkinPanel(); renderCapePanel();
  if (ward.raf) return;
  const cv = $('#wp');
  let last = performance.now();
  cv.addEventListener('pointerdown', (e) => { ward.drag = e.clientX; cv.style.cursor = 'grabbing'; });
  addEventListener('pointermove', (e) => { if (ward.drag !== null) { const d = e.clientX - ward.drag; ward.drag = e.clientX; ward.yaw += d * 0.012; ward.vel = d * 0.6; } });
  addEventListener('pointerup', () => { ward.drag = null; cv.style.cursor = 'grab'; });
  const tick = (t) => {
    const dt = Math.min(0.05, (t - last) / 1000); last = t;
    if (state.page === 'wardrobe') {
      if (ward.drag === null) { ward.vel += (0.35 - ward.vel) * 0.03; ward.yaw += ward.vel * dt; }
      const k = t / 1000;
      drawPlayer(cv, { yaw: ward.yaw, skin: ward.skin, slim: ward.slim, cape: ward.cape ? 'petal' : null, capeSwing: -0.18 - 0.07 * Math.sin(k * 1.7) - Math.min(0.3, Math.abs(ward.vel) * 0.15), armL: 0.12 + 0.04 * Math.sin(k * 1.3), armR: -0.12 - 0.04 * Math.sin(k * 1.3) });
    }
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
  if (!state.account) { box.innerHTML = `<div class="h">Skin</div><div class="t2 sm" style="margin:8px 0 12px">Sign in to see your own skin here and change it.</div><button class="btn rose sm" id="sk-login">Sign in</button>`; $('#sk-login').addEventListener('click', login); return; }
  box.innerHTML = `<div class="h">Skin</div><div class="t3 sm" id="sk-status" style="margin:6px 0 12px">Loading your skin</div>
    <div class="seg" id="sk-variant" style="width:100%"><button aria-pressed="true" data-v="classic" style="flex:1;justify-content:center">Classic arms</button><button aria-pressed="false" data-v="slim" style="flex:1;justify-content:center">Slim arms</button></div>
    <div class="skinbtns"><button class="btn sm" id="sk-choose">${ico('image')}Choose PNG</button><button class="btn sm rose" id="sk-apply" disabled>Apply skin</button></div>
    <button class="btn sm" id="sk-reset" style="width:100%;margin-top:8px">Reset to default</button>`;
  UI.segs(box);
  const status = $('#sk-status');
  const setVar = (v) => { ward.slim = v === 'slim'; $$('#sk-variant button').forEach((b) => b.setAttribute('aria-pressed', b.dataset.v === v)); UI.segs(box); };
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
async function renderCapePanel() {
  const box = $('#cape-panel');
  let st = { unlocked: false, cape: 'none' };
  try { st = await api.cape.status(); } catch { /* defaults */ }
  ward.cape = st.unlocked && st.cape !== 'none';
  if (st.unlocked) {
    box.innerHTML = `<div class="h">Flower cape</div><div class="opt"><div><b>Wear the Flower cape</b><span>Everyone on Flower sees it</span></div><span class="toggle ${ward.cape ? 'on' : ''}" id="cape-wear"></span></div>`;
    $('#cape-wear').addEventListener('click', async (e) => { const on = e.currentTarget.classList.contains('on'); try { await api.cape.set(on); ward.cape = on; } catch (err) { fail(err); } });
  } else {
    box.innerHTML = `<div class="h">Flower cape</div><div class="t3 sm" style="margin:6px 0 10px">Have a code? Redeem it to unlock the cape.</div><div class="row"><input class="field mono" id="cape-code" placeholder="Code" spellcheck="false" autocomplete="off" style="flex:1" /><button class="btn sm" id="cape-redeem">Redeem</button></div>`;
    const go2 = async () => {
      const code = $('#cape-code').value.trim(); if (!code) return;
      try { const r = await api.cape.redeem(code); if (r.ok) { toast(r.message, 'Restart Minecraft to see it'); renderCapePanel(); } else { toast(r.message, '', 'error'); } } catch (err) { fail(err); }
    };
    $('#cape-redeem').addEventListener('click', go2);
    $('#cape-code').addEventListener('keydown', (e) => { if (e.key === 'Enter') go2(); });
  }
}

/* ------------------------------------------------------------- server */
const SRV = { stopped: 'Stopped', installing: 'Downloading', starting: 'Starting', running: 'Online', stopping: 'Stopping' };
const srvConsole = $('#srv-console');
let srvLines = 0;
function srvLog(line) {
  const atBottom = srvConsole.scrollTop + srvConsole.clientHeight >= srvConsole.scrollHeight - 30;
  const span = document.createElement('span');
  if (/\bWARN\b|\[warn\]/i.test(line)) span.className = 'warn';
  if (/\b(ERROR|FATAL|Exception)\b|\[error\]/.test(line)) span.className = 'err';
  span.textContent = line + '\n';
  srvConsole.appendChild(span);
  if (++srvLines > 4000) { srvConsole.firstChild.remove(); srvLines--; }
  if (atBottom) srvConsole.scrollTop = srvConsole.scrollHeight;
}
async function renderSrv() {
  const s = state.server, st = s.state, running = st === 'running', busy = ['installing', 'starting', 'stopping'].includes(st);
  const el = $('#srv-state');
  el.className = 'st ' + (running ? 'running' : busy ? 'busy' : '');
  el.innerHTML = `<i></i>${SRV[st] || st}`;
  const t = $('#srv-toggle');
  t.textContent = running ? 'Stop server' : busy ? SRV[st] : 'Start server';
  t.classList.toggle('rose', !running); t.disabled = busy;
  $('#srv-cmd').disabled = !running; $('#srv-send').disabled = !running;
  $('#srv-prog').hidden = !busy;
  $('#srv-badge').hidden = !running;
  $('#srv-players').textContent = running ? `${(s.players || []).length} / ${(state.settings.serverConfig || {}).maxPlayers || 10}` : '0';
  $$('#srv-config select, #srv-config input').forEach((i) => { i.disabled = running || busy; });
  let addr = 'Start the server to get one';
  if (running) {
    const pub = s.public;
    let ip = '';
    try { ip = await api.server.localIp(); } catch { /* ignore */ }
    const port = (state.settings.serverConfig || {}).port || 25565;
    const lan = port === 25565 ? ip : `${ip}:${port}`;
    addr = pub && pub.mapped && pub.address ? pub.address : pub && pub.disabled ? `${lan} (same Wi-Fi only)` : pub && pub.error ? `${lan} (tunnel failed, same Wi-Fi only)` : 'Opening a public address';
  }
  $('#srv-addr').textContent = addr;
  if (state.page === 'home') renderHomeServer();
}
async function toggleServer() {
  if (state.server.state === 'running') { try { await api.server.stop(); } catch (e) { fail(e); } return; }
  if (!(state.settings.serverConfig || {}).eulaAccepted) { go('server'); toast('Accept the Minecraft EULA first', 'It is the last switch in Server settings'); return; }
  srvLog('— Start ' + new Date().toLocaleTimeString() + ' —');
  try { await api.server.start(); } catch (e) { fail(e); srvLog('[error] ' + e.message); }
}
$('#srv-toggle').addEventListener('click', toggleServer);
async function saveServer(patch) {
  try { await api.server.config(patch); state.settings = await api.settings.get(); renderSrvConfig(); } catch (e) { fail(e); }
}
function renderSrvConfig() {
  const c = state.settings.serverConfig || {};
  $('#srv-version').innerHTML = state.versions.map((v) => `<option value="${esc(v.id)}">${esc(v.id)}</option>`).join('');
  $('#srv-type').value = c.type || 'vanilla';
  $('#srv-version').value = c.mcVersion;
  $('#srv-port').value = c.port || 25565;
  $('#srv-maxplayers').value = c.maxPlayers || 10;
  $('#srv-gamemode').value = c.gamemode || 'survival';
  $('#srv-difficulty').value = c.difficulty || 'normal';
  $('#srv-motd').value = c.motd || '';
  $('#srv-seed').value = c.seed || '';
  const ram = $('#srv-ram'); ram.value = c.ramMb || 2048; fillRange(ram); $('#srv-ram-out').textContent = gb(+ram.value);
  for (const [id, key, def] of [['srv-upnp', 'upnp', true], ['srv-whitelist', 'whitelist', false], ['srv-pvp', 'pvp', true], ['srv-online', 'onlineMode', true], ['srv-eula', 'eulaAccepted', false]]) $('#' + id).classList.toggle('on', c[key] === undefined ? def : !!c[key]);
  $('#srv-dir').textContent = c.dir || 'Server files live in the launcher folder';
}
function initServer() {
  const bind = (id, key, get) => $('#' + id).addEventListener('change', (e) => saveServer({ [key]: get ? get(e.target) : e.target.value }));
  bind('srv-type', 'type'); bind('srv-version', 'mcVersion'); bind('srv-port', 'port', (t) => +t.value); bind('srv-maxplayers', 'maxPlayers', (t) => +t.value);
  bind('srv-gamemode', 'gamemode'); bind('srv-difficulty', 'difficulty'); bind('srv-motd', 'motd'); bind('srv-seed', 'seed'); bind('srv-ram', 'ramMb', (t) => +t.value);
  $('#srv-ram').addEventListener('input', (e) => { fillRange(e.target); $('#srv-ram-out').textContent = gb(+e.target.value); });
  for (const [id, key] of [['srv-upnp', 'upnp'], ['srv-whitelist', 'whitelist'], ['srv-pvp', 'pvp'], ['srv-online', 'onlineMode'], ['srv-eula', 'eulaAccepted']]) {
    $('#' + id).addEventListener('click', (e) => { if (['running', 'starting'].includes(state.server.state)) { e.currentTarget.classList.toggle('on'); toast('Stop the server to change this'); return; } saveServer({ [key]: e.currentTarget.classList.contains('on') }); });
  }
  $('#srv-open').addEventListener('click', () => api.server.openFolder().catch(fail));
  $('#srv-browse').addEventListener('click', async () => { try { if (await api.server.pickFolder()) { state.settings = await api.settings.get(); renderSrvConfig(); } } catch (e) { fail(e); } });
  $('#srv-cmd-form').addEventListener('submit', async (e) => { e.preventDefault(); const i = $('#srv-cmd'), c = i.value.trim(); if (!c) return; try { await api.server.command(c); i.value = ''; } catch (err) { fail(err); } });
  api.server.onLog(srvLog);
  api.server.onState((st) => { state.server.state = st; renderSrv(); });
  api.server.onProgress((p) => { $('#srv-bar').style.width = Math.round((p || 0) * 100) + '%'; });
  api.server.onPlayers((l) => { state.server.players = l; renderSrv(); });
  api.server.onPublic((p) => { state.server.public = p; renderSrv(); if (p && p.mapped && p.address) toast('Your server is public', `Friends can join at ${p.address}`); });
  renderSrvConfig();
  api.server.status().then((s) => { state.server = { ...state.server, ...s }; renderSrv(); }).catch(() => {});
}

/* ------------------------------------------------------------- settings */
function fillRange(r) { r.style.setProperty('--fill', ((r.value - r.min) / (r.max - r.min)) * 100 + '%'); }
async function save(patch) {
  try { state.settings = await api.settings.set(patch); } catch (e) { fail(e); }
  return state.settings;
}
function showSec(sec) {
  $$('#snav button').forEach((b) => b.toggleAttribute('aria-current', b.dataset.sec === sec));
  $$('.ssec').forEach((s) => { s.hidden = s.dataset.sec !== sec; });
  const el = $(`.ssec[data-sec="${sec}"]`); UI.pour(el); requestAnimationFrame(() => applyLenses(el));
  if (sec === 'log') logEl.scrollTop = logEl.scrollHeight;
}
$('#snav').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) showSec(b.dataset.sec); });
function renderSettings() {
  const s = state.settings;
  // appearance
  const bgs = $('#bgs');
  if (!bgs.children.length) {
    bgs.innerHTML = Object.entries(THEMES).map(([k, n]) => `<button class="bgo lg press" data-bg="${k}"><canvas data-live="${k}"></canvas><div class="n">${n}<span class="radio"></span></div></button>`).join('');
    $$('canvas[data-live]', bgs).forEach((c) => FlowerBG.mount(c, c.dataset.live));
    $$('.bgo', bgs).forEach((o) => o.addEventListener('click', async () => {
      bgCanvas.style.filter = 'blur(14px) brightness(1.3)';
      await save({ menuBackground: o.dataset.bg });
      setTimeout(() => { applyLook(); bgCanvas.style.filter = ''; }, 300);
      $$('.bgo', bgs).forEach((x) => x.classList.toggle('sel', x === o));
      toast(`${THEMES[o.dataset.bg]} it is`, 'In game it shows the next time you press Play');
    }));
  }
  $$('.bgo', bgs).forEach((x) => x.classList.toggle('sel', x.dataset.bg === s.menuBackground));
  const g = $('#glass'); g.value = Math.round(s.glass * 100); fillRange(g);
  $('#accents').innerHTML = [['petal', '#ffc0d8,#ff5f98'], ['mint', '#a8ffe0,#2fbf8f'], ['ice', '#d8ecff,#6aa8ff'], ['sun', '#ffe3a1,#ff9a4d']].map(([k, c]) => `<button class="${s.accent === k ? 'sel' : ''}" data-acc="${k}" style="background:linear-gradient(160deg,${c})" aria-label="${k}"></button>`).join('');
  $$('#accents button').forEach((b) => b.addEventListener('click', async () => { await save({ accent: b.dataset.acc }); applyLook(); renderSettings(); }));
  $('#animbg').classList.toggle('on', s.animatedBackground !== false);
  // game
  $('#width').value = s.width; $('#height').value = s.height;
  $('#fullscreen').classList.toggle('on', !!s.fullscreen);
  $('#closeOnLaunch').classList.toggle('on', !!s.closeOnLaunch);
  $('#server-addr').value = s.server || '';
  $('#joinOnLaunch').classList.toggle('on', !!s.joinOnLaunch);
  $('#gameDir').textContent = s.gameDir;
  // memory
  const rec = state.system ? state.system.recommended : { ramMb: s.ramMb, jvmArgs: s.jvmArgs };
  const ram = $('#ram');
  ram.max = Math.max(4096, Math.floor(((state.system && state.system.totalMb) || 16384) * 0.75 / 512) * 512);
  $('#ram-max').textContent = gb(+ram.max);
  ram.value = s.autoJvm ? rec.ramMb : s.ramMb; ram.disabled = !!s.autoJvm; fillRange(ram);
  $('#ram-out').textContent = gb(+ram.value) + (s.autoJvm ? ', picked for your PC' : '');
  $('#autoJvm').classList.toggle('on', !!s.autoJvm);
  $('#jvmArgs').value = s.autoJvm ? rec.jvmArgs : s.jvmArgs || ''; $('#jvmArgs').disabled = !!s.autoJvm;
  $('#javaPath').textContent = s.javaPath || 'Automatic';
  // extras
  api.discord.getAppId().then((id) => { $('#discordAppId').value = id; }).catch(() => {});
  api.background.has().then((h) => { $('#bg-state').textContent = h ? `A custom picture is set for ${cur().id}` : 'Replaces the pixel background in game'; }).catch(() => {});
  $('#about-ver').textContent = `Flower ${state.info ? state.info.version : ''}`;
  api.updater.state().then((u) => { if (u && u.status) $('#update-status').textContent = u.status === 'error' ? u.error : UPD[u.status] || ''; }).catch(() => {});
}
$('#glass').addEventListener('input', (e) => { fillRange(e.target); state.settings.glass = e.target.value / 100; document.body.style.setProperty('--frost', state.settings.glass); });
$('#glass').addEventListener('change', async (e) => { await save({ glass: e.target.value / 100 }); applyLook(); });
const tog = (id, fn) => $('#' + id).addEventListener('click', (e) => fn(e.currentTarget.classList.contains('on'), e.currentTarget));
tog('animbg', async (on) => { await save({ animatedBackground: on }); applyLook(); });
tog('fullscreen', (on) => save({ fullscreen: on }));
tog('closeOnLaunch', (on) => save({ closeOnLaunch: on }));
tog('joinOnLaunch', async (on, el) => { if (on && !state.settings.server) { el.classList.remove('on'); toast('Enter a server address first'); return; } await save({ joinOnLaunch: on }); renderPlay(); });
tog('autoJvm', async (on) => { await save({ autoJvm: on }); renderSettings(); });
$('#width').addEventListener('change', (e) => save({ width: +e.target.value }));
$('#height').addEventListener('change', (e) => save({ height: +e.target.value }));
$('#server-addr').addEventListener('change', async (e) => { await save({ server: e.target.value }); renderSettings(); renderPlay(); });
$('#ram').addEventListener('input', (e) => { fillRange(e.target); $('#ram-out').textContent = gb(+e.target.value); });
$('#ram').addEventListener('change', async (e) => { await save({ ramMb: +e.target.value, autoJvm: false }); renderSettings(); });
$('#jvmArgs').addEventListener('change', async (e) => { await save({ jvmArgs: e.target.value.trim(), autoJvm: false }); renderSettings(); });
$('#browse-dir').addEventListener('click', async () => { const d = await api.settings.pickFolder(); if (d) { await save({ gameDir: d }); await loadInstances(); renderSettings(); } });
$('#open-dir').addEventListener('click', () => api.settings.openGameDir().catch(fail));
$('#browse-java').addEventListener('click', async () => { const p = await api.settings.pickJava(); if (p) { await save({ javaPath: p }); renderSettings(); } });
$('#clear-java').addEventListener('click', async () => { await save({ javaPath: '' }); renderSettings(); });
$('#discordAppId').addEventListener('change', async (e) => { try { e.target.value = await api.discord.setAppId(e.target.value); toast('Saved', 'Turn on Discord Presence in Mods, Flower'); } catch (err) { fail(err); } });
$('#discord-help').addEventListener('click', () => { window.open('https://discord.com/developers/applications', '_blank'); toast('Create an application', 'Copy its Application ID here, then upload a square icon named flower under Rich Presence, Art Assets', 'ok', 9000); });
$('#bg-choose').addEventListener('click', async () => { try { if (await api.background.choose()) { toast('Picture set', 'Restart Minecraft to see it'); renderSettings(); } } catch (e) { fail(e); } });
$('#bg-clear').addEventListener('click', async () => { try { await api.background.clear(); toast('Picture removed'); renderSettings(); } catch (e) { fail(e); } });
$('#open-gh').addEventListener('click', () => window.open('https://github.com/grahamhacky/Flower-Client/releases', '_blank'));

/* ------------------------------------------------------------- updates */
const UPD = { idle: 'Up to date', checking: 'Checking', available: 'Update available', downloading: 'Downloading', ready: 'Restart to install', error: 'Check failed', unsupported: 'Updates work in the installed app' };
(function updates() {
  const banner = $('#update-banner'), text = $('#update-text'), btn = $('#update-action');
  let mode = 'idle';
  const show = () => { banner.hidden = false; paintIcons(banner); requestAnimationFrame(() => applyLenses(banner)); };
  api.updater.onAvailable((i) => { mode = 'available'; text.textContent = `Flower ${i.version} is available`; btn.textContent = 'Download'; btn.disabled = false; show(); });
  api.updater.onProgress(({ percent }) => { if (mode !== 'downloading') return; $('#update-bar').hidden = false; $('#update-fill').style.width = percent + '%'; text.textContent = `Downloading ${percent}%`; });
  api.updater.onReady((i) => { mode = 'ready'; text.textContent = `Flower ${i.version || ''} is ready`; btn.textContent = 'Restart and install'; btn.disabled = false; show(); });
  api.updater.onError(({ message }) => { if (mode === 'downloading') { mode = 'error'; text.textContent = message; btn.textContent = 'Retry'; btn.disabled = false; show(); } });
  btn.addEventListener('click', async () => {
    if (mode === 'ready') { btn.disabled = true; try { await api.updater.install(); } catch (e) { btn.disabled = false; fail(e); } return; }
    mode = 'downloading'; btn.disabled = true; text.textContent = 'Starting the download';
    try { await api.updater.download(); } catch (e) { mode = 'error'; btn.textContent = 'Retry'; btn.disabled = false; fail(e); }
  });
  $('#update-dismiss').addEventListener('click', () => { banner.hidden = true; });
  $('#update-check').addEventListener('click', async (e) => {
    const b = e.currentTarget; b.disabled = true; $('#update-status').textContent = 'Checking';
    try { const r = await api.updater.check(); $('#update-status').textContent = UPD[r && r.status] || ''; if (r && r.status === 'idle') toast('Flower is up to date'); } catch (err) { fail(err); }
    b.disabled = false;
  });
})();

/* ------------------------------------------------------------- welcome to 2.0 */
let migration = null;
function renderMigration() {
  const m = migration, box = $('#mig-report');
  if (m && m.error) box.innerHTML = `<b>Moving your old files didn't finish:</b> ${esc(m.error)}. Nothing was deleted. Your old files are still in the launcher folder.`;
  else if (m) box.innerHTML = `<b>Your stuff moved into the ${esc(m.instance)} instance.</b> ${m.moved.includes('saves') ? 'Worlds, ' : ''}settings${m.keptMods ? ` and ${m.keptMods} mod${m.keptMods === 1 ? '' : 's'} you added` : ''} came along. The old shared mods folder is kept as ${esc((m.oldModsDir || '').split(/[\\/]/).pop() || 'mods-before-2.0')}, so nothing was deleted.`;
  else box.innerHTML = '<b>Each version keeps its own files.</b> Pick a version in Instances and it gets a fresh folder for mods, worlds and settings.';
}
$('#welcome-go').addEventListener('click', async () => { sheet('welcome', false); await save({ seen2: true }); });

/* ------------------------------------------------------------- boot */
async function boot() {
  paintIcons();
  try {
    const [info, settings, account, modules, perfMeta, vers, pres, sys, mig] = await Promise.all([
      api.app.info(), api.settings.get(), api.account.get().catch(() => null), api.modules.get().catch(() => []), api.modules.performance(), api.versions.get(), api.presets.get(), api.system.get(), api.migration.get().catch(() => null),
    ]);
    Object.assign(state, { info, settings, account, modules, perfMeta, versions: vers.list, presets: pres.list, system: sys });
    migration = mig;
    FlowerBG.mount(bgCanvas, settings.menuBackground);
    applyLook();
    await loadInstances();
    renderAccount();
    initServer();
    go('home');
    refreshPerfStatus();
    if (!settings.seen2) { renderMigration(); setTimeout(() => sheet('welcome'), 700); }
    if (!info.flowerBundled) appendLog('[warn] No Flower mod is bundled for this version in this build.');
  } catch (e) { fail(new Error('Could not load settings: ' + e.message)); }
}
api.versions.onAdded((ids) => { api.versions.get().then((v) => { state.versions = v.list; }); toast(`Minecraft ${ids[0]} is out`, 'Make an instance for it in Instances. Performance mods follow as soon as they have builds.'); });
boot();
