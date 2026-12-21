/* Flower 3 "Enchanted" chrome: the nav as a hotbar (number keys switch pages, the page name pops up
   above it like an item name), pixel icons, the obsidian texture and the End behind everything. */
(function () {
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  document.body.style.setProperty('--obsTex', `url(${PIX.obsidian()})`);

  const ICON = { home: 'home', mods: 'mods', modrinth: 'compass', wardrobe: 'shirt', server: 'server', settings: 'gear' };
  const NAME = { home: 'Home', mods: 'Mods', modrinth: 'Modrinth', wardrobe: 'Wardrobe', server: 'Server', settings: 'Settings' };
  const nav = $('#nav');
  const slots = $$('button', nav).filter((b) => ICON[b.dataset.page]);
  slots.forEach((b, i) => {
    b.insertAdjacentHTML('afterbegin', `<span class="k">${i + 1}</span><img class="pix" alt="" src="${PIX.img(ICON[b.dataset.page], 3)}">`);
    b.title = NAME[b.dataset.page];
  });

  const label = document.createElement('div');
  label.className = 'hotname';
  document.body.appendChild(label);
  let timer;
  function showName() {
    const cur = slots.find((b) => b.hasAttribute('aria-current'));
    if (!cur) return;
    label.textContent = NAME[cur.dataset.page];
    label.classList.remove('fade');
    clearTimeout(timer);
    timer = setTimeout(() => label.classList.add('fade'), 30);
  }
  new MutationObserver(showName).observe(nav, { subtree: true, attributes: true, attributeFilter: ['aria-current'] });
  showName();

  document.addEventListener('keydown', (e) => {
    if (e.ctrlKey || e.metaKey || e.altKey) return;
    const t = e.target;
    if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.tagName === 'SELECT' || t.isContentEditable)) return;
    if ($$('.overlay.on').length) return;
    const n = parseInt(e.key, 10);
    if (n >= 1 && n <= slots.length) { slots[n - 1].click(); e.preventDefault(); }
  });
  // scroll wheel over the hotbar cycles pages, like in game
  nav.addEventListener('wheel', (e) => {
    const i = slots.findIndex((b) => b.hasAttribute('aria-current'));
    const next = (i + (e.deltaY > 0 ? 1 : -1) + slots.length) % slots.length;
    slots[next].click();
    e.preventDefault();
  }, { passive: false });

  // pixel flower in the brand, version tag
  const mark = $('#mark');
  if (mark) mark.innerHTML = `<img alt="" src="${PIX.img('flower', 3)}">`;
  const ver = $('.brand .ver');
  if (ver) ver.textContent = '3.0';
})();
document.querySelectorAll('canvas.endprev').forEach((c) => window.FlowerBG && FlowerBG.mount(c, 'end'));
