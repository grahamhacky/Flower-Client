/* voracheez.xyz — the live ASCII scene behind the glass.
   All year: a slow field of characters drifting in colourful waves (the glass panels refract it).
   Christmas (Nov 20 – Jan 6, or ?xmas=1): a moon, an ASCII village with lit windows, pine trees, falling snow. */
(function () {
  'use strict';
  var q = /[?&]xmas=([01])/.exec(location.search), d = new Date(), m = d.getMonth(), day = d.getDate();
  var XMAS = q ? q[1] === '1' : (m === 10 && day >= 20) || m === 11 || (m === 0 && day <= 6);
  window.FLOWER_XMAS = XMAS;
  if (XMAS) document.body.classList.add('xmas');

  var c = document.getElementById('scene'); if (!c) return;
  var g = c.getContext('2d'), reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var DPR = Math.min(window.devicePixelRatio || 1, 2), W, H, cw, ch, cols, rows, scrollY = 0, mx = .5, my = .3;
  var RAMP = ' .·:-=+*%#@';
  var PAL = XMAS ? ['#1d2b52', '#2b4a8a', '#3d7bd0', '#7fbfff', '#d7ecff'] : ['#3a1840', '#6b2a6e', '#c24f8f', '#ff9ec4', '#ffe2ef'];
  var PAL2 = XMAS ? ['#0f3324', '#1b6b45', '#3fbf7a', '#a6f0c8', '#eafff4'] : ['#0f2a4a', '#1f5a8a', '#3fa0d0', '#8fd0ff', '#e5f5ff'];
  var flakes = [], houses = [], pines = [];

  function size() {
    W = innerWidth; H = innerHeight; c.width = W * DPR; c.height = H * DPR; g.setTransform(DPR, 0, 0, DPR, 0, 0);
    var fs = W < 600 ? 11 : 13; g.font = '500 ' + fs + 'px "JetBrains Mono", monospace'; cw = g.measureText('M').width || fs * .6; ch = fs * 1.15;
    cols = Math.ceil(W / cw); rows = Math.ceil(H / ch);
    flakes = []; for (var i = 0; i < (W < 600 ? 60 : 130); i++) flakes.push({ x: Math.random() * W, y: Math.random() * H, v: 14 + Math.random() * 30, s: Math.random() * 6.28, c: '*·.❄'[i % 4] });
    // village along the bottom (in character cells)
    houses = []; pines = [];
    var x = 2; while (x < cols - 8) { if (Math.random() < .45) { var w = 7 + (Math.random() * 5 | 0); houses.push({ x: x, w: w, h: 4 + (Math.random() * 3 | 0), lit: Math.random() }); x += w + 2; } else { pines.push({ x: x + 2, h: 4 + (Math.random() * 4 | 0) }); x += 6; } }
  }
  addEventListener('resize', size); size();
  addEventListener('scroll', function () { scrollY = window.scrollY; }, { passive: true });
  addEventListener('pointermove', function (e) { mx = e.clientX / W; my = e.clientY / H; }, { passive: true });

  function cell(chr, x, y, col, a) { g.globalAlpha = a; g.fillStyle = col; g.fillText(chr, x * cw, y * ch); }

  var last = 0, T = 0;
  function frame(t) {
    requestAnimationFrame(frame);
    var dt = last ? Math.min(.05, (t - last) / 1000) : 0; last = t; if (document.hidden) return;
    T += reduced ? dt * .25 : dt;
    g.clearRect(0, 0, W, H);
    g.textBaseline = 'top';
    var par = scrollY * .15;

    // the drifting wave field (two colour bands that cross)
    for (var y = 0; y < rows; y++) {
      for (var x = 0; x < cols; x += 1) {
        var fx = x / cols, fy = (y * ch + par) / H;
        var v1 = Math.sin(fx * 5 + T * .35 + Math.sin(fy * 3 + T * .2) * 1.6) * .5 + .5;
        var b1 = Math.max(0, 1 - Math.abs(fy - (.28 + v1 * .22)) * 11);
        var v2 = Math.sin(fx * 4 - T * .28 + 2 + Math.cos(fy * 2.5 - T * .15) * 1.4) * .5 + .5;
        var b2 = Math.max(0, 1 - Math.abs(fy - (.55 + v2 * .2)) * 12);
        var near = Math.max(0, 1 - Math.hypot(fx - mx, (fy - my) * H / W) * 6) * .5;
        var b = Math.max(b1, b2) + near * (b1 + b2 > .05 ? 1 : .3);
        if (b < .2 || ((x + y) & 1 && b < .6)) continue;
        var pal = b1 >= b2 ? PAL : PAL2, k = Math.min(.999, b);
        cell(RAMP[Math.floor(k * (RAMP.length - 1)) + 1] || '@', x, y, pal[Math.min(4, Math.floor(k * 5))], .12 + k * .3);
      }
    }

    if (XMAS) {
      // moon
      var mxp = W * .86, myp = H * .16 - par * .3, R = Math.min(W, H) * .07;
      for (var yy = -R; yy <= R; yy += ch) for (var xx = -R; xx <= R; xx += cw) { var dd = Math.hypot(xx, yy * 1.05) / R; if (dd <= 1) cell(dd > .86 ? '·' : (xx + yy) % 3 > 1.5 ? 'o' : '@', (mxp + xx) / cw, (myp + yy) / ch, dd > .86 ? '#c9d8ff' : '#f4f6ff', .55 - dd * .25); }
      // ground
      var gy = rows - 2;
      for (var x2 = 0; x2 < cols; x2++) { cell('_.-~'[(x2 * 7) % 4], x2, gy, '#dfe9ff', .55); cell('.', x2, gy + 1, '#b8c9ea', .35); }
      // pines
      pines.forEach(function (p) {
        for (var i = 0; i < p.h; i++) { var half = Math.floor(i * .7); for (var k = -half; k <= half; k++) cell(i === 0 ? '*' : (k + i) % 4 === 0 ? 'o' : '^', p.x + k, gy - p.h + i, i === 0 ? '#ffd77a' : (k + i) % 4 === 0 ? ['#ff5d6c', '#ffd77a', '#8fd0ff'][(k + i + 12) % 3] : '#3fbf7a', i === 0 ? .9 : .7); }
        cell('|', p.x, gy - 0, '#9a6a44', .7);
      });
      // houses with snowy roofs and windows that flicker
      houses.forEach(function (h) {
        var top = gy - h.h;
        for (var r = 0; r < 2; r++) for (var k = -1 + r; k <= h.w - r; k++) cell(r === 0 ? '_' : '/', h.x + k, top - 2 + r, '#f4f8ff', .8);
        for (var r2 = 0; r2 < h.h; r2++) for (var k2 = 0; k2 < h.w; k2++) {
          var edge = k2 === 0 || k2 === h.w - 1, win = r2 % 2 === 1 && k2 % 3 === 1 && !edge;
          var on = win && Math.sin(T * 1.3 + h.lit * 20 + k2) > -.6;
          g.globalAlpha=1; cell(edge ? '|' : win ? '#' : r2 === h.h - 1 && k2 === Math.floor(h.w / 2) ? '∩' : '.', h.x + k2, top + r2, win ? (on ? '#ffd77a' : '#6b5a3a') : '#7c86a8', win && on ? 1 : .5);
        }
      });
      // snow
      flakes.forEach(function (f) { f.y += f.v * dt; f.s += dt; f.x += Math.sin(f.s) * 10 * dt; if (f.y > H) { f.y = -10; f.x = Math.random() * W; } g.globalAlpha = .8; g.fillStyle = '#ffffff'; g.fillText(f.c, f.x, f.y); });
    }
    g.globalAlpha = 1;
  }
  requestAnimationFrame(frame);
})();
