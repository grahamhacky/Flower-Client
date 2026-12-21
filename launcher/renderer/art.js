/* The flower on each page: 16 baked poses in a sprite sheet, swayed by picking a pose, plus drifting petals. */
(function () {
  const ART = {"rose": [713, 942], "sunflower": [663, 625], "cornflower": [637, 625], "poppy": [449, 601], "tulip": [410, 966], "daisy": [632, 589], "aster": [625, 578]};
  const PAGE = { play: 'rose', profiles: 'sunflower', discover: 'cornflower', gallery: 'poppy', wardrobe: 'tulip', server: 'daisy', settings: 'aster' };
  const el = document.getElementById('flower'), cv = document.getElementById('petals'), g = cv.getContext('2d');
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let page = 'play', sw = 0, sh = 0, paused = false, last = -1, dust = [];
  function place() {
    const W = innerWidth, H = innerHeight, name = PAGE[page], [w, h] = ART[name];
    // Play shows the whole rose; on other pages the bloom leans in over the top right corner
    let k, x, y;
    if (page === 'play') { k = Math.min((H - 84) / h, (W - 660) / w); x = 630 + (W - 630 - w * k) / 2; y = H - h * k + 8; }
    else if (page === 'wardrobe') { k = Math.min((H - 40) / h, 0.95); x = W - w * k * 0.86; y = H - h * k + 30; }
    else { k = 0.92; x = W - w * k * 0.7; y = -h * k * (h > w * 1.2 ? 0.06 : 0.12); }
    sw = w * k; sh = h * k;
    Object.assign(el.style, { width: sw + 'px', height: sh + 'px', left: x + 'px', top: y + 'px', backgroundImage: `url(art/${name}.webp)`, backgroundSize: `${sw * 4}px ${sh * 4}px`, zIndex: 0 });
    last = -1; pose(performance.now(), true);
    const d = devicePixelRatio || 1;
    cv.width = W * d; cv.height = H * d; g.setTransform(d, 0, 0, d, 0, 0); g.font = '500 17px "Commit Mono"';
    dust = Array.from({ length: 60 }, (_, i) => ({ x: Math.random() * W, y: Math.random() * H, v: 3 + Math.random() * 7, s: Math.random() * 9, c: "*.'`,~"[i % 6], k: ['rgba(255,255,255,.5)', 'rgba(255,212,59,.65)', 'rgba(0,0,0,.28)'][i % 3] }));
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
  document.fonts.load('500 17px "Commit Mono"').then(() => { place(); requestAnimationFrame(loop); });
})();
