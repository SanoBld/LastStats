// Press feedback, the app's M3PressRow: the button under the finger grows. In a connected group it takes
// its room from its neighbours, so the group keeps its width; alone, it swells a little (CSS, --press).
// A quick tap always plays the whole movement.
(function () {
  const GROUPS = '.project-actions, .gh-stats, .footer-buttons, .rel-filter, .color-modes, .nav-toggles, .cm-actions';
  const ALONE = '.contact-links a, .about-cta, .back-link, .help-external-link, .dl-option, .dl-rec, .dl-back, .cm-btn, .cm-sha, ' +
    '.rel-gh, .rel-more, .rel-toggle, .rel-asset, .rel-plat-sum, .cm-tr-btn, .color-random, .m3-carousel-btn, .film-play, .logo-live, .tab';
  const GROW = .15, GIVE = .18, HOLD = 160; // same shares as the app
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');

  // What a box holds keeps its size while the box moves: the text never wraps, so the row keeps its height.
  // Returns what undoes it and the room the box can give, its side padding (the text itself is never cut).
  function hold(c) {
    const box = c.matches('a, button') ? c : c.querySelector('a, button') || c;
    const oneLine = (node) => { const g = document.createRange(); g.selectNodeContents(node); return new Set([...g.getClientRects()].map((q) => Math.round(q.bottom / 6))).size <= 1; };
    const css = getComputedStyle(box), undo = [];
    const set = (el, prop, value) => { const old = el.style[prop]; el.style[prop] = value; undo.push(() => { el.style[prop] = old; }); };
    const kids = [...box.children].filter((k) => k.offsetWidth && getComputedStyle(k).position !== 'absolute');
    const sizes = kids.map((k) => [k.getBoundingClientRect().width, oneLine(k)]);
    const loose = [...box.childNodes].some((n) => n.nodeType === 3 && n.data.trim());
    const single = loose && oneLine(box);
    kids.forEach((k, i) => {
      if (k.tagName !== 'svg') set(k, 'width', sizes[i][0] + 'px');
      set(k, 'flexShrink', '0');
      if (sizes[i][1]) set(k, 'whiteSpace', 'nowrap');
    });
    if (single) set(box, 'whiteSpace', 'nowrap');
    // centred content can use both sides, content set at the start only the end side
    const column = css.flexDirection.startsWith('column');
    const centred = (css.display.includes('flex') ? (column ? css.alignItems : css.justifyContent) : css.textAlign) === 'center';
    const start = parseFloat(css.paddingInlineStart), end = parseFloat(css.paddingInlineEnd);
    return { room: Math.max(0, centred ? start + end - 12 : end - 4), undo: () => undo.forEach((f) => f()) };
  }

  // widths of the pressed child and of its neighbours on the same line
  function widen(child) {
    const row = [...child.parentElement.children].filter((c) => c.offsetWidth && Math.abs(c.offsetTop - child.offsetTop) < 4);
    const i = row.indexOf(child);
    const near = [row[i - 1], row[i + 1]].filter(Boolean);
    if (!near.length) return null;
    // layout width, without the zoom of the pressed box
    const widths = new Map(row.map((c) => { const w = parseFloat(getComputedStyle(c).width); return [c, Number.isFinite(w) && getComputedStyle(c).boxSizing === 'border-box' ? w : c.offsetWidth]; }));
    // a row on one line stays on one line, whatever the rounding of the widths
    const parent = child.parentElement, wrap = parent.style.flexWrap;
    const shown = [...parent.children].filter((c) => c.offsetWidth);
    const oneRow = row.length === shown.length;
    if (oneRow) parent.style.flexWrap = 'nowrap';
    // on several lines, the first box of a line keeps its width: smaller, it would jump to the line above
    const first = !oneRow && row[0] !== shown[0] ? row[0] : null;
    const held = new Map(row.map((c) => [c, hold(c)]));
    const want = Math.max(12, widths.get(child) * GROW) / near.length;
    let gain = 0;
    const target = new Map(widths);
    near.forEach((c) => { const g = c === first ? 0 : Math.min(want, widths.get(c) * GIVE, held.get(c).room); gain += g; target.set(c, widths.get(c) - g); });
    target.set(child, widths.get(child) + Math.max(0, gain - 1)); // 1 px spare: a full line never wraps
    row.forEach((c) => { c.style.flex = 'none'; c.style.width = widths.get(c) + 'px'; });
    void child.offsetWidth; // the widths above are the start of the movement
    row.forEach((c) => { c.classList.add('is-giving'); c.style.width = target.get(c) + 'px'; });
    return () => {
      row.forEach((c) => { c.style.width = widths.get(c) + 'px'; });
      setTimeout(() => {
        row.forEach((c) => { c.classList.remove('is-giving'); c.style.flex = c.style.width = ''; held.get(c).undo(); });
        parent.style.flexWrap = wrap;
      }, 380);
    };
  }

  let busy = null; // one group moves at a time: a second press while it springs back only changes shape
  document.addEventListener('pointerdown', (e) => {
    if (e.button > 0 || !e.target.closest) return;
    const group = e.target.closest(GROUPS);
    let el = group && e.target.closest('a, button');
    let child = el;
    while (child && child.parentElement !== group) child = child.parentElement;
    if (!el) el = e.target.closest(ALONE);
    if (!el || el.disabled) return;
    if (e.target.closest('.color-menu, .lang-menu') && group && group.matches('.nav-toggles')) return;

    el.classList.add('is-pressed');
    if (e.pointerType === 'touch' && navigator.vibrate && !reduced.matches) {
      try { navigator.vibrate(8); } catch (_) {} // a light tick under the finger (Android)
    }
    let back = null;
    if (child && !busy && !reduced.matches) {
      back = widen(child);
      if (back) { busy = child; el.classList.add('in-group'); }
    }
    const t0 = performance.now();
    const events = ['pointerup', 'pointercancel'];
    const release = () => {
      events.forEach((ev) => removeEventListener(ev, release));
      setTimeout(() => {
        el.classList.remove('is-pressed');
        if (!back) return;
        back();
        setTimeout(() => { el.classList.remove('in-group'); busy = null; }, 390);
      }, Math.max(0, HOLD - (performance.now() - t0)));
    };
    events.forEach((ev) => addEventListener(ev, release));
  });
})();


// Hero grid vibration: tiny buzz while the pointer moves over the header, a thump on press.
(function () {
  var grid = document.querySelector('.project-hero-grid');
  var head = grid && grid.parentElement;
  if (!head || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  var idle, px = 0, py = 0, queued = false;
  // the lit zone follows the pointer once per frame (each move repaints the masked grid)
  function paint() {
    queued = false;
    var r = grid.getBoundingClientRect();
    grid.style.setProperty('--mx', (px - r.left) + 'px');
    grid.style.setProperty('--my', (py - r.top) + 'px');
    if (!grid.classList.contains('is-press')) grid.classList.add('is-hover');
  }
  head.addEventListener('pointermove', function (e) {
    px = e.clientX; py = e.clientY;
    if (!queued) { queued = true; requestAnimationFrame(paint); }
  }, { passive: true });
  // the header's endless animations (background drift, grid glow, logo colours) stop while it is
  // scrolled out of sight, so they cost nothing on the rest of the page
  if ('IntersectionObserver' in window) {
    new IntersectionObserver(function (es) {
      head.classList.toggle('is-idle', !es[0].isIntersecting);
    }).observe(head);
  }
  head.addEventListener('pointerleave', function () { clearTimeout(idle); grid.classList.remove('is-hover'); });
  head.addEventListener('pointerdown', function (e) {
    var r = grid.getBoundingClientRect();
    grid.style.setProperty('--mx', (e.clientX - r.left) + 'px');
    grid.style.setProperty('--my', (e.clientY - r.top) + 'px');
    grid.classList.remove('is-hover', 'is-press');
    void grid.offsetWidth;
    grid.classList.add('is-press');
  });
  grid.addEventListener('animationend', function (e) { if (e.animationName === 'grid-flash') grid.classList.remove('is-press'); });
})();
