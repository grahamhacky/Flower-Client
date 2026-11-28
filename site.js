/* Flower Client website: the launcher's ASCII bloom (bloom.js), the latest download, and the page bits. */
(function () {
  'use strict';
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var REPO = 'grahamhacky/Flower-Client';
  var reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var body = document.body;

  /* ---------- the ASCII flower (same code as the launcher) ---------- */
  var bloom = null;
  function narrow() { return window.innerWidth < 900; }
  function homeSpot() { return narrow() ? { x: 0.5, y: 0.25, size: 0.3 } : { x: 0.71, y: 0.47, size: 0.34 }; }
  function awaySpot() { return narrow() ? { x: 0.5, y: 0.2, size: 0.26 } : { x: 0.82, y: 0.55, size: 0.3 }; }
  var revealed = false;
  function reveal() { if (revealed) return; revealed = true; body.classList.remove('intro'); }
  try {
    if (window.FlowerBloom) {
      bloom = new window.FlowerBloom($('#bloom'));
      var s = homeSpot();
      bloom.anchor = bloom.anchorFrom = bloom.anchorTo = { x: s.x, y: s.y, size: s.size };
      bloom.setTheme('auto');
      bloom.onBloomed = reveal;
      // the character grid is measured in JetBrains Mono, so re-measure once the font has loaded
      if (document.fonts && document.fonts.ready) document.fonts.ready.then(function () { bloom.resize(); });
      setTimeout(function () { bloom.bloom(); }, reduced ? 0 : 500);
    }
  } catch (e) { bloom = null; }
  // never keep the page hidden: show it early if the bloom is slow, missing or motion is reduced
  setTimeout(reveal, reduced || !bloom ? 0 : 2600);

  // seasonal looks, like the launcher's Bloom picker
  var seg = $('#seasons');
  if (bloom && seg && window.FlowerBloom.THEMES) {
    var autoKey = window.FlowerBloom.seasonFor();
    var opts = [['auto', 'Auto · ' + window.FlowerBloom.THEMES[autoKey]]].concat(Object.keys(window.FlowerBloom.THEMES).map(function (k) { return [k, window.FlowerBloom.THEMES[k]]; }));
    seg.innerHTML = opts.map(function (o) { return '<button type="button" role="radio" aria-checked="' + (o[0] === 'auto') + '" data-theme="' + o[0] + '">' + o[1] + '</button>'; }).join('');
    seg.addEventListener('click', function (e) {
      var b = e.target.closest('button'); if (!b) return;
      $$('button', seg).forEach(function (x) { x.setAttribute('aria-checked', x === b ? 'true' : 'false'); });
      bloom.setTheme(b.getAttribute('data-theme'));
      bloom.bloomDur = 3200;
      bloom.bloom();
    });
  } else if (seg) { seg.parentNode.hidden = true; }

  // scrolling: the flower drifts aside and the veil darkens it behind the content
  var top = $('.top'), hero = $('.hero'), away = false;
  function onScroll() {
    var y = window.scrollY, h = hero.offsetHeight;
    top.classList.toggle('scrolled', y > 20);
    var v = Math.max(0, Math.min(1, (y - h * 0.25) / (h * 0.6)));
    document.documentElement.style.setProperty('--veil', v.toFixed(3));
    if (!bloom) return;
    var shouldAway = y > h * 0.45;
    if (shouldAway !== away) { away = shouldAway; var p = away ? awaySpot() : homeSpot(); bloom.moveTo(p.x, p.y, p.size, 1300); }
  }
  window.addEventListener('scroll', onScroll, { passive: true });
  window.addEventListener('resize', function () { if (!bloom) return; var p = away ? awaySpot() : homeSpot(); bloom.moveTo(p.x, p.y, p.size, 600); });
  onScroll();

  // pressing Download does what Play does in the launcher: the flower scatters, then grows back
  $$('[data-dl]').forEach(function (a) {
    a.addEventListener('click', function () {
      if (a.getAttribute('href').charAt(0) === '#') return;
      if (!bloom || bloom.state === 'scattering' || bloom.state === 'gone') return;
      bloom.scatter();
      setTimeout(function () { bloom.bloomDur = 3200; bloom.bloom(); }, 3400);
    });
  });

  /* ---------- always link the newest installer ---------- */
  function mb(n) { return Math.round(n / 1048576) + ' MB'; }
  if (window.fetch) {
    fetch('https://api.github.com/repos/' + REPO + '/releases/latest', { headers: { Accept: 'application/vnd.github+json' } })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (rel) {
        if (!rel || !rel.assets) return;
        var exe = rel.assets.filter(function (x) { return /\.exe$/i.test(x.name); })[0];
        if (!exe) return;
        $$('[data-dl]').forEach(function (a) { if (a.getAttribute('href').charAt(0) !== '#') a.href = exe.browser_download_url; });
        $$('[data-dl-sub]').forEach(function (el) { el.textContent = rel.tag_name + ' · Windows · ' + mb(exe.size); });
      })
      .catch(function () { /* keep the built-in v1.1.0 link */ });
  }

  /* ---------- HUD module preview (the launcher's module list) ---------- */
  var MODULES = [
    ['FPS', 'Frames per second', true, 'HUD'],
    ['CPS', 'Clicks per second (left | right)', true, 'HUD'],
    ['Keystrokes', 'WASD, mouse and space display', true, 'HUD'],
    ['Coordinates', 'XYZ position and biome', true, 'HUD'],
    ['Armor Status', 'Armor and held item durability', true, 'HUD'],
    ['Potion Effects', 'Active effects with time left', true, 'HUD'],
    ['Ping', 'Latency to the server', true, 'HUD'],
    ['Direction', 'Compass heading', false, 'HUD'],
    ['Clock', 'Real-world time', false, 'HUD'],
    ['Speed', 'Horizontal blocks per second', false, 'HUD'],
    ['Zoom', 'Hold C to zoom, scroll to adjust', true, 'Utility'],
    ['Toggle Sprint', 'Always sprint when walking forward', false, 'Utility'],
    ['Biome Tint', "HUD accent follows the biome you're in", true, 'Utility'],
    ['Discord Presence', 'Show Flower Client on your Discord profile', false, 'Utility']
  ];
  var list = $('#mods'), cat = 'HUD';
  function drawMods() {
    list.innerHTML = MODULES.map(function (m, i) {
      if (m[3] !== cat) return '';
      return '<li class="' + (m[2] ? 'on' : '') + '" data-i="' + i + '" role="checkbox" aria-checked="' + m[2] + '" tabindex="0"><span class="box">' + (m[2] ? '[✿]' : '[ ]') + '</span><span><span class="nm">' + m[0] + '</span><span class="ds">' + m[1] + '</span></span></li>';
    }).join('');
  }
  if (list) {
    drawMods();
    function toggle(li) { var m = MODULES[+li.getAttribute('data-i')]; m[2] = !m[2]; drawMods(); var again = $('[data-i="' + li.getAttribute('data-i') + '"]', list); if (again) again.focus(); }
    list.addEventListener('click', function (e) { var li = e.target.closest('li'); if (li) toggle(li); });
    list.addEventListener('keydown', function (e) { var li = e.target.closest('li'); if (li && (e.key === ' ' || e.key === 'Enter')) { e.preventDefault(); toggle(li); } });
    $$('.term-tabs button').forEach(function (b) {
      b.addEventListener('click', function () { cat = b.getAttribute('data-cat'); $$('.term-tabs button').forEach(function (x) { x.setAttribute('aria-selected', x === b ? 'true' : 'false'); }); drawMods(); });
    });
  }

  /* ---------- versions (launcher/src/versions.js) ---------- */
  var VERSIONS = [['1.21.4'], ['1.21.3'], ['1.21.1', 1, 1], ['1.21', 1], ['1.20.6'], ['1.20.4'], ['1.20.1'], ['1.19.4'], ['1.19.2'], ['1.18.2'], ['1.17.1'], ['1.16.5']];
  var vers = $('#vers');
  if (vers) vers.innerHTML = VERSIONS.map(function (v) {
    return '<div class="ver' + (v[2] ? ' rec' : '') + '"><b>' + v[0] + '</b>' + (v[2] ? '<span class="tag gold">Recommended</span>' : '') + (v[1] ? '<span class="tag">Flower HUD</span>' : '<span class="tag dim">Perf only</span>') + '</div>';
  }).join('');

  /* ---------- coming soon: a little ASCII sprout that grows into a flower ---------- */
  var sprout = $('[data-sprout]');
  if (sprout) {
    var FRAMES = [["", "", "", "", "", "", "", "", "", "", "", "        <l>,</l>", "        <l>|</l>", "  <d>~~~~~~~~~~~~~</d>"], ["", "", "", "", "", "", "", "", "", "        <l>.</l>", "       <l>\\|</l>", "        <l>|/</l>", "        <l>|</l>", "  <d>~~~~~~~~~~~~~</d>"], ["", "", "", "", "", "", "", "        <p>o</p>", "       <l>(|)</l>", "        <l>|</l>", "     <l>\\  |  /</l>", "      <l>\\_|_/</l>", "        <l>|</l>", "  <d>~~~~~~~~~~~~~</d>"], ["", "", "", "", "", "", "      .---.", "     ( <p>@@@</p> )", "      '---'", "        <l>|</l>", "     <l>\\  |  /</l>", "      <l>\\_|_/</l>", "        <l>|</l>", "  <d>~~~~~~~~~~~~~</d>"], ["", "", "     .-~~~-.", "   .'  ___  '.", "  (  .'<p>@@@</p>'.  )", " (  ( <p>@@@@@</p> )  )", "  (  '.<p>@@@</p>.'  )", "   '.  ---  .'", "     '-._.-'", "        <l>|</l>", "     <l>\\  |  /</l>", "      <l>\\_|_/</l>", "        <l>|</l>", "  <d>~~~~~~~~~~~~~</d>"]];
    function paint(f) {
      sprout.innerHTML = FRAMES[f].map(function (line) { return line.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/&lt;(\/?)(l|p|d)>/g, function (m, c, t) { return c ? '</span>' : '<span class="' + t + '">'; }); }).join('\n');
    }
    var last = FRAMES.length - 1;
    paint(reduced ? last : 0);
    if (!reduced && 'IntersectionObserver' in window) {
      var grown = false;
      new IntersectionObserver(function (es) {
        if (!es[0].isIntersecting || grown) return; grown = true;
        var f = 0; (function step() { paint(f); if (f++ < last) setTimeout(step, 420); })();
      }, { threshold: 0.5 }).observe(sprout);
    } else paint(last);
  }

  /* ---------- scroll reveals + active nav ---------- */
  if ('IntersectionObserver' in window && !reduced) {
    var io = new IntersectionObserver(function (es) { es.forEach(function (e) { if (e.isIntersecting) { e.target.classList.add('in'); io.unobserve(e.target); } }); }, { threshold: 0.12 });
    $$('.reveal').forEach(function (el, i) { el.style.setProperty('--d', (i % 3) * 0.08 + 's'); io.observe(el); });
    var links = $$('.links a');
    var so = new IntersectionObserver(function (es) {
      es.forEach(function (e) { if (e.isIntersecting) links.forEach(function (a) { a.classList.toggle('on', a.getAttribute('href') === '#' + e.target.id); }); });
    }, { rootMargin: '-45% 0px -50% 0px' });
    $$('main section[id]').forEach(function (s) { so.observe(s); });
  } else {
    $$('.reveal').forEach(function (el) { el.classList.add('in'); });
  }
})();
