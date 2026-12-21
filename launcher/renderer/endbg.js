/* The End at night, as animated pixel art: obsidian pillars with end crystals beaming, floating
   end-stone islands with chorus plants, portal particles drifting up and the dragon circling. */
(function () {
  const hash = (x, y) => { const s = Math.sin(x * 127.1 + y * 311.7) * 43758.5453; return s - Math.floor(s); };
  const n1 = (x, s) => { const i = Math.floor(x), f = x - i, u = f * f * (3 - 2 * f); return hash(i, s) * (1 - u) + hash(i + 1, s) * u; };
  const fbm = (x, s) => n1(x, s) * 0.6 + n1(x * 2.1, s + 7) * 0.28 + n1(x * 4.3, s + 13) * 0.12;
  function island(g, cx, cy, w, seed, t, far) {
    const bob = Math.round(Math.sin(t * 0.0006 + seed) * (far ? 1 : 2));
    cy += bob;
    for (let x = -w; x <= w; x += 2) {
      const k = Math.abs(x) / w, top = Math.round((fbm((x + seed * 9) / 7, seed) * 3) / 1) - 2;
      const depth = Math.round((1 - k * k) * w * 0.55 + fbm(x / 5, seed + 3) * 5);
      if (depth <= 0) continue;
      for (let y = 0; y < depth; y += 2) {
        const sh = y / depth;
        g.fillStyle = far ? `rgb(${Math.round(120 - sh * 50)},${Math.round(110 - sh * 50)},${Math.round(130 - sh * 30)})`
          : y < 2 ? '#f0ecbe' : sh < 0.4 ? '#dcd59a' : sh < 0.75 ? '#b9b07a' : '#7d6f8a';
        g.fillRect(cx + x, cy + top + y, 2, 2);
      }
    }
    return cy - 2;
  }
  function chorus(g, x, y, h, seed, t) {
    let cx = x, cy = y;
    for (let i = 0; i < h; i++) {
      g.fillStyle = i % 2 ? '#8a5fa8' : '#6f4790';
      g.fillRect(cx, cy - i * 2, 2, 2);
      if (hash(i, seed) > 0.72) {
        const dir = hash(i, seed + 1) > 0.5 ? 1 : -1, len = 2 + Math.floor(hash(i, seed + 2) * 3);
        for (let j = 1; j <= len; j++) { g.fillStyle = '#7b52a0'; g.fillRect(cx + dir * j * 2, cy - i * 2, 2, 2); }
        const pulse = 0.6 + 0.4 * Math.sin(t * 0.003 + i + seed);
        g.fillStyle = `rgba(232,200,255,${pulse})`; g.fillRect(cx + dir * (len + 1) * 2, cy - i * 2 - 2, 3, 3);
      }
    }
    g.fillStyle = '#efd6ff'; g.fillRect(cx - 1, cy - h * 2 - 1, 4, 3);
  }
  function draw(c, t) {
    const W = 320, H = Math.max(120, Math.round((c.clientHeight / Math.max(1, c.clientWidth)) * 320)) || 200;
    if (c.width !== W || c.height !== H) { c.width = W; c.height = H; }
    const g = c.getContext('2d');
    const sky = g.createLinearGradient(0, 0, 0, H);
    sky.addColorStop(0, '#05030b'); sky.addColorStop(0.55, '#140a26'); sky.addColorStop(1, '#2a1244');
    g.fillStyle = sky; g.fillRect(0, 0, W, H);
    // end sky noise: faint purple specks
    for (let i = 0; i < 160; i++) {
      const x = Math.floor(hash(i, 1) * W), y = Math.floor(hash(i, 2) * H * 0.85);
      const tw = 0.4 + 0.6 * Math.abs(Math.sin(t * 0.0012 * (0.5 + hash(i, 3)) + i));
      g.fillStyle = hash(i, 4) > 0.85 ? `rgba(255,240,255,${tw})` : `rgba(180,130,255,${tw * 0.45})`;
      g.fillRect(x, y, 1, 1);
    }
    // far islands
    island(g, Math.round(W * 0.12), Math.round(H * 0.42), 22, 4, t, true);
    island(g, Math.round(W * 0.9), Math.round(H * 0.33), 16, 8, t, true);
    // the dragon, circling slowly
    const dp = (t * 0.00004) % 1, dx = Math.round(-40 + dp * (W + 80)), dy = Math.round(H * 0.18 + Math.sin(dp * 9) * 8);
    const flap = Math.sin(t * 0.008) > 0;
    g.fillStyle = '#0a0612';
    g.fillRect(dx, dy, 18, 3); g.fillRect(dx + 16, dy - 1, 6, 4); g.fillRect(dx - 6, dy + 1, 7, 1);
    if (flap) { g.fillRect(dx + 4, dy - 5, 8, 5); g.fillRect(dx + 2, dy - 8, 6, 3); } else { g.fillRect(dx + 4, dy + 3, 8, 4); g.fillRect(dx + 2, dy + 6, 6, 2); }
    g.fillStyle = '#c66bff'; g.fillRect(dx + 20, dy, 1, 1);
    // main island
    const base = Math.round(H * 0.78);
    const top = island(g, Math.round(W * 0.5), base, Math.round(W * 0.36), 1, t, false);
    // pillars + crystals
    const P = [[0.24, 0.42], [0.35, 0.58], [0.47, 0.36], [0.6, 0.66], [0.72, 0.48], [0.83, 0.4]];
    const tips = [];
    P.forEach(([px, ph], i) => {
      const x = Math.round(W * px), h = Math.round(H * ph * 0.62), y0 = top - h, w = 10;
      for (let y = 0; y < h; y += 2) for (let xx = 0; xx < w; xx += 2) {
        const nz = hash(x + xx, y + i * 7);
        g.fillStyle = xx === 0 ? '#2e2340' : xx >= w - 2 ? '#07050c' : nz > 0.86 ? '#3a2b52' : nz > 0.5 ? '#150f20' : '#100b19';
        g.fillRect(x + xx, y0 + y, 2, 2);
      }
      g.fillStyle = '#4b3b30'; g.fillRect(x + 2, y0 - 2, 6, 2); // bedrock cap
      const cy = y0 - 9 + Math.round(Math.sin(t * 0.004 + i) * 1.5), cx = x + 5;
      const glow = g.createRadialGradient(cx, cy, 0, cx, cy, 10);
      glow.addColorStop(0, 'rgba(255,140,230,.55)'); glow.addColorStop(1, 'rgba(255,140,230,0)');
      g.fillStyle = glow; g.fillRect(cx - 10, cy - 10, 20, 20);
      const spin = Math.floor(t / 180 + i) % 2;
      g.fillStyle = spin ? '#ffb3f0' : '#e07fff'; g.fillRect(cx - 3, cy - 3, 6, 6);
      g.fillStyle = spin ? '#9a4dff' : '#ff9ce9'; g.fillRect(cx - 2, cy - 2, 4, 4);
      g.fillStyle = '#fff'; g.fillRect(cx - 1, cy - 1, 2, 2);
      tips.push([cx, cy]);
    });
    // beams to a point above the island, pulsing
    const fx = Math.round(W * 0.53), fy = Math.round(H * 0.1);
    g.globalCompositeOperation = 'lighter';
    tips.forEach(([x, y], i) => {
      const pulse = 0.35 + 0.25 * Math.sin(t * 0.006 + i * 1.7);
      g.strokeStyle = `rgba(255,150,240,${pulse * 0.5})`; g.lineWidth = 3; g.beginPath(); g.moveTo(x, y); g.lineTo(fx, fy); g.stroke();
      g.strokeStyle = `rgba(255,230,255,${pulse})`; g.lineWidth = 1; g.beginPath(); g.moveTo(x, y); g.lineTo(fx, fy); g.stroke();
    });
    const fg = g.createRadialGradient(fx, fy, 0, fx, fy, 16);
    fg.addColorStop(0, 'rgba(255,220,255,.8)'); fg.addColorStop(1, 'rgba(255,120,230,0)');
    g.fillStyle = fg; g.fillRect(fx - 16, fy - 16, 32, 32);
    g.globalCompositeOperation = 'source-over';
    // chorus plants on the island
    [[0.18, 9], [0.3, 13], [0.66, 11], [0.78, 15], [0.9, 8]].forEach(([px, h], i) => chorus(g, Math.round(W * px), top + 1, h, i * 5 + 2, t));
    // portal particles rising
    for (let i = 0; i < 70; i++) {
      const sp = 0.004 + hash(i, 21) * 0.006, life = ((t * sp * 0.1 + hash(i, 22) * 100) % 100) / 100;
      const x = Math.floor(hash(i, 23) * W + Math.sin(life * 6 + i) * 3), y = Math.floor(H - life * H * 0.9);
      g.fillStyle = `rgba(${hash(i, 24) > 0.5 ? '200,120,255' : '255,140,230'},${(1 - life) * 0.9})`;
      g.fillRect(x, y, hash(i, 25) > 0.7 ? 2 : 1, hash(i, 25) > 0.7 ? 2 : 1);
    }
  }
  const live = new Set(); let lastT = -1e9;
  function loop(t) { if (t - lastT >= 100) { lastT = t; live.forEach((c) => draw(c, t)); } requestAnimationFrame(loop); }
  let started = false;
  window.EndBG = { mount(c) { live.add(c); if (!started) { started = true; requestAnimationFrame(loop); } }, still(c, t = 5000) { draw(c, t); } };
})();
