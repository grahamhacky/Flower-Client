/* The rose: 16 baked poses in a sprite sheet, swayed by picking a pose. It fills the Play page and grows in
   the corner of the menu everywhere else. */
(function () {
  const w = 713, h = 942, el = document.getElementById('flower'), cv = document.getElementById('petals'), g = cv.getContext('2d');
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let page = 'play', sw = 0, sh = 0, paused = false, last = -1, dust = [];
  function place() {
    const W = innerWidth, H = innerHeight, big = page === 'play';
    const k = big ? Math.min((H + 60) / h, (W - 690) / w) : 190 / w, x = big ? W - w * k - Math.max(10, (W - 1280) * 0.12) : 9, y = big ? (H - h * k) * 0.5 - 40 : H - h * k - 74;
    sw = w * k; sh = h * k;
    Object.assign(el.style, { width: sw + 'px', height: sh + 'px', left: x + 'px', top: y + 'px', backgroundImage: 'url(art/rose.webp)', backgroundSize: `${sw * 4}px ${sh * 4}px`, zIndex: big ? 0 : 5 });
    last = -1; pose(performance.now(), true);
    const d = devicePixelRatio || 1;
    cv.width = W * d; cv.height = H * d; g.setTransform(d, 0, 0, d, 0, 0); g.font = '500 14px "Commit Mono"';
    dust = big ? Array.from({ length: 22 }, (_, i) => ({ x: 640 + Math.random() * (W - 640), y: Math.random() * H, v: 5 + Math.random() * 8, s: Math.random() * 9, c: "*.'`,~"[i % 6] })) : [];
    drawDust(0, 0);
  }
  function pose(t, force) {
    const i = Math.round((Math.sin(t / 1900) * 0.5 + 0.5) * 15);
    if (i === last && !force) return;
    last = i;
    el.style.backgroundPosition = `${-(i % 4) * sw}px ${-Math.floor(i / 4) * sh}px`;
  }
  function drawDust(dt, t) {
    g.clearRect(0, 0, innerWidth, innerHeight); g.fillStyle = 'rgba(255,122,166,.45)';
    for (const p of dust) { p.y += p.v * dt; if (p.y > innerHeight + 10) p.y = -10; g.fillText(p.c, p.x + Math.sin(t / 2600 + p.s) * 9, p.y); }
  }
  let before = 0;
  function loop(t) { if (!paused && !still && !document.hidden && t - before > 66) { const dt = Math.min(0.2, (t - before) / 1000); before = t; pose(t); drawDust(dt, t); } requestAnimationFrame(loop); }
  addEventListener('resize', place);
  window.Art = { page(p) { page = p; place(); }, pause(p) { paused = p; } };
  document.fonts.load('500 14px "Commit Mono"').then(() => { place(); requestAnimationFrame(loop); });
})();
