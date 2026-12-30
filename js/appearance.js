// One "Appearance" button in the tab bar opens a sheet with the theme, the colours and the language.
// It sits under the thumb on a phone (bottom sheet) and under the bar on a computer. The colour
// picker and the language list are the ones built by palette.js and i18n.js, moved into the sheet.
onPage(() => {
  const bar = document.querySelector('.tabbar');
  const tools = document.querySelector('.nav-toggles');
  if (!bar || !tools) return;
  const t = (k) => (window.i18n ? i18n.t(k) : k);
  const el = (html) => { const d = document.createElement('div'); d.innerHTML = html; return d.firstChild; };

  const open = el('<button type="button" class="tab-more md-ripple" aria-haspopup="dialog" aria-expanded="false"><span class="ms" aria-hidden="true">tune</span></button>');
  bar.appendChild(open);

  const modes = [['light', 'light_mode'], ['dark', 'dark_mode'], ['auto', 'brightness_auto']];
  const wrap = el('<div class="sheet-wrap" hidden><div class="sheet-scrim"></div>' +
    '<div class="sheet" role="dialog" aria-modal="true" aria-labelledby="sheet-title" tabindex="-1">' +
      '<div class="sheet-grip" aria-hidden="true"></div>' +
      '<div class="sheet-head"><h2 id="sheet-title" data-i18n="ap.title"></h2>' +
        '<button type="button" class="sheet-close md-ripple"><span class="ms" aria-hidden="true">close</span></button></div>' +
      '<div class="sheet-body">' +
        '<h3 data-i18n="ap.theme"></h3><div class="sheet-seg" role="radiogroup">' +
          modes.map(([m, ic]) => `<button type="button" role="radio" data-mode="${m}" class="md-ripple"><span class="ms" aria-hidden="true">${ic}</span><span data-i18n="ap.${m}"></span></button>`).join('') +
        '</div>' +
        '<h3 data-i18n="ap.colors"></h3><div class="sheet-colors"></div>' +
        '<h3 data-i18n="ap.lang"></h3><div class="sheet-langs"></div>' +
      '</div></div></div>');
  document.body.appendChild(wrap);
  const sheet = wrap.querySelector('.sheet');

  const colors = tools.querySelector('.color-menu');
  if (colors) wrap.querySelector('.sheet-colors').appendChild(colors);
  const langs = tools.querySelector('.lang-menu');
  if (langs) wrap.querySelector('.sheet-langs').appendChild(langs);
  tools.closest('.nav').hidden = true;

  function texts() {
    wrap.querySelectorAll('[data-i18n]').forEach((n) => { n.textContent = t(n.dataset.i18n); });
    open.setAttribute('aria-label', t('ap.title'));
    open.title = t('ap.title');
    wrap.querySelector('.sheet-close').setAttribute('aria-label', t('ap.close'));
  }
  function marks() {
    const now = window.LSTheme ? LSTheme.get() : 'auto';
    wrap.querySelectorAll('[data-mode]').forEach((b) => {
      b.setAttribute('aria-checked', b.dataset.mode === now);
      b.classList.toggle('is-active', b.dataset.mode === now);
    });
  }

  let timer = 0;
  function show() {
    clearTimeout(timer);
    wrap.hidden = false;
    marks();
    void sheet.offsetWidth; // start the slide from the closed position
    wrap.classList.add('is-open');
    open.setAttribute('aria-expanded', 'true');
    document.documentElement.classList.add('sheet-lock');
    sheet.focus({ preventScroll: true });
  }
  function hide() {
    if (!wrap.classList.contains('is-open')) return;
    wrap.classList.remove('is-open');
    sheet.style.translate = '';
    open.setAttribute('aria-expanded', 'false');
    document.documentElement.classList.remove('sheet-lock');
    timer = setTimeout(() => { wrap.hidden = true; }, 300);
    open.focus({ preventScroll: true });
  }
  open.addEventListener('click', show);
  wrap.querySelector('.sheet-scrim').addEventListener('click', hide);
  wrap.querySelector('.sheet-close').addEventListener('click', hide);
  document.addEventListener('keydown', (e) => {
    if (!wrap.classList.contains('is-open')) return;
    if (e.key === 'Escape') hide();
    if (e.key !== 'Tab') return; // keep the keyboard inside the sheet
    const f = [...sheet.querySelectorAll('button, input')].filter((n) => n.offsetParent);
    const last = f[f.length - 1];
    if (e.shiftKey && (document.activeElement === f[0] || document.activeElement === sheet)) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); f[0].focus(); }
  });
  wrap.querySelectorAll('[data-mode]').forEach((b) => b.addEventListener('click', () => {
    if (!window.LSTheme) return;
    LSTheme.set(b.dataset.mode);
    wrap.querySelectorAll('[data-mode]').forEach((o) => { o.classList.toggle('is-active', o === b); o.setAttribute('aria-checked', o === b); });
  }));

  // swipe the sheet down to close it (phones)
  let y0 = null, dy = 0;
  [wrap.querySelector('.sheet-grip'), wrap.querySelector('.sheet-head')].forEach((h) => {
    h.addEventListener('pointerdown', (e) => { if (matchMedia('(max-width: 699px)').matches && !e.target.closest('button')) { y0 = e.clientY; dy = 0; h.setPointerCapture(e.pointerId); } });
    h.addEventListener('pointermove', (e) => { if (y0 === null) return; dy = Math.max(0, e.clientY - y0); sheet.style.translate = `0 ${dy}px`; });
    const end = () => { if (y0 === null) return; y0 = null; if (dy > 90) hide(); else sheet.style.translate = ''; };
    h.addEventListener('pointerup', end);
    h.addEventListener('pointercancel', end);
  });

  texts();
  if (window.i18n) i18n.onChange(texts);
});
