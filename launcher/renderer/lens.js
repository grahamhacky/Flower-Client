/* Liquid glass lens: builds a per-element displacement map from the element's rounded-rect
   shape so the backdrop bends toward the centre at the rim (like a thick glass edge), with a
   slight colour split. Runs in Chromium/Electron (backdrop-filter: url()). */
(function () {
  const NS = 'http://www.w3.org/2000/svg';
  let host, n = 0;
  function ensureHost() {
    if (host) return host;
    host = document.createElementNS(NS, 'svg');
    host.setAttribute('width', '0'); host.setAttribute('height', '0');
    host.style.position = 'absolute';
    document.body.appendChild(host);
    return host;
  }
  function sdRoundRect(px, py, w, h, r) {
    const qx = Math.abs(px - w / 2) - (w / 2 - r), qy = Math.abs(py - h / 2) - (h / 2 - r);
    const ox = Math.max(qx, 0), oy = Math.max(qy, 0);
    return Math.min(Math.max(qx, qy), 0) + Math.hypot(ox, oy) - r;
  }
  function map(w, h, r, band) {
    const s = 0.5; // half-resolution map, scaled up by feImage
    const W = Math.max(2, Math.round(w * s)), H = Math.max(2, Math.round(h * s));
    const c = document.createElement('canvas'); c.width = W; c.height = H;
    const g = c.getContext('2d'), img = g.createImageData(W, H), d = img.data;
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const px = x / s, py = y / s;
      const dist = -sdRoundRect(px, py, w, h, r); // >0 inside
      let nx = 0, ny = 0, m = 0;
      if (dist < band) {
        const e = 1.5;
        const gx = sdRoundRect(px + e, py, w, h, r) - sdRoundRect(px - e, py, w, h, r);
        const gy = sdRoundRect(px, py + e, w, h, r) - sdRoundRect(px, py - e, w, h, r);
        const l = Math.hypot(gx, gy) || 1;
        nx = gx / l; ny = gy / l;
        const t = Math.max(0, 1 - dist / band);
        m = t * t * (3 - 2 * t);
      }
      const i = (y * W + x) * 4;
      d[i] = 128 - nx * m * 127; d[i + 1] = 128 - ny * m * 127; d[i + 2] = 128; d[i + 3] = 255;
    }
    g.putImageData(img, 0, 0);
    return c.toDataURL();
  }
  function apply(el) {
    const rc = el.getBoundingClientRect();
    if (rc.width < 4 || rc.height < 4) return;
    const r = Math.min(parseFloat(getComputedStyle(el).borderTopLeftRadius) || 0, rc.height / 2, rc.width / 2);
    const strength = parseFloat(el.dataset.lens || '1');
    const band = Math.min(28, rc.height * 0.42, rc.width * 0.42);
    const key = Math.round(rc.width) + 'x' + Math.round(rc.height) + ':' + (el.dataset.lens || '1') + ':' + (el.dataset.blur || '10');
    if (el._lensKey === key) return; // same size and settings: keep the filter it already has
    el._lensKey = key;
    if (el._lensId) { const old = document.getElementById(el._lensId); if (old) old.remove(); }
    const id = 'lens' + (n++); el._lensId = id;
    const blur = el.dataset.blur || '10';
    const f = document.createElementNS(NS, 'filter');
    f.setAttribute('id', id); f.setAttribute('x', '0'); f.setAttribute('y', '0');
    f.setAttribute('width', '100%'); f.setAttribute('height', '100%');
    f.setAttribute('color-interpolation-filters', 'sRGB');
    const sc = 38 * strength;
    f.innerHTML = `
      <feImage href="${map(rc.width, rc.height, r, band)}" x="0" y="0" width="${rc.width}" height="${rc.height}" preserveAspectRatio="none" result="m"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="${blur}" edgeMode="duplicate" result="b0"/>
      <feComponentTransfer in="b0" result="b"><feFuncA type="linear" slope="0" intercept="1"/></feComponentTransfer>
      <feDisplacementMap in="b" in2="m" scale="${sc}" xChannelSelector="R" yChannelSelector="G" result="dR"/>
      <feDisplacementMap in="b" in2="m" scale="${sc * 1.12}" xChannelSelector="R" yChannelSelector="G" result="dG"/>
      <feDisplacementMap in="b" in2="m" scale="${sc * 1.24}" xChannelSelector="R" yChannelSelector="G" result="dB"/>
      <feColorMatrix in="dR" type="matrix" values="1 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 1 0" result="r"/>
      <feColorMatrix in="dG" type="matrix" values="0 0 0 0 0  0 1 0 0 0  0 0 0 0 0  0 0 0 1 0" result="g"/>
      <feColorMatrix in="dB" type="matrix" values="0 0 0 0 0  0 0 0 0 0  0 0 1 0 0  0 0 0 1 0" result="bl"/>
      <feBlend in="r" in2="g" mode="screen" result="rg"/>
      <feBlend in="rg" in2="bl" mode="screen" result="rgb"/>
      <feColorMatrix in="rgb" type="saturate" values="1.45"/>`;
    ensureHost().appendChild(f);
    el.style.backdropFilter = `url(#${id})`;
    el.style.webkitBackdropFilter = `url(#${id})`;
  }
  window.applyLenses = function () { /* Flower 3: solid obsidian, no lensing */ };
  window.applyLensesGlass = function (root = document) {
    [...(root.matches && root.matches('.lens') ? [root] : []), ...root.querySelectorAll('.lens')].forEach((el) => { if (el.offsetParent !== null || getComputedStyle(el).position === 'fixed') apply(el); });
  };
})();
