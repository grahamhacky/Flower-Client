/* The weather: falling snow, a string of lights under the top bar, and snow settled on the glass. */
(function () {
  const snow = document.getElementById('snow'), wire = document.getElementById('lights'), g = snow.getContext('2d'), l = wire.getContext('2d');
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let W = 0, H = 0, page = 'play', paused = false, flakes = [], bulbs = [];
  const fit = (c, x) => { const d = devicePixelRatio || 1; c.width = W * d; c.height = H * d; x.setTransform(d, 0, 0, d, 0, 0); };
  function size() {
    W = innerWidth; H = innerHeight; fit(snow, g); fit(wire, l);
    flakes = Array.from({ length: Math.round(W / 9) }, () => { const z = Math.random(); return { x: Math.random() * W, y: Math.random() * H, r: 0.8 + z * z * 2.6, v: 14 + z * 34, s: Math.random() * 9, a: 0.35 + z * 0.55 }; });
    // the string hangs in four swags from the bottom of the top bar
    bulbs = []; const n = 5, x0 = 46, w = (W - 92) / n;
    for (let s = 0; s < n; s++) for (let i = 0; i < 9; i++) { const t = (i + 0.5) / 9; bulbs.push({ x: x0 + (s + t) * w, y: 77 + Math.sin(t * Math.PI) * 24, p: Math.random() * 6.3, red: (s * 9 + i) % 3 === 1 }); }
    draw(0, 0); caps();
  }
  function draw(dt, t) {
    g.clearRect(0, 0, W, H); g.fillStyle = '#fff';
    for (const f of flakes) { f.y += f.v * dt; if (f.y > H + 5) { f.y = -5; f.x = Math.random() * W; } g.globalAlpha = f.a; g.beginPath(); g.arc(f.x + Math.sin(t / 1900 + f.s) * 12, f.y, f.r, 0, 7); g.fill(); }
    g.globalAlpha = 1; l.clearRect(0, 0, W, H);
    if (page !== 'play') return;
    const n = 5, x0 = 46, w = (W - 92) / n;
    l.strokeStyle = '#0b1a1a'; l.lineWidth = 2; l.beginPath();
    for (let s = 0; s < n; s++) for (let i = 0; i <= 20; i++) { const q = i / 20, x = x0 + (s + q) * w, y = 74 + Math.sin(q * Math.PI) * 24; if (i || s) l.lineTo(x, y); else l.moveTo(x, y); }
    l.stroke();
    for (const b of bulbs) {
      const k = 0.62 + 0.38 * Math.sin(t / 900 + b.p), c = b.red ? '255,70,70' : '255,205,120', r = l.createRadialGradient(b.x, b.y + 6, 0, b.x, b.y + 6, 24);
      r.addColorStop(0, `rgba(${c},${0.55 * k})`); r.addColorStop(1, `rgba(${c},0)`); l.fillStyle = r; l.fillRect(b.x - 24, b.y - 18, 48, 48);
      l.fillStyle = '#0b1a1a'; l.fillRect(b.x - 2.5, b.y - 2, 5, 4);
      l.fillStyle = b.red ? `rgb(${190 + 65 * k},${40 + 40 * k},${45 + 30 * k})` : `rgb(255,${190 + 45 * k},${90 + 90 * k})`; l.beginPath(); l.ellipse(b.x, b.y + 7, 4, 6, 0, 0, 7); l.fill();
    }
  }
  /** Snow lying along the top edge of a pane, a little different on each. */
  function cap(el, seed, inset, deep) {
    let c = el.querySelector(':scope > .cap'); const w = el.offsetWidth - inset * 2; if (w <= 0) return;
    if (!c) { c = document.createElement('canvas'); c.className = 'cap'; el.appendChild(c); }
    const d = devicePixelRatio || 1, h = 34, base = 15; c.width = w * d; c.height = h * d; Object.assign(c.style, { left: inset + 'px', top: -base + 'px', width: w + 'px', height: h + 'px' });
    const x = c.getContext('2d'); x.scale(d, d);
    const wave = (i, k) => 0.5 + 0.22 * Math.sin(i / 61 + seed * k) + 0.16 * Math.sin(i / 23 + seed * 2.3 * k) + 0.1 * Math.sin(i / 9.7 + seed * 5 * k), end = (i) => Math.min(1, Math.sqrt(Math.max(0, Math.min(i, w - i)) / 26));
    const top = (i) => base + 2 - deep * wave(i, 1) * end(i), low = (i) => base + 2 + deep * 0.85 * wave(i, 1.7) * end(i);
    x.beginPath(); x.moveTo(0, base + 2); for (let i = 0; i <= w; i += 2) x.lineTo(i, top(i)); for (let i = w; i >= 0; i -= 2) x.lineTo(i, low(i)); x.closePath();
    const f = x.createLinearGradient(0, base - deep * 0.7, 0, base + deep * 0.8); f.addColorStop(0, '#ffffff'); f.addColorStop(0.55, '#eef4ff'); f.addColorStop(1, '#b9c9ee');
    x.shadowColor = 'rgba(4,8,40,.4)'; x.shadowBlur = 5; x.shadowOffsetY = 2; x.fillStyle = f; x.fill();
  }
  function caps() {
    if (page === 'play') { cap(document.getElementById('dock'), 3, 20, 15); cap(document.getElementById('go'), 8, 8, 13); } else cap(document.getElementById(page), page.length * 1.7, 18, 15);
  }
  let before = 0;
  function loop(t) { if (!paused && !still && !document.hidden && t - before > 30) { const dt = Math.min(0.1, (t - before) / 1000); before = t; draw(dt, t); } requestAnimationFrame(loop); }
  addEventListener('resize', size);
  window.Art = { page(p) { page = p; draw(0, before); caps(); }, pause(p) { paused = p; } };
  size(); requestAnimationFrame(loop);
})();
