/* The flower on each page: 16 baked poses in a sprite sheet, swayed by picking a pose, plus drifting petals. */
(function () {
  const ART = {"rose": [713, 942], "sunflower": [663, 625], "cornflower": [637, 625], "poppy": [449, 601], "tulip": [410, 966], "daisy": [632, 589], "aster": [625, 578]};
  const PAGE = { play: 'rose', profiles: 'sunflower', discover: 'cornflower', gallery: 'poppy', wardrobe: 'tulip', server: 'daisy', settings: 'aster' };
  const el = document.getElementById('flower'), cv = document.getElementById('petals'), g = cv.getContext('2d');
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let page = 'play', sw = 0, sh = 0, paused = false, last = -1, dust = [];
  function place() {
    const W = innerWidth, H = innerHeight, name = PAGE[page], [w, h] = ART[name];
    // the art is baked at 1.5x. Play shows the whole rose; other pages let the flower lean in from the right edge
    let k = 1 / 1.5, x, y;
    if (page === 'play') { k = Math.min((H - 110) / h, (W - 690) / w); x = 650 + (W - 650 - w * k) / 2; y = H - h * k - 26; }
    else if (page === 'gallery') { k = Math.min(230 / w, (H - 480) / h); x = W - 48 - 135 - w * k / 2; y = H - 62 - h * k; }
    else { k = Math.min(1 / 1.5 * (W > 1500 ? 1.1 : 1), (H - 200) / h); x = W - Math.min(w * k, (W > 1500 ? 330 : 232) + 20) + 14; y = Math.max(120, (H - h * k) * 0.42); }
    sw = w * k; sh = h * k;
    Object.assign(el.style, { width: sw + 'px', height: sh + 'px', left: x + 'px', top: y + 'px', backgroundImage: `url(art/${name}.webp)`, backgroundSize: `${sw * 4}px ${sh * 4}px`, zIndex: page === 'gallery' ? 1 : 0 });
    last = -1; pose(performance.now(), true);
    const d = devicePixelRatio || 1;
    cv.width = W * d; cv.height = H * d; g.setTransform(d, 0, 0, d, 0, 0); g.font = '12px "Commit Mono"';
    dust = Array.from({ length: 46 }, (_, i) => ({ x: Math.random() * W, y: Math.random() * H, v: 3 + Math.random() * 7, s: Math.random() * 9, c: "*.'`,~"[i % 6], k: ['#5a3247', '#7a3a55', '#3f2a3a'][i % 3] }));
    drawDust(0, 0);
  }
  function pose(t, force) {
    const i = Math.round((Math.sin(t / 1900) * 0.5 + 0.5) * 15);
    if (i === last && !force) return;
    last = i;
    el.style.backgroundPosition = `${-(i % 4) * sw}px ${-Math.floor(i / 4) * sh}px`;
  }
  function drawDust(dt, t) {
    g.clearRect(0, 0, innerWidth, innerHeight);
    for (const p of dust) { p.y += p.v * dt; if (p.y > innerHeight + 10) { p.y = -10; p.x = Math.random() * innerWidth; } g.fillStyle = p.k; g.fillText(p.c, p.x + Math.sin(t / 2600 + p.s) * 9, p.y); }
  }
  let before = 0;
  function loop(t) { if (!paused && !still && !document.hidden && t - before > 66) { const dt = Math.min(0.2, (t - before) / 1000); before = t; pose(t); drawDust(dt, t); } requestAnimationFrame(loop); }
  addEventListener('resize', place);
  window.Art = { page(p) { page = p; place(); }, pause(p) { paused = p; }, hide(h) { el.style.opacity = h ? 0 : 1; } };
  document.fonts.load('12px "Commit Mono"').then(() => { place(); requestAnimationFrame(loop); });
})();
