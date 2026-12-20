/* Shared helpers for the Flower 2.0 mockups: icons, pixel faces, motion. */
(function () {
  const P = {
    home: 'M4 11l8-7 8 7v9h-5v-6H9v6H4z', stack: 'M12 4l8 4-8 4-8-4zM4 12l8 4 8-4M4 16l8 4 8-4',
    mods: 'M9 4h3a2 2 0 1 1 4 0h3v5a2 2 0 1 1 0 4v6h-5a2 2 0 1 0-4 0H5v-6a2 2 0 1 0 0-4V4z',
    shirt: 'M8 4l4 2 4-2 4 3-2 4-2-1v10H8V10l-2 1-2-4z', server: 'M4 5h16v5H4zM4 14h16v5H4zM8 7.5h.01M8 16.5h.01',
    gear: 'M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9L7 7M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1',
    play: 'M8 5v14l11-7z', check: 'M5 12l5 5 9-10', chev: 'M6 9l6 6 6-6', right: 'M9 6l6 6-6 6', plus: 'M12 5v14M5 12h14',
    search: 'M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-4-4', folder: 'M3 6h6l2 2h10v11H3z', bolt: 'M13 2L4 14h7l-1 8 9-12h-7z',
    globe: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18',
    users: 'M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM2 21c0-4 3-6 7-6s7 2 7 6M17 11a3 3 0 1 0 0-6M22 21c0-3-2-5-5-5.5',
    cpu: 'M7 7h10v10H7zM10 2v3M14 2v3M10 19v3M14 19v3M2 10h3M2 14h3M19 10h3M19 14h3', shield: 'M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z',
    palette: 'M12 3a9 9 0 1 0 0 18c1 0 1.5-.7 1.5-1.5 0-1.2-1-1.5-1-2.5 0-.8.7-1.5 1.5-1.5H17a4 4 0 0 0 4-4c0-4.7-4-8.5-9-8.5zM7.5 11h.01M10 7h.01M15 7.5h.01',
    x: 'M6 6l12 12M18 6L6 18', clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2',
    spark: 'M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z', refresh: 'M20 11a8 8 0 0 0-14-5l-2 2M4 4v4h4M4 13a8 8 0 0 0 14 5l2-2M20 20v-4h-4',
    download: 'M12 4v11M7 10l5 5 5-5M5 20h14', term: 'M4 5h16v14H4zM7 9l3 3-3 3M12 15h5', image: 'M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4M15 9h.01',
    trophy: 'M8 4h8v5a4 4 0 0 1-8 0zM8 6H5a3 3 0 0 0 3 4M16 6h3a3 3 0 0 1-3 4M12 13v4M8 20h8', exit: 'M10 4H5v16h5M14 8l4 4-4 4M18 12H9',
    lan: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM8 12h8M12 8v8', chat: 'M4 5h16v11H9l-5 4z', key: 'M8 14a4 4 0 1 1 3-6.7L20 7v3h-2v2h-3l-1.3 1.3A4 4 0 0 1 8 14z',
    eye: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z', mouse: 'M12 3a6 6 0 0 0-6 6v6a6 6 0 0 0 12 0V9a6 6 0 0 0-6-6zM12 7v4',
    sound: 'M4 9h4l5-4v14l-5-4H4zM17 9a4 4 0 0 1 0 6M19.5 6.5a8 8 0 0 1 0 11', drag: 'M9 5h.01M15 5h.01M9 12h.01M15 12h.01M9 19h.01M15 19h.01',
    compass: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM15.6 8.4l-2.1 5.1-5.1 2.1 2.1-5.1z', heart: 'M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z', link: 'M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1',
  };
  window.ico = (n, cls = '') => `<svg class="ico ${n === 'play' ? 'f' : ''} ${cls}" viewBox="0 0 24 24"><path d="${P[n]}"/></svg>`;
  let fmN = 0;
  window.flowerMark = (s = 22) => { const id = 'fm' + (fmN++); return `<svg width="${s}" height="${s}" viewBox="0 0 24 24">${[0, 72, 144, 216, 288].map((a) => `<ellipse cx="12" cy="6.4" rx="3.6" ry="5" fill="url(#${id})" transform="rotate(${a} 12 12)"/>`).join('')}<circle cx="12" cy="12" r="2.6" fill="#ffe7a6"/><defs><linearGradient id="${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffd1e3"/><stop offset="1" stop-color="#ff6fa3"/></linearGradient></defs></svg>`; };

  // 8x8 pixel faces
  const SK = ['#e0ab84', '#c68863', '#8d5a3b', '#f1c9a5', '#b07b57'], HR = ['#5e3f2c', '#2b2230', '#d9a35a', '#a83d3d', '#e6e2da', '#3c5a99'];
  window.drawFace = function (c, seed) {
    c.width = 8; c.height = 8; const g = c.getContext('2d');
    const r = (k) => { const s = Math.sin(seed * 91.7 + k * 13.3) * 4373.1; return s - Math.floor(s); };
    const sk = SK[Math.floor(r(1) * SK.length)], hr = HR[Math.floor(r(2) * HR.length)];
    g.fillStyle = sk; g.fillRect(0, 0, 8, 8); g.fillStyle = hr; g.fillRect(0, 0, 8, 2 + Math.floor(r(3) * 2)); g.fillRect(0, 0, 1, 4); g.fillRect(7, 0, 1, 4);
    g.fillStyle = '#fff'; g.fillRect(1, 4, 2, 1); g.fillRect(5, 4, 2, 1); g.fillStyle = ['#3a6fd8', '#3b2a20', '#2f8f5a'][Math.floor(r(4) * 3)]; g.fillRect(2, 4, 1, 1); g.fillRect(5, 4, 1, 1);
    g.fillStyle = 'rgba(120,60,50,.7)'; g.fillRect(3, 6, 2, 1);
  };
  window.faces = (root = document) => root.querySelectorAll('canvas.face[data-seed]').forEach((c) => drawFace(c, +c.dataset.seed));

  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const UI = (window.UI = {});
  document.addEventListener('pointermove', (e) => {
    document.querySelectorAll('.lg').forEach((g) => { const r = g.getBoundingClientRect(); g.style.setProperty('--mx', e.clientX - r.left + 'px'); g.style.setProperty('--my', e.clientY - r.top + 'px'); });
    const bg = document.querySelector('canvas.bg');
    if (bg && !reduce) bg.style.transform = `translate(${(e.clientX / innerWidth - 0.5) * -12}px,${(e.clientY / innerHeight - 0.5) * -8}px)`;
  });
  document.addEventListener('pointerdown', (e) => {
    const el = e.target.closest('.btn,.press,.toggle,.seg button,.navcap button,.lg.rose');
    if (!el || reduce) return;
    el.classList.remove('squish'); void el.offsetWidth; el.classList.add('squish');
    el.addEventListener('animationend', () => el.classList.remove('squish'), { once: true });
  });
  document.addEventListener('click', (e) => { const t = e.target.closest('.toggle'); if (t) t.classList.toggle('on'); });
  // horizontal droplet in a capsule nav
  UI.drop = function (nav) {
    if (!nav) return;
    let d = nav.querySelector('.drop'); if (!d) { d = document.createElement('i'); d.className = 'drop'; nav.prepend(d); }
    const cur = nav.querySelector('[aria-current]'); if (!cur) return;
    const was = d.style.left;
    d.style.left = cur.offsetLeft + 'px'; d.style.width = cur.offsetWidth + 'px'; d.style.top = cur.offsetTop + 'px'; d.style.height = cur.offsetHeight + 'px';
    if (was && was !== d.style.left && !reduce) { d.classList.remove('go'); void d.offsetWidth; d.classList.add('go'); }
  };
  UI.segs = function (root = document) {
    root.querySelectorAll('.seg').forEach((seg) => {
      if (!seg.offsetParent) return;
      let ind = seg.querySelector('.ind'); if (!ind) { ind = document.createElement('span'); ind.className = 'ind'; seg.prepend(ind); }
      const place = () => { const b = seg.querySelector('button[aria-pressed="true"]'); if (b) { ind.style.left = b.offsetLeft + 'px'; ind.style.width = b.offsetWidth + 'px'; } };
      place();
      if (!seg.dataset.w) { seg.dataset.w = 1; seg.querySelectorAll('button').forEach((b) => b.addEventListener('click', () => { seg.querySelectorAll('button').forEach((x) => x.setAttribute('aria-pressed', x === b)); place(); })); }
    });
  };
  UI.count = function (root = document) {
    root.querySelectorAll('[data-count]').forEach((el) => {
      const to = parseFloat(el.dataset.count), dec = (el.dataset.count.split('.')[1] || '').length, t0 = performance.now();
      const fmt = (v) => (el.dataset.pre || '') + (dec ? v.toFixed(dec) : Math.round(v).toLocaleString('en-US')) + (el.dataset.post || '');
      if (reduce) { el.textContent = fmt(to); return; }
      const step = (t) => { const k = Math.min(1, (t - t0) / 1100); el.textContent = fmt(to * (1 - Math.pow(1 - k, 3))); if (k < 1) requestAnimationFrame(step); };
      requestAnimationFrame(step);
    });
  };
  UI.pour = function (root) {
    if (reduce || !root) return;
    const items = [...root.querySelectorAll('.lg,.pourme')].filter((el) => !el.parentElement.closest('.lg'));
    items.slice(0, 28).forEach((el, i) => {
      el.classList.remove('pour'); void el.offsetWidth; el.style.animationDelay = i * 50 + 'ms'; el.classList.add('pour');
      el.addEventListener('animationend', () => { el.classList.remove('pour'); el.style.animationDelay = ''; if (window.applyLenses) applyLenses(el); }, { once: true });
    });
  };
  UI.toast = function (html, ms = 5000) {
    const t = document.createElement('div'); t.className = 'toast lg pill'; t.innerHTML = html + '<i class="tb"></i>';
    document.body.appendChild(t); requestAnimationFrame(() => requestAnimationFrame(() => t.classList.add('on')));
    setTimeout(() => { t.classList.remove('on'); setTimeout(() => t.remove(), 700); }, ms);
  };
})();
