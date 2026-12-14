// Material 3 colours of the site, the very same as the app's.
// The schemes come from js/palette-data.js, generated from the app's colour code
// (tools/site-palette/run.sh): same hues, same styles, same contrast in light and dark.
// The accent hue is random on every load unless the visitor picks one.
(function () {
  const KEY = 'accent-hue';          // saved on this browser (localStorage)
  const SKEY = 'accent-hue-session'; // chosen but not saved: kept for this tab only
  const MKEY = 'accent-mode'; // colour style, the app's names: mono | tinted | vivid | classic | expressive
  const STYLES = ['mono', 'tinted', 'vivid', 'classic', 'expressive'];
  const rdMode = (st) => {
    try {
      let v = st.getItem(MKEY);
      if (v === 'multi') v = 'classic'; // older choice
      return STYLES.indexOf(v) >= 0 ? v : null;
    } catch (e) { return null; }
  };
  let mode = rdMode(localStorage) || rdMode(sessionStorage) || 'mono';
  // Look of the whole site, as in the app (Appearance > Interface style): material | nothing
  const UKEY = 'ui-style';
  const rdUi = (st) => { try { const v = st.getItem(UKEY); return v === 'material' || v === 'nothing' ? v : null; } catch (e) { return null; } };
  let ui = rdUi(localStorage) || rdUi(sessionStorage) || 'material';
  // Nothing colours, as Nothing OS 5.0: 'classic' (black, white, red) or 'tint' (the picked hue tints accent and background)
  const NKEY = 'nothing-color';
  const rdNc = (st) => { try { const v = st.getItem(NKEY); return v === 'classic' || v === 'tint' ? v : null; } catch (e) { return null; } };
  let ncol = rdNc(localStorage) || rdNc(sessionStorage) || 'classic';
  document.documentElement.setAttribute('data-ui', ui);
  const rnd = () => Math.floor(Math.random() * 360);
  const read = (st, k) => { try { const v = parseInt(st.getItem(k), 10); return v >= 0 && v <= 360 ? v : null; } catch (e) { return null; } };
  const savedHue = read(localStorage, KEY);
  // "Random" is a real switch. ON: a new color at every refresh (F5), kept while navigating
  // between the pages of the site (stored for the tab). OFF: the color the visitor picked.
  const RKEY = 'accent-random';
  const rdFlag = (st) => { try { const v = st.getItem(RKEY); return v === '1' ? true : v === '0' ? false : null; } catch (e) { return null; } };
  let randomOn = rdFlag(localStorage);
  if (randomOn === null) randomOn = rdFlag(sessionStorage);
  if (randomOn === null) randomOn = savedHue === null; // new visitor: random
  let navType = 'navigate';
  try { navType = performance.getEntriesByType('navigation')[0].type; } catch (e) {}
  const sess = read(sessionStorage, SKEY);
  let hue;
  if (randomOn) {
    if (sess !== null && navType !== 'reload') hue = sess;
    else { hue = rnd(); try { sessionStorage.setItem(SKEY, hue); } catch (e) {} }
  } else {
    hue = savedHue !== null ? savedHue : (sess !== null ? sess : rnd());
  }
  const st = document.createElement('style');
  document.head.appendChild(st);

  // Logo follows the accent hue: the coloured logo whose hue is closest to the chosen color.
  const LOGOS = {"google":0,"google_rose":353,"google_orange":33,"google_yellow":38,"google_lime":113,"google_green":145,"google_turquoise":173,"google_cyan":193,"google_blue":223,"google_violet":273,"google_magenta":313};
  // Colours of each logo's gradient (top, middle and bottom of the tall bar, end of the right bar):
  // the big title of the home page is painted with them, so both look the same
  const LOGO_COLORS = {"google":["#fe7c8d","#ee5b57","#d27957","#ffba2f"],"google_rose":["#ff7e99","#fa576d","#f29287","#e3b48c"],"google_orange":["#ffb97e","#faae57","#f2d987","#d8e38c"],"google_yellow":["#ffd857","#ffba31","#ff9823","#ff9700"],"google_lime":["#9aff7e","#6dfa57","#87f292","#8ce3b3"],"google_green":["#6ad398","#39b969","#65b573","#acc94a"],"google_turquoise":["#7effe4","#57fae4","#87e7f2","#8cbbe3"],"google_cyan":["#7ef0ff","#57d9fa","#87c3f2","#8c9fe3"],"google_blue":["#7eafff","#5788fa","#878ef2","#a58ce3"],"google_violet":["#b97eff","#ae57fa","#d987f2","#e38cd9"],"google_magenta":["#ff7eef","#fa57d9","#f287c3","#e38c9e"]};
  function setLogo(hue) {
    let best = 'google_blue', bd = 999;
    for (const k in LOGOS) { const d = Math.abs(LOGOS[k] - hue), dd = Math.min(d, 360 - d); if (dd < bd) { bd = dd; best = k; } }
    document.querySelectorAll('img.app-logo').forEach((im) => { const s = 'assets/img/logo/' + best + '.png'; if (im.getAttribute('src') !== s) im.setAttribute('src', s); if (im.parentElement) im.parentElement.style.setProperty('--logo-src', 'url("' + im.src + '")'); });
    (LOGO_COLORS[best] || []).forEach((c, i) => document.documentElement.style.setProperty('--logo-c' + (i + 1), c));
  }

  document.addEventListener('DOMContentLoaded', () => setLogo(hue));

  const P = window.LS_PALETTE;
  // Scheme of a hue for the current style: the nearest of the generated ones (every 10 degrees)
  function scheme(h, style, dark) {
    const list = P.s[style || mode][dark ? 'dark' : 'light'];
    const raw = list[Math.round(((h % 360) + 360) % 360 / P.step) % list.length];
    const o = {};
    P.roles.forEach((r, i) => { o[r] = '#' + raw.substr(i * 6, 6); });
    o.shadow = '#000000';
    return o;
  }
  const swatch = (h) => scheme(h, 'mono', false).primary;

  // Each style gets its own character on every page of the site. The schemes above are the app's,
  // but the site draws most of its surfaces with the neutral and secondary roles, which barely move
  // between styles. So, from the colours of the style itself:
  //  - mono (tone on tone): calm, as it comes;
  //  - tinted (immersive): the page and every block are washed with the accent;
  //  - vivid: tonal buttons, chips and blocks take a deeper, more saturated accent;
  //  - classic: neutral surfaces, the accent only where it matters (left as it comes);
  //  - expressive: the second hue of the style (tertiary) takes the place of the secondary
  //    colour, so buttons, chips and blocks show both hues.
  // The "on" colours are kept or swapped with their container, so text stays readable.
  const hx = (c) => [1, 3, 5].map((i) => parseInt(c.substr(i, 2), 16));
  const mix = (a, b, t) => { const x = hx(a), y = hx(b); return '#' + x.map((v, i) => Math.round(v + (y[i] - v) * t).toString(16).padStart(2, '0')).join(''); };
  function tune(o, style, dark) {
    const pc = o['primary-container'];
    if (style === 'tinted') {
      const k = dark ? 1.1 : 1;
      o.background = o.surface = mix(o.background, pc, .5 * k);
      [['surface-container-lowest', .45], ['surface-container-low', .6], ['surface-container', .7], ['surface-container-high', .8], ['surface-container-highest', .9]]
        .forEach(([r, t]) => { o[r] = mix(o[r], pc, Math.min(.92, t * k)); });
      // the blocks drawn with the primary container step a little deeper, so they still stand out
      o['primary-container'] = mix(pc, o.primary, dark ? .18 : .12);
    } else if (style === 'vivid') {
      o['secondary-container'] = mix(pc, o.primary, dark ? .25 : .18);
      o['on-secondary-container'] = o['on-primary-container'];
      ['surface-container-high', 'surface-container-highest'].forEach((r) => { o[r] = mix(o[r], pc, .35); });
      o['surface-container-low'] = mix(o['surface-container-low'], pc, .2);
    } else if (style === 'expressive') {
      o['secondary-container'] = o['tertiary-container'];
      o['on-secondary-container'] = o['on-tertiary-container'];
    }
    return o;
  }

  // Nothing: black, white, greys and the red of the brand, used sparingly (values measured on nothing.tech)
  const RED = '#D71921';
  // As Nothing OS: ink for buttons and selections, flat grey or white tiles on the page, red for what is "on"
  function nothingScheme(dark, h) {
    const ink = dark ? '#FFFFFF' : '#000000', paper = dark ? '#181818' : '#F4F4F4'; // #181818: nothing.tech/nothing-os
    const o = nothingBase(dark, ink, paper);
    if (h == null) return o;
    // Nothing OS 5.0 colour engine: the monochrome base stays, the colour goes to the accent
    const acc = 'hsl(' + h + ' 72% ' + (dark ? '64%' : '44%') + ')';
    Object.assign(o, { tertiary: acc, 'tertiary-container': acc, 'on-tertiary': dark ? '#000000' : '#FFFFFF', 'on-tertiary-container': dark ? '#000000' : '#FFFFFF',
      red: acc, 'inverse-primary': acc });
    return o;
  }
  function nothingBase(dark, ink, paper) {
    return {
      primary: ink, 'on-primary': dark ? '#000000' : '#FFFFFF',
      'primary-container': dark ? '#262626' : '#FFFFFF', 'on-primary-container': ink,
      secondary: dark ? '#B1B3B3' : '#595A5A', 'on-secondary': dark ? '#000000' : '#FFFFFF',
      'secondary-container': dark ? '#262626' : '#FFFFFF', 'on-secondary-container': ink,
      tertiary: RED, 'on-tertiary': '#FFFFFF', 'tertiary-container': RED, 'on-tertiary-container': '#FFFFFF',
      background: paper, 'on-background': ink, surface: paper, 'on-surface': ink,
      'on-surface-variant': dark ? '#9B9D9D' : '#595A5A', outline: dark ? '#4A4A4A' : '#B1B3B3', 'outline-variant': dark ? '#2A2A2A' : '#D8D9D9',
      'surface-container-lowest': dark ? '#040404' : '#FFFFFF', 'surface-container-low': dark ? '#0E0E0E' : '#F6F6F6',
      'surface-container': dark ? '#040404' : '#FFFFFF', 'surface-container-high': dark ? '#040404' : '#FFFFFF',
      'surface-container-highest': dark ? '#242424' : '#E8E8E8',
      error: RED, 'on-error': '#FFFFFF', 'error-container': dark ? '#3A1214' : '#FFDAD8', 'on-error-container': dark ? '#FFDAD8' : '#410004',
      'inverse-primary': RED, shadow: '#000000', red: RED,
    };
  }

  function apply(hue) {
  setLogo(hue);
  document.documentElement.setAttribute('data-ui', ui);
  const nothing = ui === 'nothing';
  const nh = nothing && ncol === 'tint' ? hue : null;
  document.documentElement.setAttribute('data-ncolor', ncol);
  document.documentElement.style.setProperty('--n-h', String(hue));
  const light = nothing ? nothingScheme(false, nh) : tune(scheme(hue, mode, false), mode, false);
  const dark = nothing ? nothingScheme(true, nh) : tune(scheme(hue, mode, true), mode, true);
  document.documentElement.setAttribute('data-style', mode);
  const block = (o) => Object.keys(o).map((k) => `--md-${k}:${o[k]}`).join(';');

  // higher specificity than style.css, whatever the load order
  st.textContent = `html:root{${block(light)}}html[data-theme="dark"]{${block(dark)}}`;
  last = { light, dark };
  syncBar();
  }
  // Browser bar colour = the page background of the current theme (as the app's status bar)
  let last = null;
  function syncBar() {
    const meta = document.querySelector('meta[name="theme-color"]');
    if (!meta || !last) return;
    meta.setAttribute('content', document.documentElement.getAttribute('data-theme') === 'dark' ? last.dark.background : last.light.background);
  }
  new MutationObserver(syncBar).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
  apply(hue);
  // ---------- color picker (built once the nav exists) ----------
  const T = {};
  const t = (k, fb) => (window.i18n && window.i18n.t(k) !== k ? window.i18n.t(k) : fb);

  function build() {
    const toggles = document.querySelector('.nav-toggles');
    if (!toggles) return;
    // help button moves to the right cluster, first position
    const help = document.querySelector('.nav > .nav-logo');
    if (help) toggles.insertBefore(help, toggles.firstChild);

    const wrap = document.createElement('div');
    wrap.className = 'color-wrap';
    wrap.innerHTML =
      '<button type="button" class="theme-toggle color-toggle md-ripple" aria-haspopup="dialog" aria-expanded="false">' +
        '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3a9 9 0 1 0 0 18c1.1 0 1.8-.8 1.8-1.7 0-.5-.2-.9-.5-1.2-.3-.3-.5-.7-.5-1.2 0-.9.8-1.7 1.7-1.7H16a5 5 0 0 0 5-5c0-3.9-4-7.2-9-7.2z"/><circle cx="7.5" cy="11" r="1" fill="currentColor"/><circle cx="10.5" cy="7" r="1" fill="currentColor"/><circle cx="15" cy="7.5" r="1" fill="currentColor"/></svg>' +
      '</button>' +
      '<div class="color-menu" role="dialog">' +
        '<div class="color-modes-title color-ui-title"></div>' +
        '<div class="color-modes color-ui" role="radiogroup"><button type="button" role="radio" data-u="material" class="md-ripple">Material You</button><button type="button" role="radio" data-u="nothing" class="md-ripple">Nothing</button></div>' +
        '<div class="color-modes-title color-ncol-title"></div>' +
        '<div class="color-modes color-ncol" role="radiogroup"><button type="button" role="radio" data-nc="classic" class="md-ripple"></button><button type="button" role="radio" data-nc="tint" class="md-ripple"></button></div>' +
        '<input class="color-range" type="range" min="0" max="360" step="1">' +
        '<div class="color-swatches"></div>' +
        '<div class="color-modes-title"></div>' +
        '<div class="color-modes" role="radiogroup">' + STYLES.map((m) => '<button type="button" role="radio" data-m="' + m + '" class="md-ripple"></button>').join('') + '</div>' +
        '<label class="color-save"><input type="checkbox"><span class="color-save-label"></span></label>' +
        '<button type="button" class="color-random md-ripple"></button>' +
      '</div>';
    toggles.insertBefore(wrap, toggles.querySelector('.lang-wrap, .lang-toggle'));

    const btn = wrap.querySelector('.color-toggle');
    const range = wrap.querySelector('.color-range');
    const sw = wrap.querySelector('.color-swatches');
    const chk = wrap.querySelector('input[type=checkbox]');
    const rand = wrap.querySelector('.color-random');
    range.value = hue;
    chk.checked = read(localStorage, KEY) !== null;
    chk.checked = chk.checked || rdMode(localStorage) !== null || rdFlag(localStorage) !== null || rdUi(localStorage) !== null || rdNc(localStorage) !== null;

    [0, 28, 52, 140, 175, 197, 230, 265, 320].forEach((h) => {
      const b = document.createElement('button');
      b.type = 'button'; b.className = 'color-sw'; b.dataset.h = h;
      b.style.background = swatch(h);
      b.addEventListener('click', () => set(h));
      sw.appendChild(b);
    });

    function marks() {
      sw.querySelectorAll('.color-sw').forEach((b) => b.classList.toggle('is-active', !randomOn && +b.dataset.h === hue));
      rand.classList.toggle('is-active', randomOn); rand.setAttribute('aria-pressed', randomOn);
      range.style.setProperty('--thumb', swatch(hue));
      wrap.querySelectorAll('.color-modes button[data-m]').forEach((b) => { const on = b.dataset.m === mode; b.classList.toggle('is-active', on); b.setAttribute('aria-checked', on); });
      wrap.querySelectorAll('.color-ui button').forEach((b) => { const on = b.dataset.u === ui; b.classList.toggle('is-active', on); b.setAttribute('aria-checked', on); });
      wrap.querySelectorAll('.color-ncol button').forEach((b) => { const on = b.dataset.nc === ncol; b.classList.toggle('is-active', on); b.setAttribute('aria-checked', on); });
    }
    function persist() {
      try {
        if (chk.checked) {
          if (randomOn) localStorage.removeItem(KEY); else localStorage.setItem(KEY, hue);
          localStorage.setItem(RKEY, randomOn ? '1' : '0'); localStorage.setItem(MKEY, mode); localStorage.setItem(UKEY, ui); localStorage.setItem(NKEY, ncol);
        } else {
          localStorage.removeItem(KEY); localStorage.removeItem(RKEY); localStorage.removeItem(MKEY); localStorage.removeItem(UKEY); localStorage.removeItem(NKEY);
        }
        sessionStorage.setItem(SKEY, hue); sessionStorage.setItem(RKEY, randomOn ? '1' : '0'); sessionStorage.setItem(MKEY, mode); sessionStorage.setItem(UKEY, ui); sessionStorage.setItem(NKEY, ncol);
      } catch (e) {}
    }
    function set(h, keepRandom) { hue = +h; if (!keepRandom) randomOn = false; range.value = hue; apply(hue); persist(); marks(); }
    function labels() {
      btn.setAttribute('aria-label', t('color.pick', 'Color')); btn.title = t('color.pick', 'Color');
      wrap.querySelector('.color-save-label').textContent = t('color.save', 'Remember on this browser');
      rand.textContent = t('color.random', 'Random');
      const names = { mono: 'Tone on tone', tinted: 'Immersive', vivid: 'Vivid', classic: 'Classic', expressive: 'Expressive' };
      wrap.querySelector('.color-modes-title:not(.color-ui-title)').textContent = t('color.style', 'Style');
      wrap.querySelector('.color-ui-title').textContent = t('color.ui', 'Interface');
      wrap.querySelector('.color-ncol-title').textContent = t('color.nothing', 'Colours');
      wrap.querySelector('[data-nc=classic]').textContent = t('color.nothing_classic', 'Classic');
      wrap.querySelector('[data-nc=tint]').textContent = t('color.nothing_tint', 'Colour');
      STYLES.forEach((m) => { wrap.querySelector('[data-m=' + m + ']').textContent = t('color.style_' + m, names[m]); });
    }

    wrap.querySelectorAll('.color-modes button[data-m]').forEach((b) => b.addEventListener('click', () => { mode = b.dataset.m; apply(hue); persist(); marks(); }));
    wrap.querySelectorAll('.color-ui button').forEach((b) => b.addEventListener('click', () => { ui = b.dataset.u; apply(hue); persist(); marks(); }));
    wrap.querySelectorAll('.color-ncol button').forEach((b) => b.addEventListener('click', () => { ncol = b.dataset.nc; apply(hue); persist(); marks(); }));
    range.addEventListener('input', () => set(range.value));
    chk.addEventListener('change', persist);
    rand.addEventListener('click', () => {
      randomOn = !randomOn;
      if (randomOn) set(rnd(), true); else { persist(); marks(); }
    });
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      const open = !wrap.classList.contains('is-open');
      document.querySelectorAll('.lang-wrap.is-open').forEach((w) => w.classList.remove('is-open'));
      wrap.classList.toggle('is-open', open);
      btn.setAttribute('aria-expanded', open);
    });
    document.addEventListener('click', (e) => {
      if (!wrap.contains(e.target)) { wrap.classList.remove('is-open'); btn.setAttribute('aria-expanded', 'false'); }
    });
    document.addEventListener('keydown', (e) => { if (e.key === 'Escape') wrap.classList.remove('is-open'); });
    labels(); marks();
    if (window.i18n && window.i18n.onChange) window.i18n.onChange(labels);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', build); else build();
})();
