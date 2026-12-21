/* Flower 2.0 menu backgrounds: animated pixel landscapes rendered at 1/4 resolution and
   scaled up crisp, so they read as Minecraft blocks. Three themes:
   aurora (default), lagoon (golden hour), bloom (cherry dusk).
   FlowerBG.mount(canvas, theme) animates; FlowerBG.still(canvas, theme, t) draws one frame. */
(function () {
  const hash = (x, y) => { const s = Math.sin(x * 127.1 + y * 311.7) * 43758.5453; return s - Math.floor(s); };
  const n1 = (x, seed) => { const i = Math.floor(x), f = x - i, u = f * f * (3 - 2 * f); return hash(i, seed) * (1 - u) + hash(i + 1, seed) * u; };
  const fbm = (x, seed) => n1(x, seed) * 0.6 + n1(x * 2.1, seed + 7) * 0.28 + n1(x * 4.3, seed + 13) * 0.12;
  const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
  const rgb = (c) => `rgb(${c[0]},${c[1]},${c[2]})`;
  const hex = (h) => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
  const grad = (stops, t) => { for (let i = 1; i < stops.length; i++) if (t <= stops[i][0]) { const [a, ca] = stops[i - 1], [b, cb] = stops[i]; return mix(ca, cb, (t - a) / (b - a)); } return stops[stops.length - 1][1]; };

  function sky(g, W, H, stops, horizon) {
    for (let y = 0; y < horizon; y++) { g.fillStyle = rgb(grad(stops, y / horizon)); g.fillRect(0, y, W, 1); }
  }
  function stars(g, W, H, t, lim, alpha = 1) {
    for (let i = 0; i < 90; i++) {
      const x = Math.floor(hash(i, 1) * W), y = Math.floor(hash(i, 2) * lim);
      const tw = 0.5 + 0.5 * Math.sin(t * 0.0016 * (0.6 + hash(i, 3)) + i);
      g.fillStyle = `rgba(255,255,255,${(0.25 + tw * 0.75) * alpha * (hash(i, 4) > 0.8 ? 1 : 0.55)})`;
      g.fillRect(x, y, 1, 1);
    }
  }
  // a blocky ridge: heights stepped in 2px columns
  function ridge(g, W, base, amp, scale, seed, col, snow, off = 0, step = 2) {
    const tops = [];
    for (let x = 0; x < W; x += step) {
      const h = Math.round((fbm((x + off) / scale, seed) * amp) / 2) * 2;
      const top = base - h;
      tops.push(top);
      g.fillStyle = rgb(col); g.fillRect(x, top, step, 400);
      if (snow) {
        g.fillStyle = rgb(snow[0]); g.fillRect(x, top, step, h > amp * 0.55 ? 4 : 2);
        if (h > amp * 0.7) { g.fillStyle = rgb(snow[1]); g.fillRect(x, top + 4, step, 2); }
      }
    }
    return tops;
  }
  function peaks(g, W, base, amp, scale, seed, light, dark, snowL, snowD, snowline, off = 0) {
    const hs = [];
    for (let x = 0; x <= W + 2; x += 2) {
      const r = 1 - Math.abs(fbm((x + off) / scale, seed) * 2 - 1);
      hs.push(Math.round((Math.pow(r, 1.6) * amp + fbm((x + off) / 9, seed + 5) * amp * 0.12) / 2) * 2);
    }
    const tops = [];
    for (let i = 0; i < hs.length - 1; i++) {
      const x = i * 2, top = base - hs[i], shadow = (hs[i + 3] ?? hs[i]) < (hs[Math.max(0, i - 3)]) - 1;
      tops.push(top);
      g.fillStyle = rgb(shadow ? dark : light); g.fillRect(x, top, 2, 400);
      if (top < snowline) {
        const depth = Math.min(snowline - top + Math.round(hash(x, seed) * 4), 400);
        g.fillStyle = rgb(shadow ? snowD : snowL); g.fillRect(x, top, 2, depth);
      }
    }
    return tops;
  }
  function spruce(g, x, y, s, c1, c2, snow) {
    g.fillStyle = rgb(c2); g.fillRect(x, y - 2, 1, 3);
    for (let i = 0; i < s; i++) {
      const w = 1 + Math.floor((i % 4) * 0.9) + Math.floor(i / 4);
      g.fillStyle = rgb(i % 2 ? c1 : c2); g.fillRect(x - w, y - 3 - i, w * 2 + 1, 1);
      if (snow && i % 4 === 0) { g.fillStyle = 'rgba(235,245,255,.85)'; g.fillRect(x - w, y - 3 - i, w, 1); }
    }
  }

  const THEMES = {
    aurora: {
      draw(g, W, H, t) {
        const hz = Math.round(H * 0.64);
        sky(g, W, H, [[0, hex('#060a1f')], [0.45, hex('#0b1a3a')], [0.8, hex('#123d5a')], [1, hex('#1f6b78')]], hz);
        stars(g, W, H, t, hz * 0.8);
        // aurora curtains
        g.globalCompositeOperation = 'lighter';
        for (let band = 0; band < 3; band++) {
          const sp = 0.00006 + band * 0.00003;
          for (let x = 0; x < W; x++) {
            const k = x / W;
            const y0 = Math.round(H * (0.16 + band * 0.07) + Math.sin(k * 5 + t * sp * 10 + band * 2) * H * 0.06 + Math.sin(k * 13 - t * sp * 16) * H * 0.02);
            const inten = Math.max(0, n1(x / 22 + t * sp * 30 + band * 9, 40 + band) - 0.25) * 1.4;
            if (inten <= 0.02) continue;
            const len = Math.round(H * (0.12 + 0.1 * n1(x / 9 + band, 77)));
            const top = band === 1 ? [190, 90, 255] : [60, 255, 170];
            for (let i = 0; i < len; i++) {
              const f = i / len, a = inten * (f < 0.15 ? f / 0.15 : Math.pow(1 - f, 1.6)) * 0.42;
              const c = mix(top, band === 1 ? [255, 120, 200] : [70, 190, 255], f);
              g.fillStyle = `rgba(${c[0]},${c[1]},${c[2]},${a})`; g.fillRect(x, y0 + i, 1, 1);
            }
          }
        }
        g.globalCompositeOperation = 'source-over';
        // moon
        const mx = Math.round(W * 0.78), my = Math.round(H * 0.14);
        for (let dy = -14; dy <= 14; dy++) for (let dx = -14; dx <= 14; dx++) {
          const d = Math.hypot(dx, dy);
          if (d < 5.5) { g.fillStyle = (dx === 2 && dy === -1) || (dx === -2 && dy === 2) || (dx === 1 && dy === 3) ? '#cddaf0' : '#f2f6ff'; g.fillRect(mx + dx, my + dy, 1, 1); }
          else if (d < 14) { g.fillStyle = `rgba(200,225,255,${0.16 * Math.pow(1 - (d - 5.5) / 8.5, 2)})`; g.fillRect(mx + dx, my + dy, 1, 1); }
        }
        const drift = t * 0.002;
        peaks(g, W, hz, H * 0.34, 70, 3, hex('#3b5a86'), hex('#22385c'), hex('#eaf3ff'), hex('#9fb5d8'), hz - H * 0.25, drift * 0.3);
        peaks(g, W, hz + 2, H * 0.2, 44, 9, hex('#1f3655'), hex('#142640'), hex('#d4e4fa'), hex('#8aa2c6'), hz - H * 0.15, drift * 0.6);
        // frozen lake: soft reflection of the sky and peaks
        const src = g.getImageData(0, 0, W, hz), ly = hz + 2;
        const out = g.createImageData(W, H - ly);
        for (let y = ly; y < H; y++) {
          const wob = Math.round(Math.sin(y * 0.7 + t * 0.002) * 0.7);
          const sy = Math.max(0, Math.min(hz - 1, 2 * ly - y - 4));
          for (let x = 0; x < W; x++) {
            const i = (sy * W + Math.min(W - 1, Math.max(0, x + wob))) * 4, o = ((y - ly) * W + x) * 4, k = 0.5 - (y - ly) / (H - ly) * 0.18;
            out.data[o] = src.data[i] * k + 10; out.data[o + 1] = src.data[i + 1] * k + 22; out.data[o + 2] = src.data[i + 2] * k + 38; out.data[o + 3] = 255;
          }
        }
        g.putImageData(out, 0, ly);
        g.fillStyle = 'rgba(200,230,255,.16)';
        for (let i = 0; i < 22; i++) { const x = (hash(i, 9) * W + t * 0.003 * (1 + hash(i, 8))) % W, y = ly + 3 + hash(i, 7) * (H - ly - 6); g.fillRect(Math.floor(x), Math.floor(y), 4 + Math.floor(hash(i, 6) * 10), 1); }
        // snowy near shore with spruces
        const shore = [];
        for (let x = 0; x < W; x += 2) {
          const top = Math.round((H - 3 - fbm(x / 26, 21) * H * 0.12) / 2) * 2; shore.push(top);
          g.fillStyle = '#e8f1ff'; g.fillRect(x, top, 2, 3); g.fillStyle = '#b4c6e2'; g.fillRect(x, top + 3, 2, 2); g.fillStyle = '#7d93b8'; g.fillRect(x, top + 5, 2, 400);
        }
        for (let i = 0; i < 16; i++) {
          const x = Math.floor(hash(i, 31) * W), top = shore[Math.floor(x / 2)] || H;
          if (top < H - 4) spruce(g, x, top + 1, 9 + Math.floor(hash(i, 32) * 12), hex('#1d4258'), hex('#12293c'), true);
        }
        // snow
        g.fillStyle = 'rgba(255,255,255,.8)';
        for (let i = 0; i < 70; i++) {
          const x = (hash(i, 51) * W - t * 0.006 * (0.5 + hash(i, 52)) + Math.sin(t * 0.001 + i) * 3) % W, y = (hash(i, 53) * H + t * 0.012 * (0.6 + hash(i, 54))) % H;
          g.fillRect(Math.floor((x + W) % W), Math.floor(y), 1, 1);
        }
      },
    },
    lagoon: {
      draw(g, W, H, t) {
        const hz = Math.round(H * 0.6);
        sky(g, W, H, [[0, hex('#2c3f86')], [0.4, hex('#7a5fb0')], [0.7, hex('#f2889a')], [0.9, hex('#ffb27a')], [1, hex('#ffd59a')]], hz);
        stars(g, W, H, t, hz * 0.3, 0.5);
        const sx = Math.round(W * 0.62), sy = Math.round(hz - H * 0.09);
        g.fillStyle = 'rgba(255,214,150,.18)'; g.fillRect(sx - 22, sy - 22, 44, 44);
        g.fillStyle = 'rgba(255,220,160,.28)'; g.fillRect(sx - 15, sy - 15, 30, 30);
        g.fillStyle = '#fff1c4'; g.fillRect(sx - 9, sy - 9, 18, 18);
        // clouds
        for (let i = 0; i < 7; i++) {
          const w = 18 + Math.floor(hash(i, 61) * 30), x = Math.floor(((hash(i, 62) * W * 1.4 + t * 0.004 * (0.4 + hash(i, 63))) % (W + 60)) - 40), y = Math.floor(10 + hash(i, 64) * hz * 0.5);
          g.fillStyle = 'rgba(255,214,222,.55)'; g.fillRect(x, y, w, 4); g.fillRect(x + 4, y - 3, w - 10, 3);
          g.fillStyle = 'rgba(160,110,170,.35)'; g.fillRect(x + 2, y + 4, w - 4, 2);
        }
        ridge(g, W, hz, H * 0.08, 26, 5, hex('#7b5c9c'), null, 0);
        // sea
        for (let y = hz; y < H; y++) {
          const k = (y - hz) / (H - hz);
          g.fillStyle = rgb(grad([[0, hex('#e98fa0')], [0.25, hex('#5b8fc0')], [1, hex('#1c4c7a')]], k)); g.fillRect(0, y, W, 1);
        }
        // sun glitter column
        for (let i = 0; i < 60; i++) {
          const y = hz + 1 + Math.floor(hash(i, 71) * (H - hz) * 0.7), sp = 3 + (y - hz) * 0.35;
          const x = sx + Math.floor((hash(i, 72) - 0.5) * sp * 2 + Math.sin(t * 0.004 + i) * 2);
          g.fillStyle = `rgba(255,236,190,${0.4 + 0.5 * (0.5 + 0.5 * Math.sin(t * 0.006 + i * 3))})`; g.fillRect(x, y, 2 + (i % 3), 1);
        }
        g.fillStyle = 'rgba(255,255,255,.18)';
        for (let i = 0; i < 40; i++) { const y = hz + 3 + Math.floor(hash(i, 81) * (H - hz)), x = (hash(i, 82) * W + t * 0.01 * (hash(i, 83) - 0.5)) % W; g.fillRect(Math.floor((x + W) % W), y, 4 + (i % 6), 1); }
        // island
        const ix = Math.round(W * 0.2), iw = Math.round(W * 0.34), iy = Math.round(hz + (H - hz) * 0.35);
        for (let x = 0; x < iw; x += 2) {
          const k = x / iw, h = Math.round((Math.sin(k * Math.PI) * 14 + fbm(x / 9, 91) * 8) / 2) * 2;
          g.fillStyle = '#e8cf8f'; g.fillRect(ix + x, iy - h, 2, h + 3);
          g.fillStyle = '#4f9a56'; g.fillRect(ix + x, iy - h, 2, Math.max(0, h - 4));
          g.fillStyle = '#6cbf5e'; g.fillRect(ix + x, iy - h, 2, h > 4 ? 2 : 0);
        }
        // palms
        [[0.38, 20], [0.55, 26], [0.7, 18]].forEach(([k, hgt], j) => {
          const bx = ix + Math.round(iw * k), by = iy - 10;
          for (let i = 0; i < hgt; i++) { g.fillStyle = i % 3 ? '#8a5a3a' : '#6e4529'; g.fillRect(bx + Math.round(Math.sin(i / hgt * 1.4) * 3), by - i, 2, 1); }
          const tx = bx + 3, ty = by - hgt, sw = Math.sin(t * 0.002 + j) * 1.5;
          g.fillStyle = '#2f7a47';
          for (let a = 0; a < 6; a++) { const ang = (a / 6) * Math.PI * 2 + 0.3; for (let r = 0; r < 9; r++) g.fillRect(tx + Math.round(Math.cos(ang) * r), ty + Math.round(Math.sin(ang) * r * 0.45 + (r * r) / 14 + sw * (r / 9)), 2, 1); }
          g.fillStyle = '#4ea463'; g.fillRect(tx - 2, ty - 1, 5, 2);
        });
        // reflection of island
        g.fillStyle = 'rgba(30,60,90,.35)'; g.fillRect(ix, iy + 3, iw, 5);
      },
    },
    bloom: {
      draw(g, W, H, t) {
        const hz = Math.round(H * 0.66);
        sky(g, W, H, [[0, hex('#1a1840')], [0.5, hex('#4a3a80')], [0.85, hex('#c06a9a')], [1, hex('#ffb08f')]], hz);
        stars(g, W, H, t, hz * 0.6);
        const sx = Math.round(W * 0.3), sy = hz - 6;
        g.fillStyle = 'rgba(255,190,150,.25)'; g.fillRect(sx - 16, sy - 16, 32, 22); g.fillStyle = '#ffd7a8'; g.fillRect(sx - 8, sy - 8, 16, 14);
        ridge(g, W, hz, H * 0.16, 30, 11, hex('#5b3f7e'), null, t * 0.0006);
        ridge(g, W, hz + 14, H * 0.14, 22, 17, hex('#3b2a5c'), null, t * 0.0012);
        const near = ridge(g, W, H - 6, H * 0.12, 16, 23, hex('#2a1f44'), null, 0);
        for (let i = 0; i < 9; i++) {
          const x = Math.floor(hash(i, 41) * W), top = near[Math.floor(x / 2)] || H, s = 10 + Math.floor(hash(i, 42) * 8);
          g.fillStyle = '#4a2e3e'; g.fillRect(x, top - s, 2, s);
          const R = s + 3;
          for (let dy = -R; dy <= R * 0.6; dy += 2) for (let dx = -R * 1.5; dx <= R * 1.5; dx += 2) {
            const d = (dx * dx) / (R * R * 1.6) + (dy * dy) / (R * R * 0.8);
            if (d > 1 - hash(x + dx, dy + i) * 0.25) continue;
            g.fillStyle = dy > R * 0.25 ? '#c95f8c' : d < 0.35 && dy < 0 ? '#ffd3e3' : hash(dx, dy * 3 + i) > 0.5 ? '#f59ac0' : '#ffb3cf';
            g.fillRect(Math.round(x + dx), Math.round(top - s - 2 + dy), 2, 2);
          }
        }
        g.fillStyle = '#ffc1d8';
        for (let i = 0; i < 40; i++) { const x = (hash(i, 55) * W - t * 0.008 * (0.6 + hash(i, 56))) % W, y = (hash(i, 57) * H + t * 0.01 * (0.5 + hash(i, 58))) % H; g.fillRect(Math.floor((x + W) % W), Math.floor(y), 1 + (i % 2), 1); }
      },
    },
  };

  function size(canvas) {
    const r = canvas.getBoundingClientRect(), W = 320, H = Math.max(40, Math.round((r.height / r.width) * 320)) || 200;
    if (canvas.width !== W || canvas.height !== H) { canvas.width = W; canvas.height = H; }
    return [W, H];
  }
  function draw(canvas, theme, t) {
    if (window.EndBG) return window.EndBG.still(canvas, t); // Flower 3: the End everywhere
    const [W, H] = size(canvas), g = canvas.getContext('2d');
    g.globalCompositeOperation = 'source-over'; g.clearRect(0, 0, W, H);
    (THEMES[theme] || THEMES.aurora).draw(g, W, H, t);
  }
  const live = new Set();
  let lastT = -1e9;
  // pixel art reads fine at 10 fps, and it keeps every glass panel above it from re-rendering 60 times a second
  function loop(t) { if (t - lastT >= 100 && !window.FlowerBG.paused) { lastT = t; live.forEach((m) => draw(m.c, m.theme, t)); } requestAnimationFrame(loop); }
  let started = false;
  window.FlowerBG = {
    themes: Object.keys(THEMES),
    mount(canvas, theme) {
      let m = [...live].find((x) => x.c === canvas);
      if (!m) { m = { c: canvas }; live.add(m); }
      m.theme = theme;
      if (!started) { started = true; requestAnimationFrame(loop); }
    },
    set(canvas, theme) { const m = [...live].find((x) => x.c === canvas); if (m) { m.theme = theme; draw(canvas, theme, performance.now()); } },
    still(canvas, theme, t = 4000) { draw(canvas, theme, t); },
  };
})();
