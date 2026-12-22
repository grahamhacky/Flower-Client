'use strict';
/*
 * Puts the living flower (bloom.js) on the window, one grid of characters for everything: the flower, the word Flower,
 * loose petals. The graphics card draws the characters; without one, a slower plain canvas does.
 */
const Art = (() => {
  const cv = document.getElementById('flower'), body = document.body, FONT = '700 {}px "JetBrains Mono"';
  const still = matchMedia('(prefers-reduced-motion:reduce)').matches;
  const WORD = '#%@&8#@%';
  let W = 0, H = 0, ch = 9, cw = 5.4, cols = 0, rows = 0, lum, hue, data, page = 'play', paused = false, cost = 0;
  let open = 0, openTo = 0, load = 0, shown = 0, at = { x: .775, y: .55, r: .6, a: 1 }, word = null, wordK = 0, bits = [], drift = [];
  const mouse = { x: -999, y: -999, k: 0, px: 0, py: 0 };
  // where the flower goes on each page: middle, size, how bright
  const PLACE = { play: [.775, .55, .6, 1], other: [.93, .72, .8, .2] };

  /* ---- drawing characters */
  const GL = (() => {
    let g; try { g = cv.getContext('webgl', { alpha: false, antialias: false, powerPreference: 'low-power' }); } catch { /* no graphics card */ }
    if (!g) return null;
    const sh = (t, s) => { const o = g.createShader(t); g.shaderSource(o, s); g.compileShader(o); return o; }, p = g.createProgram();
    g.attachShader(p, sh(g.VERTEX_SHADER, 'attribute vec2 a;void main(){gl_Position=vec4(a,0,1);}'));
    g.attachShader(p, sh(g.FRAGMENT_SHADER, `precision highp float;uniform sampler2D D,F;uniform vec2 C,G;uniform float H,N;
      void main(){vec2 q=vec2(gl_FragCoord.x,H-gl_FragCoord.y)/C,c=floor(q);if(c.x>=G.x||c.y>=G.y){gl_FragColor=vec4(.0314,.0314,.0431,1);return;}
      vec4 d=texture2D(D,(c+.5)/G);float n=floor(d.a*255.+.5);vec2 f=q-c;float k=n<.5?0.:texture2D(F,vec2((n+clamp(f.x,.02,.98))/N,f.y)).r;
      gl_FragColor=vec4(mix(vec3(.0314,.0314,.0431),d.rgb,k),1);}`));
    g.linkProgram(p); if (!g.getProgramParameter(p, g.LINK_STATUS)) return null;
    g.useProgram(p); g.bindBuffer(g.ARRAY_BUFFER, g.createBuffer()); g.bufferData(g.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), g.STATIC_DRAW);
    g.enableVertexAttribArray(0); g.bindAttribLocation(p, 0, 'a'); const a = g.getAttribLocation(p, 'a'); g.enableVertexAttribArray(a); g.vertexAttribPointer(a, 2, g.FLOAT, false, 0, 0);
    const U = (n) => g.getUniformLocation(p, n), tex = (u) => { const t = g.createTexture(); g.activeTexture(g.TEXTURE0 + u); g.bindTexture(g.TEXTURE_2D, t); for (const [k, v] of [[g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE], [g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE], [g.TEXTURE_MIN_FILTER, u ? g.LINEAR : g.NEAREST], [g.TEXTURE_MAG_FILTER, u ? g.LINEAR : g.NEAREST]]) g.texParameteri(g.TEXTURE_2D, k, v); };
    tex(0); tex(1); g.uniform1i(U('D'), 0); g.uniform1i(U('F'), 1);
    return { g, U };
  })();
  const GLYPHS = Bloom.RAMP + '&8*'; // the flower's shades, then what the word uses
  const two = GL ? null : cv.getContext('2d', { alpha: false });
  function atlas(dpr) {
    if (!GL) return;
    const w = Math.ceil(cw * dpr * 2), h = Math.ceil(ch * dpr * 2), c = document.createElement('canvas'), x = (c.width = w * GLYPHS.length, c.height = h, c.getContext('2d'));
    x.fillStyle = '#000'; x.fillRect(0, 0, c.width, h); x.fillStyle = '#fff'; x.font = FONT.replace('{}', ch * dpr * 2 * .98); x.textAlign = 'center'; x.textBaseline = 'middle';
    [...GLYPHS].forEach((s, i) => x.fillText(s, (i + .5) * w, h * .53));
    const { g } = GL; g.activeTexture(g.TEXTURE1); g.pixelStorei(g.UNPACK_ALIGNMENT, 1); g.texImage2D(g.TEXTURE_2D, 0, g.RGBA, g.RGBA, g.UNSIGNED_BYTE, c); g.uniform1f(GL.U('N'), GLYPHS.length);
  }

  function size() {
    W = innerWidth; H = innerHeight; const dpr = Math.min(2, devicePixelRatio || 1);
    ch = Math.max(7.5, Math.min(13, H / 88)); cw = ch * .6; cols = Math.ceil(W / cw); rows = Math.ceil(H / ch);
    lum = new Float32Array(cols * rows); hue = new Float32Array(cols * rows); data = new Uint8Array(cols * rows * 4);
    cv.width = Math.round(W * dpr); cv.height = Math.round(H * dpr);
    if (GL) { const { g, U } = GL; g.viewport(0, 0, cv.width, cv.height); g.uniform2f(U('C'), cw * dpr, ch * dpr); g.uniform2f(U('G'), cols, rows); g.uniform1f(U('H'), cv.height); }
    else { two.setTransform(dpr, 0, 0, dpr, 0, 0); two.font = FONT.replace('{}', ch); two.textBaseline = 'top'; }
    atlas(dpr); lettering();
  }

  /** The word Flower as a stencil on the same grid. */
  function lettering() {
    const px = Math.max(96, Math.min(176, W * .106)), w = Math.ceil(px * 3.55 / cw), h = Math.ceil(px * 1.08 / ch), K = 4, c = document.createElement('canvas'), x = (c.width = w * K, c.height = h * K, c.getContext('2d', { willReadFrequently: true }));
    x.scale(K / cw, K / ch); x.font = `800 ${px}px "JetBrains Mono"`; x.letterSpacing = -px * .055 + 'px'; x.textBaseline = 'alphabetic'; x.fillStyle = '#fff'; x.fillText('Flower', 0, px * .86);
    const d = x.getImageData(0, 0, w * K, h * K).data, on = new Uint8Array(w * h);
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { let a = 0; for (let v = 0; v < K; v++) for (let u = 0; u < K; u++) a += d[((j * K + v) * w * K + i * K + u) * 4 + 3]; on[j * w + i] = a > K * K * 118 ? 1 : 0; }
    word = { on, w, h, x: Math.round(42 / cw), y: Math.round(Math.max(92, H * .15) / ch) };
  }

  const put = (i, j, r, g, b, n) => { if (i < 0 || j < 0 || i >= cols || j >= rows) return; const q = (j * cols + i) * 4; data[q] = r; data[q + 1] = g; data[q + 2] = b; data[q + 3] = n; };

  function draw(dt, now) {
    const t = now / 1000, to = page === 'play' ? PLACE.play : PLACE.other, e = 1 - Math.exp(-dt * 4.5), R0 = Math.min(H, W * .72);
    at.x += (to[0] - at.x) * e; at.y += (to[1] - at.y) * e; at.r += (to[2] - at.r) * e; at.a += (to[3] - at.a) * e;
    // the flower never jumps: it opens at most this fast, however quickly things load
    const d = openTo - open; open += Math.max(-1.1 * dt, Math.min(.46 * dt, d));
    mouse.k *= Math.exp(-dt * 1.7);
    const cx = W * at.x + (mouse.x > 0 ? (mouse.x / W - .5) * -14 : 0), cy = H * at.y + (mouse.y > 0 ? (mouse.y / H - .5) * -10 : 0);
    Bloom.shade(lum, hue, cols, rows, cw, ch, cx, cy, R0 * at.r, t, open, mouse);
    for (let i = 0, q = 0; i < lum.length; i++, q += 4) {
      const l = lum[i]; if (l < .015) { data[q + 3] = 0; continue; }
      const c = Bloom.colour(hue[i]), k = (.42 + .58 * l) * at.a; data[q] = c[0] * k; data[q + 1] = c[1] * k; data[q + 2] = c[2] * k; data[q + 3] = Bloom.glyph(l);
    }
    // loose petals drifting off once it's open
    if (page === 'play' && open > .9 && drift.length < 16 && Math.random() < dt * 1.3) { const a = Math.random() * 6.3, r = R0 * at.r * .8; drift.push({ x: cx + Math.cos(a) * r, y: cy + Math.sin(a) * r, v: 12 + Math.random() * 16, p: Math.random() * 6, t: 0 }); }
    drift = drift.filter((p) => { p.t += dt; p.y += p.v * dt; p.x -= (10 + 14 * Math.sin(p.t * 1.6 + p.p)) * dt; const k = Math.min(1, p.t * 2) * Math.max(0, 1 - p.t / 11) * at.a, i = Math.round(p.x / cw), j = Math.round(p.y / ch), s = Math.sin(p.t * 2.4 + p.p) > 0 ? 1 : 0; put(i, j, 255 * k, 143 * k, 166 * k, 10); put(i + 1, j - s, 210 * k, 90 * k, 122 * k, 7); put(i + 1 - s, j + 1, 160 * k, 50 * k, 88 * k, 5); return p.t < 11 && p.y < H; });
    // the word, typed in from the left, its letters always shuffling a little
    wordK += ((page === 'play' && open > .3 ? 1 : 0) - wordK) * (1 - Math.exp(-dt * (page === 'play' ? 2.6 : 16)));
    if (wordK > .05) for (let j = 0; j < word.h; j++) for (let i = 0; i < word.w; i++) {
      if (!word.on[j * word.w + i] || i > word.w * wordK * 1.06) continue;
      const X = word.x + i, Y = word.y + j, dx = X * cw - mouse.x, dy = Y * ch - mouse.y, near = Math.exp(-(dx * dx + dy * dy) / 5200), edge = Math.max(0, 1 - (word.w * wordK * 1.06 - i) / 5) * (wordK < .97 ? 1 : 0);
      const s = WORD[(i * 7 + j * 13 + Math.floor(t * 1.6 + ((i * 31 + j * 17) % 11) / 11)) % WORD.length], h = Math.max(near, edge);
      put(X, Y, 255, 255 - 112 * h, 255 - 89 * h, GLYPHS.indexOf(s));
    }
    bits = bits.filter((b) => { b.t += dt; b.vy += 340 * dt; b.x += b.vx * dt; b.y += b.vy * dt; const k = 1 - b.t / b.l; put(Math.round(b.x / cw), Math.round(b.y / ch), 255 * k, (143 + b.w * 90) * k, (166 + b.w * 70) * k, 6 + (b.n % 6)); return k > 0; });
    show();
  }
  function show() {
    if (GL) { const { g } = GL; g.activeTexture(g.TEXTURE0); g.pixelStorei(g.UNPACK_ALIGNMENT, 1); g.texImage2D(g.TEXTURE_2D, 0, g.RGBA, cols, rows, 0, g.RGBA, g.UNSIGNED_BYTE, data); g.drawArrays(g.TRIANGLES, 0, 3); return; }
    two.fillStyle = '#08080b'; two.fillRect(0, 0, W, H);
    for (let i = 0, q = 0; i < cols * rows; i++, q += 4) if (data[q + 3]) { two.fillStyle = `rgb(${data[q]},${data[q + 1]},${data[q + 2]})`; two.fillText(GLYPHS[data[q + 3]], (i % cols) * cw, Math.floor(i / cols) * ch); }
  }

  /** No movement wanted: put everything straight where it belongs and draw it once. */
  function settle() {
    if (!word) return;
    const to = page === 'play' ? PLACE.play : PLACE.other; at = { x: to[0], y: to[1], r: to[2], a: to[3] };
    open = openTo; wordK = page === 'play' && open > .3 ? 1 : 0; drift = []; bits = []; mouse.k = 0;
    draw(0, performance.now()); reveal();
  }
  function reveal() {
    const s = Bloom.smooth((open - .38) / .3); if (Math.abs(s - shown) > .004) { shown = s; body.style.setProperty('--in', s); if (s > .5) body.classList.add('open'); }
    if (open > .985) opened();
  }

  let before = performance.now(), wait = 0, opened; const whenOpen = new Promise((r) => { opened = r; });
  function loop(now) {
    requestAnimationFrame(loop);
    const dt = Math.min(.05, (now - before) / 1000); before = now;
    if (document.hidden || paused && open >= openTo - .001 && open > .99 && !bits.length) return;
    // 60 a second while something is happening, 30 while it only sways; slower still without a graphics card
    const busy = mouse.k > .03 || bits.length || Math.abs(openTo - open) > .002;
    if ((wait += dt) < (!GL ? .1 : busy ? .0155 : .032)) return; const a = performance.now();
    draw(Math.min(.2, wait), now); wait = 0; cost += (performance.now() - a - cost) * .05;
    reveal();
  }
  addEventListener('resize', () => { size(); if (paused) settle(); });
  addEventListener('pointermove', (e) => { const v = Math.hypot(e.clientX - mouse.px, e.clientY - mouse.py); mouse.px = mouse.x = e.clientX; mouse.py = mouse.y = e.clientY; mouse.k = Math.min(1, mouse.k + v / 260); }, { passive: true });
  document.fonts.load(FONT.replace('{}', 12)).then(() => document.fonts.load('800 90px "JetBrains Mono"')).then(() => { size(); if (still) { openTo = 1; paused = true; settle(); } else requestAnimationFrame(loop); });

  return {
    page(p) { page = p; if (paused) settle(); }, whenOpen,
    /** The app loading: the flower opens as far as things have got. */
    load(k) { if (still) return; load = Math.max(load, k); openTo = load; },
    /** Minecraft starting: it closes up, then opens again with the real progress. */
    grow(k) { if (!still) openTo = .04 + .96 * k ** 1.5; }, storm(on) { if (!still) openTo = on ? .04 : 1; },
    puff(el, n) { if (!el || paused) return; const r = el.getBoundingClientRect(); for (let i = 0; i < n; i++) bits.push({ x: r.left + Math.random() * r.width, y: r.top + Math.random() * 8, vx: (Math.random() - .5) * 260, vy: -60 - Math.random() * 170, t: 0, l: .6 + Math.random() * .6, n: i, w: Math.random() }); },
    pause(p) { paused = !!p || still; body.classList.toggle('still', !!p); if (p && open > .97) settle(); }, get cost() { return cost; }, get open() { return open; }, get gl() { return !!GL; },
  };
})();
