'use strict';
/* CI (Windows): drives the installed launcher over the DevTools port and fails the release if a page is broken. */
const fs = require('fs'), sleep = (ms) => new Promise((r) => setTimeout(r, ms));
(async () => {
  let t;
  for (let i = 0; i < 60 && !t; i++) { try { t = (await (await fetch('http://127.0.0.1:9333/json')).json()).find((x) => x.type === 'page'); } catch { /* starting */ } if (!t) await sleep(1000); }
  if (!t) throw new Error('the launcher window never opened');
  const ws = new WebSocket(t.webSocketDebuggerUrl); await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
  let id = 0; const wait = {}, errors = [];
  ws.onmessage = (m) => { const d = JSON.parse(m.data); if (wait[d.id]) wait[d.id](d.result); if (d.method === 'Runtime.exceptionThrown') errors.push(d.params.exceptionDetails.exception?.description || d.params.exceptionDetails.text); if (d.method === 'Log.entryAdded' && d.params.entry.level === 'error') console.log('[smoke] log', d.params.entry.text, d.params.entry.url || ''); };
  const send = (method, params = {}) => new Promise((r) => { wait[++id] = r; ws.send(JSON.stringify({ id, method, params })); });
  const ev = async (e) => (await send('Runtime.evaluate', { expression: e, awaitPromise: true, returnByValue: true })).result?.value;
  const shot = async (n) => { const r = await send('Page.captureScreenshot'); fs.writeFileSync(`smoke/${n}.png`, Buffer.from(r.data, 'base64')); };
  fs.mkdirSync('smoke', { recursive: true });
  await send('Runtime.enable'); await send('Log.enable'); await sleep(8000);
  let fails = 0; const ok = (n, c) => { if (!c) fails++; console.log(`[smoke] ${c ? 'PASS' : 'FAIL'} ${n}`); };
  await shot('0-first');
await shot('0-welcome'); await ev("1"); await sleep(600); await ev("document.querySelector('#w-auto').click()"); await sleep(9000); await shot('0-ready'); ok('PC check: ' + await ev("document.querySelector('#w-result').textContent"), await ev("document.querySelector('#w-result').textContent.includes('fits your PC')")); await ev("document.querySelector('#welcome-go').click()"); await sleep(600);
  ok('font loaded', await ev("document.fonts.ready.then(()=>[...document.fonts].some(f=>f.status==='loaded'))"));
  for (const p of ['play', 'discover', 'profiles', 'gallery', 'wardrobe', 'server', 'settings']) {
    await ev(`go('${p}')`); await sleep(p === 'discover' ? 6000 : 2500);
    await shot(p.toLowerCase());
    const txt = await ev("[...document.querySelectorAll('main section, main > div, .page')].filter(e=>e.offsetParent||e.offsetHeight).map(e=>e.innerText).join(' ').replace(/\\s+/g,' ').slice(0,160)");
    ok(`${p}: ${txt}`, txt && txt.length > 20);
  }
  const n = await ev("document.querySelectorAll('#mr-list .card').length"); ok(`Discover listed ${n} mods from Modrinth`, n > 5);
  const G = require('path').join(process.env.APPDATA || '', '.flowerclient', 'instances', '1.21.11'), opt = () => { try { return /^resourcePacks:.*$/m.exec(fs.readFileSync(G + '/options.txt', 'utf8'))[0]; } catch (e) { return String(e.message); } };
  ok('Nocturne is installed and on: ' + opt(), fs.existsSync(G + '/resourcepacks/Nocturne_PvP_v9.1.zip') && opt().includes('Nocturne_PvP_v9.1.zip'));
  await ev("go('profiles')"); await sleep(800); await ev("document.querySelector('[data-noc]').click()"); await sleep(800); ok('its switch turns it off: ' + opt(), !opt().includes('Nocturne')); await ev("document.querySelector('[data-noc]').click()"); await sleep(800); ok('and on', opt().includes('Nocturne')); await shot('nocturne');
  ok('no script errors ' + errors.join(' | '), !errors.length);
  console.log('[smoke] DONE fails=' + fails); process.exit(fails ? 1 : 0);
})().catch((e) => { console.log('[smoke] FAIL', e.stack || e); process.exit(1); });
