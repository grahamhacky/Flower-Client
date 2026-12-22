/* Everything alive behind the glass: the village lights, chimney smoke, falling snow that moves out of the way
   of the mouse, a sleigh now and then, the string of lights, and the snow lying on each pane. */
(function () {
  const $ = (id) => document.getElementById(id), snow = $('snow'), wire = $('lights'), scene = $('scene'), g = snow.getContext('2d'), l = wire.getContext('2d');
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let W = 0, H = 0, page = 'play', paused = false, flakes = [], bulbs = [], bits = [], smoke = [], shoot = null, sleigh = null, storm = 0, stormTo = 0;
  const mouse = { x: -999, y: -999, vx: 0, vy: 0 }, view = { x: 0, y: 0, tx: 0, ty: 0 };
  // where the chimneys are in the render, as a share of its width and height, with how big their smoke should be
  const CHIMNEYS = [[0.3637, 0.5145, 1.12], [0.2163, 0.5210, 1], [0.5137, 0.5405, 0.94], [0.9096, 0.5040, 0.98]];

  const make = (w, h, fn) => { const c = document.createElement('canvas'); c.width = w; c.height = h; fn(c.getContext('2d')); return c; };
  const soft = (rgb, size, mid) => make(size, size, (x) => { const r = x.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2); r.addColorStop(0, `rgba(${rgb},1)`); r.addColorStop(mid, `rgba(${rgb},.55)`); r.addColorStop(1, `rgba(${rgb},0)`); x.fillStyle = r; x.fillRect(0, 0, size, size); });
  const FLAKE = soft('255,255,255', 32, 0.45), PUFF = soft('196,208,240', 64, 0.4), GLOW = { red: soft('255,70,70', 64, 0.3), gold: soft('255,200,115', 64, 0.3) };
  const pix = (rows, col, s) => make(rows[0].length * s, rows.length * s, (x) => rows.forEach((r, j) => [...r].forEach((c, i) => { if (col[c]) { x.fillStyle = col[c]; x.fillRect(i * s, j * s, s, s); } })));
  const DEER = ['.........#.#..', '..........##..', '..........###.', '.#......#####n', '.########.##..', '.#########....', '..########....', '..#.#..#.#....', '.#...##...#...'];
  const SLED = ['....w..........', '...rrr.....#...', '...fff....g#...', 'g..rrrr..g##...', '#g.rrrrrg###...', '.##########....', '..#########....', '..#..#...#..#..', '.gggggggggggg..'];
  const COL = { '#': '#0a1029', n: '#ff4b4b', r: '#b3192c', w: '#fff', f: '#e8c2a6', g: '#d8a94a' }, deer = pix(DEER, COL, 3), sled = pix(SLED, COL, 3);

  const fit = (c, x) => { const d = Math.min(2, devicePixelRatio || 1); c.width = W * d; c.height = H * d; x.setTransform(d, 0, 0, d, 0, 0); };
  const cover = (u, v) => { const k = Math.max(W / 16, H / 9) * 1.03, w = 16 * k, h = 9 * k; return [(W - w) / 2 + u * w + view.x, (H - h) / 2 + v * h + view.y, k / 80]; };
  function size() {
    W = innerWidth; H = innerHeight; fit(snow, g); fit(wire, l);
    flakes = Array.from({ length: Math.round(W / 7) }, () => { const z = Math.random(); return { x: Math.random() * W, y: Math.random() * H, r: 1.3 + z * z * 4.6, v: 16 + z * 42, s: Math.random() * 9, a: 0.3 + z * 0.6, z, vx: 0, vy: 0 }; });
    bulbs = []; for (let s = 0; s < 5; s++) for (let i = 0; i < 9; i++) bulbs.push({ s, t: (i + 0.5) / 9, p: Math.random() * 6.3, red: (s * 9 + i) % 3 === 1 });
    draw(0, performance.now()); caps();
  }

  function draw(dt, t) {
    g.clearRect(0, 0, W, H);
    storm += (stormTo - storm) * Math.min(1, dt * 1.6);
    view.x += (view.tx - view.x) * Math.min(1, dt * 3.2); view.y += (view.ty - view.y) * Math.min(1, dt * 3.2);
    scene.style.transform = `translate3d(${view.x.toFixed(2)}px,${view.y.toFixed(2)}px,0) scale(1.03)`;

    // smoke from the four chimneys
    if (dt) for (const c of CHIMNEYS) if (Math.random() < dt * 2.6) smoke.push({ c, age: 0, life: 5 + Math.random() * 3, s: Math.random() * 9, k: 0.8 + Math.random() * 0.5 });
    smoke = smoke.filter((p) => (p.age += dt) < p.life);
    for (const p of smoke) {
      const [x, y, k] = cover(p.c[0], p.c[1]), q = p.age / p.life, r = (10 + q * 34) * p.k * p.c[2] * k;
      g.globalAlpha = 0.5 * Math.min(1, q * 9) * Math.pow(1 - q, 1.4); g.drawImage(PUFF, x + (q * q * 46 + Math.sin(t / 900 + p.s) * 4 * q) * k - r, y - q * 92 * k - r, r * 2, r * 2);
    }

    // a shooting star, and the sleigh crossing in front of the moon
    if (!shoot && dt && Math.random() < dt / 16) shoot = { x: W * (0.1 + Math.random() * 0.5), y: H * (0.05 + Math.random() * 0.16), a: 0 };
    if (shoot) {
      shoot.a += dt / 0.7; const q = shoot.a; if (q >= 1) shoot = null; else {
        const x = shoot.x + q * 240, y = shoot.y + q * 74, n = g.createLinearGradient(x, y, x - 110, y - 34); n.addColorStop(0, `rgba(255,255,255,${0.95 * Math.sin(q * 3.14)})`); n.addColorStop(1, 'rgba(255,255,255,0)');
        g.globalAlpha = 1; g.strokeStyle = n; g.lineWidth = 2; g.beginPath(); g.moveTo(x, y); g.lineTo(x - 110, y - 34); g.stroke();
      }
    }
    if (!sleigh && dt && page === 'play' && t > next) sleigh = { q: 0 };
    if (sleigh) {
      sleigh.q += dt / 17; if (sleigh.q >= 1) { sleigh = null; next = t + 50000 + Math.random() * 40000; } else {
        const q = sleigh.q, at = (o) => [q * (W + 420) - 200 - o, H * 0.30 - Math.sin(q * 3.1) * H * 0.12 + Math.sin((q * 34) - o / 60) * 5];
        g.globalAlpha = 0.95; g.imageSmoothingEnabled = false;
        const [sx, sy] = at(150), k = 0.72; g.strokeStyle = 'rgba(216,169,74,.8)'; g.lineWidth = 1; g.beginPath(); g.moveTo(sx + 30, sy + 10);
        for (const o of [90, 45, 0]) { const [x, y] = at(o); g.lineTo(x + 12, y + 11); } g.stroke();
        for (const o of [90, 45, 0]) { const [x, y] = at(o); g.drawImage(deer, x, y, deer.width * k, deer.height * k); }
        g.drawImage(sled, sx, sy, sled.width * k, sled.height * k); g.imageSmoothingEnabled = true;
        const [nx, ny] = at(0); g.globalAlpha = 0.8; g.drawImage(GLOW.red, nx + 28 - 9, ny + 7 - 9, 18, 18);
        if (Math.random() < dt * 40) bits.push({ x: sx, y: sy + 14, vx: -20 - Math.random() * 20, vy: 6 + Math.random() * 16, g: 6, r: 2 + Math.random() * 2, age: 0, life: 1.4, gold: true });
      }
    }

    // snow: heavier flakes are nearer, move faster and shift more with the mouse
    const wind = Math.sin(t / 7000) * 12 + Math.sin(t / 2300) * 5 + storm * 190;
    mouse.vx *= 0.9; mouse.vy *= 0.9;
    for (const f of flakes) {
      const dx = f.x - mouse.x, dy = f.y - mouse.y, d2 = dx * dx + dy * dy;
      if (d2 < 9000) { const k = (1 - d2 / 9000) * dt * 9; f.vx += mouse.vx * k + dx * k * 0.5; f.vy += mouse.vy * k * 0.7; }
      f.vx *= 1 - Math.min(1, dt * 1.8); f.vy *= 1 - Math.min(1, dt * 1.8);
      f.x += (f.vx + wind * (0.35 + f.z) + Math.sin(t / 1500 + f.s) * 9) * dt; f.y += (f.v * (1 + storm * 2.4) + f.vy) * dt;
      if (f.y > H + 8) { f.y = -8; f.x = Math.random() * (W + 80) - 40; } if (f.x > W + 12) f.x = -10; else if (f.x < -12) f.x = W + 10;
      g.globalAlpha = f.a; g.drawImage(FLAKE, f.x + view.x * f.z * 1.6 - f.r, f.y - f.r, f.r * 2, f.r * 2);
    }
    // loose snow knocked off the buttons
    bits = bits.filter((b) => (b.age += dt) < b.life);
    l.clearRect(0, 0, W, H);
    for (const b of bits) { b.vy += b.g * dt; b.x += b.vx * dt; b.y += b.vy * dt; const c = b.gold ? g : l; c.globalAlpha = 1 - b.age / b.life; c.drawImage(b.gold ? GLOW.gold : FLAKE, b.x - b.r, b.y - b.r, b.r * 2, b.r * 2); }
    l.globalAlpha = g.globalAlpha = 1;
    if (page === 'play') lights(t);
  }
  let next = performance.now() + 9000;

  function lights(t) {
    const n = 5, x0 = 46, w = (W - 92) / n, sag = (s) => 24 + Math.sin(t / 1700 + s * 1.3) * 1.8 + storm * 5 * Math.sin(t / 260 + s), lean = (s) => Math.sin(t / 2100 + s) * 2.4;
    l.strokeStyle = '#0b1a1a'; l.lineWidth = 2; l.beginPath();
    for (let s = 0; s < n; s++) for (let i = 0; i <= 18; i++) { const q = i / 18, k = Math.sin(q * Math.PI), x = x0 + (s + q) * w + lean(s) * k, y = 74 + k * sag(s); if (i || s) l.lineTo(x, y); else l.moveTo(x, y); }
    l.stroke();
    const since = t - born;
    bulbs.forEach((b, i) => {
      const q = Math.sin(b.t * Math.PI), x = x0 + (b.s + b.t) * w + lean(b.s) * q, y = 76 + q * sag(b.s), lit = Math.max(0, Math.min(1, (since - 900 - i * 22) / 160)), k = lit * (0.6 + 0.4 * Math.sin(t / 800 + b.p));
      l.globalAlpha = 0.62 * k; l.drawImage(b.red ? GLOW.red : GLOW.gold, x - 27, y - 20, 54, 54); l.globalAlpha = 1;
      l.save(); l.translate(x, y); l.rotate(Math.sin(t / 1300 + b.p) * 0.13);
      l.fillStyle = '#0b1a1a'; l.fillRect(-2.5, -2, 5, 4);
      l.fillStyle = b.red ? `rgb(${95 + 160 * k},${24 + 54 * k},${30 + 45 * k})` : `rgb(${110 + 145 * k},${84 + 148 * k},${50 + 125 * k})`; l.beginPath(); l.ellipse(0, 7, 4, 6, 0, 0, 7); l.fill();
      l.fillStyle = `rgba(255,255,255,${0.25 + 0.4 * k})`; l.beginPath(); l.ellipse(-1.3, 5, 1, 2, 0.3, 0, 7); l.fill(); l.restore();
    });
  }
  const born = performance.now();

  /** Snow lying along the top edge of a pane, a little different on each. */
  function cap(el, seed, inset, deep) {
    let c = el.querySelector(':scope > .cap'); const w = el.offsetWidth - inset * 2; if (w <= 0) return;
    if (!c) { c = document.createElement('canvas'); c.className = 'cap'; el.appendChild(c); }
    if (c.dataset.w === String(w)) return; c.dataset.w = w;
    const d = devicePixelRatio || 1, h = 40, base = 15; c.width = w * d; c.height = h * d; Object.assign(c.style, { left: inset + 'px', top: -base + 'px', width: w + 'px', height: h + 'px' });
    const x = c.getContext('2d'); x.scale(d, d);
    const wave = (i, k) => 0.5 + 0.22 * Math.sin(i / 61 + seed * k) + 0.16 * Math.sin(i / 23 + seed * 2.3 * k) + 0.1 * Math.sin(i / 9.7 + seed * 5 * k), end = (i) => Math.min(1, Math.sqrt(Math.max(0, Math.min(i, w - i)) / 26));
    const top = (i) => base + 2 - deep * wave(i, 1) * end(i), low = (i) => base + 2 + deep * 0.85 * wave(i, 1.7) * end(i);
    // icicles first, so they hang from under the snow
    for (let i = 24 + (seed * 13) % 40; i < w - 24; i += 38 + ((i * 7 + seed * 31) % 74)) {
      const y = low(i) - 2, L = 6 + ((i * 13 + seed * 17) % 10), r = 1.6 + ((i * 3) % 10) / 9, n = x.createLinearGradient(0, y, 0, y + L); n.addColorStop(0, 'rgba(226,238,255,.95)'); n.addColorStop(1, 'rgba(170,200,255,.35)');
      x.fillStyle = n; x.beginPath(); x.moveTo(i - r, y); x.quadraticCurveTo(i - r * 0.4, y + L * 0.6, i, y + L); x.quadraticCurveTo(i + r * 0.4, y + L * 0.6, i + r, y); x.fill();
    }
    x.beginPath(); x.moveTo(0, base + 2); for (let i = 0; i <= w; i += 2) x.lineTo(i, top(i)); for (let i = w; i >= 0; i -= 2) x.lineTo(i, low(i)); x.closePath();
    const f = x.createLinearGradient(0, base - deep * 0.7, 0, base + deep * 0.8); f.addColorStop(0, '#fff'); f.addColorStop(0.55, '#eef4ff'); f.addColorStop(1, '#b9c9ee');
    x.shadowColor = 'rgba(4,8,40,.4)'; x.shadowBlur = 5; x.shadowOffsetY = 2; x.fillStyle = f; x.fill(); x.shadowColor = 'transparent';
    for (let i = 14; i < w - 14; i += 17) { x.fillStyle = `rgba(255,255,255,${0.5 + ((i * 7) % 10) / 20})`; x.fillRect(i + ((i * 11) % 9), top(i) + 2 + ((i * 5) % 6), 1.4, 1.4); }
  }
  function caps() {
    if (page === 'play') { cap($('dock'), 3, 20, 15); cap($('go'), 8, 8, 13); } else cap($(page), page.length * 1.7, 18, 15);
  }

  /** Knocks the snow off something: a burst along its top edge, and the snow on it settles again. */
  function puff(el, n = 26) {
    if (still || paused || !el) return;
    const r = el.getBoundingClientRect();
    for (let i = 0; i < n; i++) bits.push({ x: r.left + Math.random() * r.width, y: r.top + 2, vx: (Math.random() - 0.5) * 150, vy: -40 - Math.random() * 120, g: 420, r: 1.6 + Math.random() * 3.6, age: 0, life: 0.7 + Math.random() * 0.5 });
    const c = el.querySelector(':scope > .cap'); if (c) c.animate([{ transform: 'none', opacity: 1 }, { transform: 'translateY(9px)', opacity: 0, offset: 0.16 }, { transform: 'translateY(-5px)', opacity: 0, offset: 0.55 }, { transform: 'none', opacity: 1 }], { duration: 1700, easing: 'ease-out' });
  }

  addEventListener('pointermove', (e) => { mouse.vx = Math.max(-60, Math.min(60, mouse.vx + (e.clientX - mouse.x) * 0.5)); mouse.vy = Math.max(-60, Math.min(60, mouse.vy + (e.clientY - mouse.y) * 0.5)); if (mouse.x < -900) mouse.vx = mouse.vy = 0; mouse.x = e.clientX; mouse.y = e.clientY; if (!still) { view.tx = (0.5 - e.clientX / W) * 20; view.ty = (0.5 - e.clientY / H) * 10; } });
  document.addEventListener('pointerleave', () => { mouse.x = mouse.y = -999; view.tx = view.ty = 0; });
  let before = 0, cost = 0;
  function loop(t) { requestAnimationFrame(loop); if (paused || still || document.hidden) { before = t; return; } const dt = Math.min(0.05, (t - before) / 1000), a = performance.now(); before = t; draw(dt, t); cost += (performance.now() - a - cost) * 0.05; }
  addEventListener('resize', size);
  window.Art = {
    page(p) { page = p; draw(0, performance.now()); caps(); }, puff, storm(v) { stormTo = v ? 1 : 0; },
    pause(p) { paused = p; document.body.classList.toggle('still', !!p); }, get cost() { return cost; }, sleigh() { next = 0; },
  };
  size(); requestAnimationFrame(loop);
})();
