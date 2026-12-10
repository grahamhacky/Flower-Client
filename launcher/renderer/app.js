'use strict';

const api = window.flower;
const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

const state = { settings: null, account: null, modules: [], perf: {}, info: null, busy: false, page: 'home' };
const bloom = new window.FlowerBloom($('#bloom'));

/* ---------------- placement of the flower per page ---------------- */
const ANCHORS = { browse: [0.66, 0.4, 0.26], home: [0.7, 0.42, 0.22], mods: [0.66, 0.4, 0.26], server: [0.78, 0.38, 0.2], settings: [0.66, 0.4, 0.26], log: [0.7, 0.4, 0.24] };
function placeFlower(page, dur) {
  const [x, y, s] = ANCHORS[page] || ANCHORS.home;
  bloom.moveTo(x, y, s, dur);
}

/* ---------------- toasts ---------------- */
function toast(msg, kind = 'info', ms = 5200) {
  const el = document.createElement('div');
  el.className = 'toast ' + kind;
  el.textContent = msg;
  $('#toasts').appendChild(el);
  setTimeout(() => { el.classList.add('out'); setTimeout(() => el.remove(), 300); }, ms);
}

/* ---------------- navigation ---------------- */
function go(page) {
  state.page = page;
  if (page === 'browse' && !mr.loaded && !mr.reqId) mrLoad(true);
  $$('.nav').forEach((b) => b.classList.toggle('active', b.dataset.page === page));
  $$('.page').forEach((p) => p.classList.toggle('active', p.id === 'page-' + page));
  placeFlower(page, 900);
}
$$('.nav').forEach((b) => b.addEventListener('click', () => go(b.dataset.page)));

/* ---------------- window controls ---------------- */
$$('[data-win]').forEach((b) => b.addEventListener('click', () => api.window[b.dataset.win]()));

/* ---------------- account ---------------- */
function renderAccount() {
  const box = $('#account');
  const a = state.account;
  if (a) {
    box.innerHTML = `<div class="acct-chip"><img alt="" src="https://mc-heads.net/avatar/${esc(a.id)}/52" /><b>${esc(a.name)}</b><button id="logout">Sign out</button></div>`;
    const img = box.querySelector('img');
    img.addEventListener('error', () => { img.removeAttribute('src'); });
    $('#logout').addEventListener('click', async () => {
      await api.account.logout();
      state.account = null;
      renderAccount();
      toast('Signed out.');
    });
  } else {
    box.innerHTML = `<button class="ms-btn" id="login"><span class="ms-logo"><i style="background:#f25022"></i><i style="background:#7fba00"></i><i style="background:#00a4ef"></i><i style="background:#ffb900"></i></span>Sign in with Microsoft</button>`;
    $('#login').addEventListener('click', login);
  }
  renderPlay();
}

async function login() {
  try {
    setStatus('Waiting for Microsoft sign-in…');
    state.account = await api.account.login();
    renderAccount();
    setStatus('Ready');
    toast(`Signed in as ${state.account.name}.`);
  } catch (e) {
    setStatus('Ready');
    toast(e.message, 'error');
  }
}

/* ---------------- play ---------------- */
function renderPlay() {
  const btn = $('#play');
  btn.classList.toggle('signin', !state.account && !state.busy);
  btn.disabled = state.busy;
  btn.querySelector('.play-label').textContent = state.busy ? 'Launching' : state.account ? 'Play' : 'Sign in';
  const mc = state.info ? state.info.mc : '1.21.1';
  const joining = state.settings && state.settings.joinOnLaunch && state.settings.server;
  btn.querySelector('.play-sub').textContent = state.account || state.busy
    ? (joining ? `→ ${state.settings.server}` : `${mc} · Fabric`)
    : 'Microsoft';
}

function setStatus(text, pct) {
  $('#status-text').textContent = text;
  if (typeof pct === 'number') $('#bar').style.width = Math.round(pct * 100) + '%';
}

function setBusy(b) {
  state.busy = b;
  document.body.classList.toggle('busy', b);
  renderPlay();
}

$('#play').addEventListener('click', async () => {
  if (state.busy) return;
  if (!state.account) return login();
  setBusy(true);
  setStatus('Starting', 0.01);
  bloom.scatter();
  appendLog('— Launch ' + new Date().toLocaleTimeString() + ' —');
  try {
    await api.game.launch();
  } catch (e) {
    setBusy(false);
    setStatus('Ready', 0);
    toast(e.message, 'error', 8000);
    appendLog('[error] ' + e.message);
    regrow();
    if (/sign in/i.test(e.message)) { state.account = await api.account.get().catch(() => null); renderAccount(); }
  }
});

function regrow() {
  if (bloom.state === 'gone' || bloom.state === 'scattering') {
    const wait = bloom.state === 'scattering' ? 2600 : 200;
    bloom.bloomDur = 3200; // regrowth is quicker than the first bloom
    setTimeout(() => bloom.bloom(), wait);
  }
}

api.game.onProgress(({ pct, text }) => setStatus(text, pct));
api.game.onState((s) => {
  if (s === 'starting') setStatus('Starting Minecraft…', 0.97);
  if (s === 'running') { setStatus('Playing', 1); $('.play-label').textContent = 'Playing'; }
  if (s === 'closed') {
    setBusy(false);
    setStatus('Ready', 0);
    regrow();
  }
});
api.game.onError((m) => toast(m, 'error', 9000));

/* ---------------- log ---------------- */
const logEl = $('#log');
let logLines = 0;
function appendLog(line) {
  const atBottom = logEl.scrollTop + logEl.clientHeight >= logEl.scrollHeight - 30;
  const span = document.createElement('span');
  if (/\b(WARN|warn)\b|\[warn\]/.test(line)) span.className = 'warn';
  if (/\b(ERROR|FATAL|Exception)\b|\[error\]/.test(line)) span.className = 'err';
  span.textContent = line + '\n';
  logEl.appendChild(span);
  if (++logLines > 4000) { logEl.firstChild.remove(); logLines--; }
  if (atBottom) logEl.scrollTop = logEl.scrollHeight;
}
api.game.onLog(appendLog);
$('#copy-log').addEventListener('click', async () => { await navigator.clipboard.writeText(logEl.textContent); toast('Log copied.'); });
$('#clear-log').addEventListener('click', () => { logEl.textContent = ''; logLines = 0; });

/* ---------------- mods ---------------- */
function rowItem({ name, tag, desc, checked, onChange }) {
  const row = document.createElement('label');
  row.className = 'row-item';
  row.innerHTML = `<div class="ri-text"><div class="ri-name">${esc(name)}${tag ? `<span class="ri-tag">${esc(tag)}</span>` : ''}</div><div class="ri-desc">${esc(desc)}</div></div><span class="switch"><input type="checkbox" ${checked ? 'checked' : ''}/><span></span></span>`;
  row.querySelector('input').addEventListener('change', (e) => onChange(e.target.checked, e.target));
  return row;
}

function renderMods() {
  const list = $('#module-list');
  list.innerHTML = '';
  state.modules.forEach((m) => {
    list.appendChild(rowItem({
      name: m.name, tag: m.category, desc: m.desc, checked: m.enabled,
      onChange: async (on, input) => {
        try { state.modules = await api.modules.set(m.name, on); renderFacts(); }
        catch (e) { input.checked = !on; toast(e.message, 'error'); }
      },
    }));
  });
  $('#mod-count').textContent = `${state.modules.filter((m) => m.enabled).length} of ${state.modules.length} on`;

  const perf = $('#perf-list');
  perf.innerHTML = '';
  Object.entries(state.perf).forEach(([slug, p]) => {
    perf.appendChild(rowItem({
      name: p.name, desc: p.desc, checked: !!state.settings.performanceMods[slug],
      onChange: async (on) => {
        state.settings = await api.settings.set({ performanceMods: { [slug]: on }, fpsPreset: 'custom' });
        renderPresets();
        renderFacts();
      },
    }));
  });
}

function renderPresets() {
  const box = $('#preset-list');
  if (!box || !state.presets) return;
  const sel = state.settings.fpsPreset || 'custom';
  box.innerHTML = state.presets.map((p) =>
    `<button type="button" class="preset${p.key === sel ? ' on' : ''}" data-key="${esc(p.key)}">`
    + `<b>${esc(p.name)}</b><span>${esc(p.desc)}</span></button>`
  ).join('');
  box.querySelectorAll('.preset').forEach((b) => b.addEventListener('click', async () => {
    try {
      const r = await api.presets.apply(b.dataset.key);
      state.settings = r.settings;
      renderPresets();
      renderMods();
      renderFacts();
      toast(`${b.querySelector('b').textContent} preset applied. Press Play to use it.`);
    } catch (e) { toast(e.message, 'error'); }
  }));
}

function renderBench() {
  const btn = $('#bench-btn');
  const out = $('#bench-result');
  if (!btn) return;
  btn.addEventListener('click', async () => {
    const old = btn.textContent;
    btn.disabled = true; btn.textContent = 'Benchmarking…'; out.hidden = true;
    try {
      const r = await api.bench.run();
      out.innerHTML =
        '<div class="bench-grid">'
        + `<div><span>CPU</span><b>${esc(r.cpu)} · ${r.threads}t</b></div>`
        + `<div><span>GPU</span><b>${esc(r.gpu)}</b></div>`
        + `<div><span>Memory</span><b>${fmtGb(r.ramMb)}</b></div>`
        + `<div><span>CPU bench</span><b>${r.mops} Mops/s</b></div>`
        + '</div>'
        + `<div class="bench-rec"><div class="bench-rec-text"><span>Recommended</span><b>${esc(r.presetName)} preset</b><p>${esc(r.reason)}</p></div>`
        + `<button type="button" class="primary-sm" id="bench-apply">Apply ${esc(r.presetName)}</button></div>`;
      out.hidden = false;
      $('#bench-apply').addEventListener('click', async () => {
        try {
          const rr = await api.presets.apply(r.preset);
          state.settings = rr.settings; renderPresets(); renderMods(); renderFacts();
          toast(`${r.presetName} preset applied. Press Play to use it.`);
        } catch (e) { toast(e.message, 'error'); }
      });
    } catch (e) { toast(e.message, 'error'); }
    finally { btn.disabled = false; btn.textContent = old; }
  });
}

async function renderSkin() {
  const box = $('#skin-control');
  if (!box) return;
  if (!state.account) { box.innerHTML = '<span class="skin-hint">Sign in to preview and change your skin.</span>'; return; }
  box.innerHTML =
    '<div class="skin-wrap">'
    + '<canvas class="skin-canvas" id="skin-canvas" aria-label="Skin preview"></canvas>'
    + '<div class="skin-actions">'
    + '<div class="skin-variant" id="skin-variant"><button type="button" data-v="classic" class="on">Classic</button><button type="button" data-v="slim">Slim</button></div>'
    + '<button type="button" class="ghost" id="skin-choose">Choose PNG</button>'
    + '<button type="button" class="primary-sm" id="skin-apply" disabled>Apply skin</button>'
    + '<button type="button" class="ghost" id="skin-reset">Reset to default</button>'
    + '<span class="skin-hint" id="skin-status">Loading your current skin…</span>'
    + '</div></div>';

  const canvas = $('#skin-canvas');
  const status = $('#skin-status');
  let variant = 'classic';
  let pending = null;        // chosen-but-not-applied file path
  let pendingTex = null;     // its data-URL preview
  let currentTex = null;     // the applied skin's data-URL

  const setVariantUI = (v) => $('#skin-variant').querySelectorAll('button').forEach((b) => b.classList.toggle('on', b.dataset.v === v));
  const paint = async (tex) => { if (tex) { try { await window.FlowerSkin.renderFrom(canvas, tex, variant); } catch { /* ignore */ } } };

  const drawCurrent = async () => {
    try {
      const cur = await api.skins.current();
      variant = cur.variant === 'slim' ? 'slim' : 'classic';
      currentTex = cur.texture; setVariantUI(variant);
      await paint(currentTex);
      status.textContent = cur.texture ? `Current skin · ${variant === 'slim' ? 'Slim' : 'Classic'}` : 'Using the default skin.';
    } catch (e) { status.textContent = e.message; }
  };

  $('#skin-variant').querySelectorAll('button').forEach((b) => b.addEventListener('click', async () => {
    variant = b.dataset.v; setVariantUI(variant);
    await paint(pending ? pendingTex : currentTex);
  }));

  $('#skin-choose').addEventListener('click', async () => {
    try {
      const r = await api.skins.choose();
      if (!r) return;
      pending = r.path; pendingTex = r.texture;
      await paint(pendingTex);
      $('#skin-apply').disabled = false;
      status.textContent = 'Preview — press Apply to set it.';
    } catch (e) { toast(e.message, 'error'); }
  });

  $('#skin-apply').addEventListener('click', async () => {
    if (!pending) return;
    const btn = $('#skin-apply'); btn.disabled = true; status.textContent = 'Uploading…';
    try {
      const cur = await api.skins.apply(pending, variant);
      pending = null; pendingTex = null;
      variant = cur.variant === 'slim' ? 'slim' : 'classic'; setVariantUI(variant);
      currentTex = cur.texture; await paint(currentTex);
      status.textContent = 'Skin applied.';
      toast('Skin applied to your account.');
    } catch (e) { btn.disabled = false; status.textContent = e.message; toast(e.message, 'error'); }
  });

  $('#skin-reset').addEventListener('click', async () => {
    status.textContent = 'Resetting…';
    try {
      const cur = await api.skins.reset();
      pending = null; pendingTex = null; $('#skin-apply').disabled = true;
      currentTex = cur.texture; await paint(currentTex);
      status.textContent = 'Reset to the default skin.';
      toast('Skin reset.');
    } catch (e) { status.textContent = e.message; toast(e.message, 'error'); }
  });

  drawCurrent();
}

/* ---------------- modrinth ---------------- */
const mr = { view: 'search', sort: 'relevance', q: '', offset: 0, total: 0, hits: [], busy: new Map(), installed: {}, loaded: false, reqId: 0 };

function fmtNum(n) {
  if (n >= 1e6) return (n / 1e6).toFixed(n >= 1e7 ? 0 : 1) + 'M';
  if (n >= 1e3) return (n / 1e3).toFixed(n >= 1e4 ? 0 : 1) + 'K';
  return String(n);
}

function mrIcon(url, title) {
  return url
    ? `<img class="mr-icon" alt="" loading="lazy" src="${esc(url)}" />`
    : `<div class="mr-icon ph">${esc((title || '?').trim().charAt(0).toUpperCase())}</div>`;
}

function mrButton(id, installedNow, managed) {
  if (managed) return `<span class="mr-tag">Managed in Mods</span>`;
  const b = mr.busy.get(id);
  if (b) return `<button class="mr-btn busy" disabled><i style="--p:${Math.round((b.pct || 0) * 100)}%"></i>${b.label}</button>`;
  return installedNow
    ? `<button class="mr-btn done" data-remove="${esc(id)}"><span class="a">Installed</span><span class="b">Remove</span></button>`
    : `<button class="mr-btn" data-install="${esc(id)}">Install</button>`;
}

function renderModrinth() {
  const list = $('#mr-list');
  $('#mr-count').textContent = Object.keys(mr.installed).length || '';
  $('#mr-bar').hidden = mr.view !== 'search';
  $$('#mr-view button').forEach((b) => b.setAttribute('aria-checked', String(b.dataset.view === mr.view)));
  $$('#mr-sort button').forEach((b) => b.setAttribute('aria-checked', String(b.dataset.sort === mr.sort)));

  if (mr.view === 'installed') {
    const entries = Object.entries(mr.installed);
    $('#mr-more').hidden = true;
    $('#mr-status').textContent = entries.length ? 'Changes apply next time you press Play.' : '';
    list.innerHTML = entries.length
      ? entries.map(([id, e]) => `<div class="mr-item">${mrIcon(e.icon, e.title)}<div class="mr-text"><div class="mr-title">${esc(e.title)}<span class="mr-by mono">${esc(e.version || '')}</span></div><div class="mr-desc">${e.dependency ? 'Installed as a dependency' : esc(e.filename)}</div></div>${mrButton(id, true, false)}</div>`).join('')
      : `<div class="mr-empty"><b>Nothing installed from Modrinth yet.</b><span>Find something in Discover.</span></div>`;
    return;
  }
  list.innerHTML = mr.hits.length
    ? mr.hits.map((h) => `<div class="mr-item">${mrIcon(h.icon, h.title)}<div class="mr-text"><div class="mr-title">${esc(h.title)}<span class="mr-by">by ${esc(h.author)}</span></div><div class="mr-desc">${esc(h.description)}</div><div class="mr-meta mono"><span>↓ ${fmtNum(h.downloads)}</span><span>♥ ${fmtNum(h.follows)}</span>${h.categories.map((c) => `<span class="mr-cat">${esc(c)}</span>`).join('')}</div></div>${mrButton(h.id, !!mr.installed[h.id], h.managed)}</div>`).join('')
    : mr.loaded ? `<div class="mr-empty"><b>No mods found.</b><span>Try a different search.</span></div>` : skeletonRows();
  $('#mr-more').hidden = mr.hits.length >= mr.total || !mr.hits.length;
  $('#mr-status').textContent = mr.loaded && mr.hits.length ? `${mr.hits.length} of ${fmtNum(mr.total)}` : '';
}

function skeletonRows() {
  return Array.from({ length: 6 }, () => `<div class="mr-item sk"><div class="mr-icon"></div><div class="mr-text"><i></i><i></i></div></div>`).join('');
}

async function mrLoad(reset) {
  const id = ++mr.reqId;
  if (reset) { mr.offset = 0; mr.hits = []; mr.loaded = false; renderModrinth(); }
  try {
    const [res, inst] = await Promise.all([
      api.modrinth.search({ query: mr.q, sort: mr.sort, offset: mr.offset, limit: 20 }),
      api.modrinth.installed(),
    ]);
    if (id !== mr.reqId) return; // a newer search superseded this one
    mr.installed = inst;
    mr.total = res.total;
    mr.hits = reset ? res.hits : mr.hits.concat(res.hits);
    mr.offset = mr.hits.length;
    mr.loaded = true;
    renderModrinth();
  } catch (e) {
    if (id !== mr.reqId) return;
    mr.loaded = true;
    renderModrinth();
    $('#mr-status').textContent = 'Could not reach Modrinth. Check your connection.';
    toast(e.message, 'error');
  }
}

async function mrRefreshInstalled() {
  try { mr.installed = await api.modrinth.installed(); } catch { /* ignore */ }
  renderModrinth();
}

let mrTimer;
$('#mr-q').addEventListener('input', (e) => {
  clearTimeout(mrTimer);
  mrTimer = setTimeout(() => { mr.q = e.target.value.trim(); mrLoad(true); }, 320);
});
$('#mr-sort').addEventListener('click', (e) => {
  const b = e.target.closest('button'); if (!b) return;
  mr.sort = b.dataset.sort; mrLoad(true);
});
$('#mr-view').addEventListener('click', (e) => {
  const b = e.target.closest('button'); if (!b) return;
  mr.view = b.dataset.view;
  if (mr.view === 'installed') mrRefreshInstalled(); else renderModrinth();
});
$('#mr-more').addEventListener('click', () => mrLoad(false));
$('#mr-list').addEventListener('error', (e) => {
  if (e.target.tagName === 'IMG') e.target.replaceWith(Object.assign(document.createElement('div'), { className: 'mr-icon ph', textContent: '•' }));
}, true);
$('#mr-list').addEventListener('click', async (e) => {
  const ins = e.target.closest('[data-install]');
  const rem = e.target.closest('[data-remove]');
  if (ins) {
    const id = ins.dataset.install;
    mr.busy.set(id, { label: 'Installing', pct: 0 });
    renderModrinth();
    try {
      const added = await api.modrinth.install(id);
      toast(added.length > 1 ? `Installed ${added[added.length - 1]} + ${added.length - 1} dependenc${added.length === 2 ? 'y' : 'ies'}.` : `Installed ${added[0] || 'mod'}.`);
    } catch (err) { toast(err.message, 'error', 7000); }
    mr.busy.delete(id);
    mrRefreshInstalled();
  } else if (rem) {
    const id = rem.dataset.remove;
    mr.busy.set(id, { label: 'Removing', pct: 1 });
    renderModrinth();
    try { await api.modrinth.uninstall(id); } catch (err) { toast(err.message, 'error'); }
    mr.busy.delete(id);
    mrRefreshInstalled();
  }
});
api.modrinth.onProgress(({ pct }) => {
  for (const b of mr.busy.values()) if (b.label === 'Installing') b.pct = pct;
  $$('#mr-list .mr-btn.busy i').forEach((el) => el.style.setProperty('--p', Math.round(pct * 100) + '%'));
});

/* ---------------- settings ---------------- */
function fmtGb(mb) { return (mb / 1024).toFixed(mb % 1024 ? 1 : 0) + ' GB'; }

function renderSettings() {
  const s = state.settings;
  const rec = (state.system && state.system.recommended) || { ramMb: s.ramMb, jvmArgs: s.jvmArgs };
  const auto = !!s.autoJvm;
  const ram = $('#ram');
  const jvm = $('#jvmArgs');
  ram.value = auto ? rec.ramMb : s.ramMb;
  ram.disabled = auto;
  jvm.disabled = auto;
  const fill = () => {
    ram.style.setProperty('--fill', ((ram.value - ram.min) / (ram.max - ram.min)) * 100 + '%');
    $('#ram-out').textContent = fmtGb(Number(ram.value)) + (auto ? ' · auto' : '');
  };
  fill();
  ram.oninput = fill;
  ram.onchange = () => save({ ramMb: Number(ram.value), autoJvm: false }).then(renderSettings); // manual edit turns auto off

  $('#autoJvm').checked = auto;
  $('#autoJvm').onchange = (e) => save({ autoJvm: e.target.checked }).then(renderSettings);

  $('#width').value = s.width;
  $('#height').value = s.height;
  $('#fullscreen').checked = !!s.fullscreen;
  $('#gameDir').value = s.gameDir;
  $('#javaPath').value = s.javaPath || '';
  $('#jvmArgs').value = auto ? rec.jvmArgs : (s.jvmArgs || '');
  $('#closeOnLaunch').checked = !!s.closeOnLaunch;
  $('#server').value = s.server || '';
  $('#joinOnLaunch').checked = !!s.joinOnLaunch;
  $('#joinOnLaunch').disabled = !s.server;
  renderThemes();
  renderIntegrations();
}

async function renderCape() {
  const box = $('#cape-control');
  if (!box) return;
  let st = { unlocked: false, cape: 'none' };
  try { st = await api.cape.status(); } catch { /* ignore */ }
  if (st.unlocked) {
    box.innerHTML = `<div class="cape-on"><span class="cape-badge">\u2713 Flower cape unlocked</span><label class="switch"><input type="checkbox" id="cape-wear" ${st.cape !== 'none' ? 'checked' : ''}/><span></span></label><span class="cape-wear-label">Wear it</span></div>`;
    $('#cape-wear').addEventListener('change', async (e) => { try { await api.cape.set(e.target.checked); } catch (err) { toast(err.message, 'error'); } });
  } else {
    box.innerHTML = `<div class="cape-redeem"><input type="text" id="cape-code" class="mono" placeholder="Enter code" spellcheck="false" autocomplete="off" /><button type="button" class="ghost" id="cape-redeem-btn">Redeem</button></div>`;
    const go = async () => {
      const code = $('#cape-code').value.trim();
      if (!code) return;
      try {
        const r = await api.cape.redeem(code);
        if (r.ok) { toast(r.message + ' Restart Minecraft to see it.'); renderCape(); }
        else { toast(r.message, 'error'); $('#cape-code').select(); }
      } catch (err) { toast(err.message, 'error'); }
    };
    $('#cape-redeem-btn').addEventListener('click', go);
    $('#cape-code').addEventListener('keydown', (e) => { if (e.key === 'Enter') go(); });
  }
}

async function renderBackground() {
  try { $('#bg-state').value = (await api.background.has()) ? 'Custom image set' : 'Default panorama'; } catch { /* ignore */ }
}

async function renderIntegrations() {
  try { $('#discordAppId').value = await api.discord.getAppId(); } catch { /* ignore */ }
  renderCape();
  renderBackground();
  renderSkin();
  renderUpdates();
}

function renderThemes() {
  const box = $('#bloom-themes');
  const current = state.settings.bloomTheme || 'auto';
  const autoKey = window.FlowerBloom.seasonFor();
  const opts = [['auto', `Auto · ${window.FlowerBloom.THEMES[autoKey]}`], ...Object.entries(window.FlowerBloom.THEMES)];
  box.innerHTML = opts.map(([k, label]) => `<button type="button" role="radio" aria-checked="${k === current}" data-theme="${k}">${esc(label)}</button>`).join('');
  box.querySelectorAll('button').forEach((b) => b.addEventListener('click', async () => {
    await save({ bloomTheme: b.dataset.theme });
    renderThemes();
    bloom.setTheme(b.dataset.theme);
    bloom.bloomDur = 3200;
    bloom.bloom();
  }));
}

async function save(patch, quiet) {
  try {
    state.settings = await api.settings.set(patch);
    renderFacts();
  } catch (e) {
    if (!quiet) toast(e.message, 'error');
  }
}

$('#width').addEventListener('change', (e) => save({ width: Number(e.target.value) }));
$('#height').addEventListener('change', (e) => save({ height: Number(e.target.value) }));
$('#fullscreen').addEventListener('change', (e) => save({ fullscreen: e.target.checked }));
$('#jvmArgs').addEventListener('change', (e) => save({ jvmArgs: e.target.value.trim(), autoJvm: false }).then(renderSettings));
$('#closeOnLaunch').addEventListener('change', (e) => save({ closeOnLaunch: e.target.checked }));
$('#server').addEventListener('change', async (e) => {
  const had = state.settings.joinOnLaunch;
  await save({ server: e.target.value });
  // a cleared address can't be joined; keep the toggle honest
  if (had && !state.settings.server) toast('Server address cleared — join on launch turned off.', 'info');
  renderSettings();
  renderPlay();
});
$('#joinOnLaunch').addEventListener('change', async (e) => {
  if (e.target.checked && !state.settings.server) { e.target.checked = false; toast('Enter a server address first.', 'info'); return; }
  await save({ joinOnLaunch: e.target.checked });
  renderPlay();
});
$('#browse-dir').addEventListener('click', async () => {
  const dir = await api.settings.pickFolder();
  if (dir) { await save({ gameDir: dir }); renderSettings(); state.modules = await api.modules.get(); renderMods(); }
});
$('#open-dir').addEventListener('click', () => api.settings.openGameDir().catch((e) => toast(e.message, 'error')));
$('#browse-java').addEventListener('click', async () => {
  const p = await api.settings.pickJava();
  if (p) { await save({ javaPath: p }); renderSettings(); }
});
$('#clear-java').addEventListener('click', async () => { await save({ javaPath: '' }); renderSettings(); });
$('#discordAppId').addEventListener('change', async (e) => {
  try { e.target.value = await api.discord.setAppId(e.target.value); toast('Saved. Enable "Discord Presence" in Mods, and make sure Discord is open.'); }
  catch (err) { toast(err.message, 'error'); }
});
$('#bg-choose').addEventListener('click', async () => {
  try { if (await api.background.choose()) { toast('Menu background set. Restart Minecraft to see it.'); renderBackground(); } }
  catch (err) { toast(err.message, 'error'); }
});
$('#bg-clear').addEventListener('click', async () => { try { await api.background.clear(); renderBackground(); toast('Back to the default panorama.'); } catch (err) { toast(err.message, 'error'); } });
$('#discord-help').addEventListener('click', () => {
  window.open('https://discord.com/developers/applications', '_blank', 'noopener');
  toast('Create an application, copy its Application ID here, and upload a square icon named "flower" under Rich Presence > Art Assets.', 'info', 9000);
});

/* ---------------- host a server ---------------- */
const SRV_STATE_LABEL = { stopped: 'Stopped', installing: 'Downloading…', starting: 'Starting…', running: 'Running', stopping: 'Stopping…' };
const srvConsole = $('#srv-console');
let srvConsoleLines = 0;
let srvStatus = { state: 'stopped' };

function srvLog(line) {
  if (!srvConsole) return;
  const atBottom = srvConsole.scrollTop + srvConsole.clientHeight >= srvConsole.scrollHeight - 30;
  const span = document.createElement('span');
  if (/\b(WARN|warn)\b|\[warn\]/.test(line)) span.className = 'warn';
  if (/\b(ERROR|FATAL|Exception)\b|\[error\]/.test(line)) span.className = 'err';
  span.textContent = line + '\n';
  srvConsole.appendChild(span);
  if (++srvConsoleLines > 4000) { srvConsole.firstChild.remove(); srvConsoleLines--; }
  if (atBottom) srvConsole.scrollTop = srvConsole.scrollHeight;
}

function srvSetState(st) {
  srvStatus.state = st;
  const running = st === 'running';
  const busy = st === 'installing' || st === 'starting' || st === 'stopping';
  const badge = $('#srv-state');
  badge.textContent = SRV_STATE_LABEL[st] || st;
  badge.className = 'srv-state mono' + (running ? ' running' : busy ? ' ' + st : '');
  const toggle = $('#srv-toggle');
  toggle.classList.toggle('running', running);
  toggle.disabled = busy;
  toggle.querySelector('.play-label').textContent = running ? 'Stop server' : busy ? SRV_STATE_LABEL[st] : 'Start server';
  $('#srv-status-text').textContent = running ? 'Server is up' : busy ? SRV_STATE_LABEL[st] : 'Ready';
  if (!busy && st !== 'installing') $('#srv-bar').style.width = running ? '100%' : '0%';
  const cmd = $('#srv-cmd'), send = $('#srv-send');
  cmd.disabled = !running; send.disabled = !running;
  // lock config while the server is up so changes don't fight the live process
  $('#srv-config').querySelectorAll('select, input, #srv-browse').forEach((el) => {
    if (el.id === 'srv-cmd' || el.id === 'srv-send') return;
    el.disabled = running || busy;
  });
  renderConn();
}

async function renderConn() {
  const conn = $('#srv-conn');
  if (!conn) return;
  const c = state.settings.serverConfig || {};
  const port = c.port || 25565;
  if (srvStatus.state !== 'running') {
    conn.textContent = 'Start the server to get your connection address.';
    return;
  }
  let ip = '127.0.0.1';
  try { ip = await api.server.localIp(); } catch { /* ignore */ }
  const lan = port === 25565 ? ip : `${ip}:${port}`;
  const players = (srvStatus.players && srvStatus.players.length) ? ` · ${srvStatus.players.length} online` : '';
  const pub = srvStatus.public;

  let internet;
  if (pub && pub.disabled) {
    internet = `Internet: <span class="srv-off">off</span> — turn on “Open to the internet” to let friends elsewhere join.`;
  } else if (!pub) {
    internet = `Internet: <span class="srv-wait">opening your router…</span>`;
  } else if (pub.mapped && pub.reachable) {
    const addr = port === 25565 ? pub.externalIp : `${pub.externalIp}:${port}`;
    internet = `🌍 Anyone can join at <b>${esc(addr)}</b> — share this with friends.`;
  } else if (pub.mapped && !pub.reachable) {
    internet = `Router opened the port, but your ISP uses carrier-grade NAT, so the address isn’t directly reachable. A free tunnel like <b>playit.gg</b> is the only fix for friends outside your network.`;
  } else {
    internet = `Couldn’t auto-open your router (UPnP off or unsupported). Enable UPnP in your router settings and restart the server, or use a tunnel like <b>playit.gg</b>.`;
  }

  conn.innerHTML =
    `${internet}<br>` +
    `Same Wi-Fi/LAN: <b>${esc(lan)}</b>${players} · On this PC: <b>localhost</b>`;
}

function initServer() {
  const c = state.settings.serverConfig || {};
  // version list mirrors the client's installable versions
  const vsel = $('#srv-version');
  if (state.versions) vsel.innerHTML = state.versions.map((v) => `<option value="${v.id}">${v.id}${v.recommended ? ' · recommended' : ''}</option>`).join('');
  $('#srv-type').value = c.type || 'vanilla';
  vsel.value = c.mcVersion || (state.info && state.info.mc) || '1.21.1';
  $('#srv-port').value = c.port || 25565;
  $('#srv-maxplayers').value = c.maxPlayers || 10;
  $('#srv-gamemode').value = c.gamemode || 'survival';
  $('#srv-difficulty').value = c.difficulty || 'normal';
  $('#srv-motd').value = c.motd || '';
  $('#srv-seed').value = c.seed || '';
  $('#srv-pvp').checked = c.pvp !== false;
  $('#srv-online').checked = c.onlineMode !== false;
  $('#srv-whitelist').checked = !!c.whitelist;
  $('#srv-upnp').checked = c.upnp !== false;
  $('#srv-eula').checked = !!c.eulaAccepted;
  $('#srv-dir').value = c.dir || '(default launcher folder)';
  const ram = $('#srv-ram');
  ram.value = c.ramMb || 2048;
  const ramFill = () => {
    ram.style.setProperty('--fill', ((ram.value - ram.min) / (ram.max - ram.min)) * 100 + '%');
    $('#srv-ram-out').textContent = fmtGb(Number(ram.value));
  };
  ramFill();
  ram.oninput = ramFill;

  // persist config on change
  const bind = (id, key, get) => $(id).addEventListener('change', (e) => saveServer({ [key]: get ? get(e.target) : e.target.value }));
  bind('#srv-type', 'type');
  bind('#srv-version', 'mcVersion');
  bind('#srv-port', 'port', (t) => Number(t.value));
  bind('#srv-maxplayers', 'maxPlayers', (t) => Number(t.value));
  bind('#srv-gamemode', 'gamemode');
  bind('#srv-difficulty', 'difficulty');
  bind('#srv-motd', 'motd');
  bind('#srv-seed', 'seed');
  bind('#srv-pvp', 'pvp', (t) => t.checked);
  bind('#srv-online', 'onlineMode', (t) => t.checked);
  bind('#srv-whitelist', 'whitelist', (t) => t.checked);
  bind('#srv-upnp', 'upnp', (t) => t.checked);
  bind('#srv-eula', 'eulaAccepted', (t) => t.checked);
  $('#srv-ram').addEventListener('change', (e) => saveServer({ ramMb: Number(e.target.value) }));

  $('#srv-browse').addEventListener('click', async () => {
    try { const d = await api.server.pickFolder(); if (d) { await refreshServer(); } } catch (err) { toast(err.message, 'error'); }
  });
  $('#srv-open').addEventListener('click', () => api.server.openFolder().catch((err) => toast(err.message, 'error')));

  $('#srv-toggle').addEventListener('click', async () => {
    if (srvStatus.state === 'running') { try { await api.server.stop(); } catch (err) { toast(err.message, 'error'); } return; }
    if (!$('#srv-eula').checked) { toast('Accept the Minecraft EULA first.', 'info'); return; }
    srvLog('— Start ' + new Date().toLocaleTimeString() + ' —');
    try { await api.server.start(); } catch (err) { toast(err.message, 'error'); srvLog('[error] ' + err.message); srvSetState('stopped'); }
  });

  $('#srv-cmd-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const input = $('#srv-cmd'); const cmd = input.value.trim();
    if (!cmd) return;
    try { await api.server.command(cmd); input.value = ''; } catch (err) { toast(err.message, 'error'); }
  });

  api.server.onLog(srvLog);
  api.server.onState(srvSetState);
  api.server.onProgress((p) => { const bar = $('#srv-bar'); if (bar) bar.style.width = Math.round((p || 0) * 100) + '%'; });
  api.server.onPlayers((list) => { srvStatus.players = list; renderConn(); });
  api.server.onPublic((info) => { srvStatus.public = info; renderConn(); });

  refreshServer();
}

async function saveServer(patch) {
  try { await api.server.config(patch); state.settings = await api.settings.get(); renderConn(); }
  catch (e) { toast(e.message, 'error'); }
}

async function refreshServer() {
  try {
    srvStatus = await api.server.status();
    state.settings = await api.settings.get();
    $('#srv-dir').value = (state.settings.serverConfig && state.settings.serverConfig.dir) || '(default launcher folder)';
    srvSetState(srvStatus.state);
  } catch { /* ignore */ }
}

/* ---------------- home facts ---------------- */
function renderFacts() {
  if (!state.settings) return;
  const on = state.modules.filter((m) => m.enabled).length;
  const perf = Object.entries(state.perf).filter(([k]) => state.settings.performanceMods[k]).map(([, p]) => p.name);
  const items = [
    ['Modules', `${on} active`],
    ['Performance', perf.length ? perf.slice(0, 2).join(', ') + (perf.length > 2 ? ` +${perf.length - 2}` : '') : 'Off'],
    ['Memory', fmtGb(state.settings.ramMb)],
  ];
  $('#facts').innerHTML = items.map(([k, v]) => `<div><dt>${esc(k)}</dt><dd>${esc(v)}</dd></div>`).join('');
}


/* ---------------- version selector ---------------- */
function applyVersionUI(id) {
  const v = (state.versions || []).find((x) => x.id === id) || {};
  $('#ver-value').textContent = id;
  $('#mc-version').textContent = id;
  $('#mr-version').textContent = id;
  if (state.info) state.info.mc = id;
  renderPlay();
  const note = $('#ver-note');
  if (v.flower) { note.hidden = true; note.textContent = ''; }
  else { note.hidden = false; note.textContent = `Fabric + performance mods run on ${id}. The Flower HUD is on 1.21.x for now.`; }
}

function buildVerMenu() {
  const cur = state.settings.mcVersion;
  $('#ver-menu').innerHTML = (state.versions || []).map((v) => {
    const tag = v.recommended ? '<span class="ver-tag">Recommended</span>' : v.flower ? '<span class="ver-tag">Flower HUD</span>' : '<span class="ver-tag dim">Perf only</span>';
    return `<li role="option" data-id="${esc(v.id)}" aria-selected="${v.id === cur}" class="${v.id === cur ? 'on' : ''}"><span class="mono">${esc(v.id)}</span>${tag}</li>`;
  }).join('');
}

function closeVerMenu() {
  $('#ver-menu').hidden = true;
  $('#ver-btn').setAttribute('aria-expanded', 'false');
}

async function selectVersion(id) {
  if (!id || id === state.settings.mcVersion) { closeVerMenu(); return; }
  try {
    state.settings = await api.settings.set({ mcVersion: id });
  } catch (e) { toast(e.message, 'error'); closeVerMenu(); return; }
  buildVerMenu();
  applyVersionUI(state.settings.mcVersion);
  renderFacts();
  closeVerMenu();
  mr.loaded = false; mr.hits = []; mr.offset = 0;
  if (state.page === 'browse') mrLoad(true);
  toast(`Minecraft ${state.settings.mcVersion} selected. Press Play to install and launch.`);
}

function renderVersionSelect() {
  if (!state.versions || !state.settings) return;
  buildVerMenu();
  applyVersionUI(state.settings.mcVersion);
  const btn = $('#ver-btn'), menu = $('#ver-menu');
  btn.addEventListener('click', (e) => {
    e.stopPropagation();
    const open = menu.hidden;
    menu.hidden = !open;
    btn.setAttribute('aria-expanded', String(open));
    if (open) { const on = menu.querySelector('.on'); if (on) on.scrollIntoView({ block: 'nearest' }); }
  });
  menu.addEventListener('click', (e) => {
    const li = e.target.closest('li[data-id]');
    if (li) selectVersion(li.dataset.id);
  });
  document.addEventListener('click', (e) => { if (!$('#verselect').contains(e.target)) closeVerMenu(); });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeVerMenu(); });
}

/* ---------------- auto-update ---------------- */
const UPDATE_LABELS = {
  idle: 'Up to date', checking: 'Checking…', available: 'Update available', downloading: 'Downloading…',
  ready: 'Restart to install', error: 'Check failed', unsupported: 'Updates need the installed build',
};

(function updater() {
  const banner = $('#update-banner'), text = $('#update-text'), btn = $('#update-action');
  const bar = $('#update-bar'), fill = $('#update-fill'), status = $('#update-status');
  if (!banner) return;
  let mode = 'idle';
  let version = '';

  const setStatus = (m, extra) => {
    mode = m;
    if (status) { status.textContent = extra || UPDATE_LABELS[m] || ''; status.dataset.state = m; }
  };
  const setProgress = (pct) => {
    if (!bar) return;
    if (pct === null) { bar.hidden = true; fill.style.width = '0%'; return; }
    bar.hidden = false;
    fill.style.width = Math.max(0, Math.min(100, pct)) + '%';
  };
  const open = () => { banner.hidden = false; };
  const close = () => { banner.hidden = true; };

  api.updater.onChecking(() => setStatus('checking'));
  api.updater.onAvailable((info) => {
    version = info.version;
    setStatus('available', `Flower ${version} is available.`);
    text.textContent = `Flower ${version} is available.`;
    btn.textContent = 'Download';
    btn.disabled = false;
    setProgress(null);
    open();
  });
  api.updater.onProgress(({ percent }) => {
    if (mode !== 'downloading') return;
    text.textContent = `Downloading update… ${percent}%`;
    setStatus('downloading', `Downloading update… ${percent}%`);
    setProgress(percent);
  });
  api.updater.onReady((info) => {
    version = info.version || version;
    setStatus('ready');
    text.textContent = `Flower ${version} is ready — restart to finish.`;
    btn.textContent = 'Restart & install';
    btn.disabled = false;
    setProgress(100);
    open();
  });
  api.updater.onNone(() => { setStatus('idle'); if (mode !== 'ready') close(); });
  api.updater.onError(({ message }) => {
    setStatus('error', message);
    text.textContent = message;
    btn.textContent = 'Retry';
    btn.disabled = false;
    setProgress(null);
    open();
    toast(message, 'error', 8000);
  });
  api.updater.onState((s) => { if (s && s.status) setStatus(s.status, s.status === 'error' ? s.error : undefined); });

  btn.addEventListener('click', async () => {
    if (mode === 'ready') {
      btn.disabled = true;
      try { await api.updater.install(); } catch (e) { btn.disabled = false; toast(e.message, 'error'); }
      return;
    }
    mode = 'downloading';
    btn.disabled = true;
    text.textContent = 'Starting the download…';
    setProgress(0);
    setStatus('downloading');
    try {
      await api.updater.download();
    } catch (e) {
      // the error event already replaced the banner text; just make sure it is usable
      mode = 'error';
      btn.textContent = 'Retry';
      btn.disabled = false;
      setProgress(null);
      toast(e.message, 'error', 8000);
    }
  });
  $('#update-dismiss').addEventListener('click', close);
})();

/* Settings → Updates: version, current state and a manual check. */
async function renderUpdates() {
  const input = $('#update-version'), status = $('#update-status'), btn = $('#update-check');
  if (!input || !btn) return;
  input.value = 'Flower ' + ((state.info && state.info.version) || '');
  let snap = null;
  try { snap = await api.updater.state(); } catch { /* updater still booting */ }
  if (snap && snap.status) {
    status.textContent = snap.status === 'error' ? snap.error : UPDATE_LABELS[snap.status] || '';
    status.dataset.state = snap.status;
    btn.disabled = snap.status === 'checking' || snap.status === 'downloading';
  }
  btn.onclick = async () => {
    btn.disabled = true;
    status.textContent = 'Checking…';
    status.dataset.state = 'checking';
    try {
      const r = await api.updater.check();
      if (r && r.status === 'available') toast(`Flower ${r.version} is available — use the banner above.`);
      else if (r && r.status === 'idle') toast('Flower is up to date.');
      else if (r && r.status === 'unsupported') toast('Updates only work in the installed build.', 'error');
    } catch (e) { toast(e.message, 'error'); }
    btn.disabled = false;
  };
}

/* ---------------- boot ---------------- */
async function boot() {
  try {
    const [info, settings, account, modules, perf, vers, pres, sys] = await Promise.all([
      api.app.info(), api.settings.get(), api.account.get(), api.modules.get(), api.modules.performance(), api.versions.get(), api.presets.get(), api.system.get(),
    ]);
    Object.assign(state, { info, settings, account, modules, perf, versions: vers.list, presets: pres.list, system: sys });
    bloom.setTheme(settings.bloomTheme || 'auto');
    $('#build-tag').textContent = 'v' + info.version;
    $('#mc-version').textContent = info.mc;
    $('#mr-version').textContent = info.mc;
    renderAccount();
    renderVersionSelect();
    renderMods();
    renderPresets();
    renderBench();
    renderSettings();
    renderFacts();
    initServer();
    if (!info.flowerBundled) appendLog('[warn] Flower Client mod jar not bundled in this build. See README → Building.');
  } catch (e) {
    toast('Could not load settings: ' + e.message, 'error');
  }
}

/* intro: seed → bloom in the centre → glide to its spot as the UI fades in */
bloom.anchor = bloom.anchorFrom = bloom.anchorTo = { x: 0.5, y: 0.4, size: 0.25 };
let revealed = false;
function reveal() {
  if (revealed) return;
  revealed = true;
  placeFlower(state.page, 1900);
  setTimeout(() => document.body.classList.remove('intro'), 500);
}
bloom.onBloomed = reveal;
setTimeout(() => bloom.bloom(), 1100);
setTimeout(reveal, 8500); // safety net
document.addEventListener('keydown', (e) => { if (e.key === 'Escape' || e.key === 'Enter') reveal(); });


boot();
$('#settings').addEventListener('submit', (e) => e.preventDefault());
