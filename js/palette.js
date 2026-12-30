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

  // The logo follows the accent hue: it takes the gradient of the app icon whose hue is closest.
  const LOGOS = {"google":0,"google_rose":353,"google_orange":33,"google_yellow":38,"google_lime":113,"google_green":145,"google_turquoise":173,"google_cyan":193,"google_blue":223,"google_violet":273,"google_magenta":313};
  // Colours of each logo's gradient (top, middle and bottom of the tall bar, end of the right bar):
  // js/logo.js paints the animated logo with them
  const LOGO_COLORS = {"google":["#fe7c8d","#ee5b57","#d27957","#ffba2f"],"google_rose":["#ff7e99","#fa576d","#f29287","#e3b48c"],"google_orange":["#ffb97e","#faae57","#f2d987","#d8e38c"],"google_yellow":["#ffd857","#ffba31","#ff9823","#ff9700"],"google_lime":["#9aff7e","#6dfa57","#87f292","#8ce3b3"],"google_green":["#6ad398","#39b969","#65b573","#acc94a"],"google_turquoise":["#7effe4","#57fae4","#87e7f2","#8cbbe3"],"google_cyan":["#7ef0ff","#57d9fa","#87c3f2","#8c9fe3"],"google_blue":["#7eafff","#5788fa","#878ef2","#a58ce3"],"google_violet":["#b97eff","#ae57fa","#d987f2","#e38cd9"],"google_magenta":["#ff7eef","#fa57d9","#f287c3","#e38c9e"]};
  function setLogo(hue) {
    let best = 'google_blue', bd = 999;
    for (const k in LOGOS) { const d = Math.abs(LOGOS[k] - hue), dd = Math.min(d, 360 - d); if (dd < bd) { bd = dd; best = k; } }
    (LOGO_COLORS[best] || []).forEach((c, i) => document.documentElement.style.setProperty('--logo-c' + (i + 1), c));
  }

  onPage(() => setLogo(hue));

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
  const HUES = [0, 28, 52, 140, 175, 197, 230, 265, 320]; // the ready-made colours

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

  function apply(hue) {
  setLogo(hue);
  const light = tune(scheme(hue, mode, false), mode, false);
  const dark = tune(scheme(hue, mode, true), mode, true);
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
  const t = (k, fb) => (window.i18n && window.i18n.t(k) !== k ? window.i18n.t(k) : fb);

  const STYLE_NAMES = { mono: 'Tone on tone', tinted: 'Immersive', vivid: 'Vivid', classic: 'Classic', expressive: 'Expressive' };
  const styleName = (m) => t('color.style_' + m, STYLE_NAMES[m]);

  function build() {
    const toggles = document.querySelector('.nav-toggles');
    if (!toggles) return;
    const wrap = document.createElement('div');
    wrap.className = 'color-wrap';
    wrap.innerHTML =
      '<button type="button" class="theme-toggle color-toggle md-ripple" aria-haspopup="dialog" aria-expanded="false">' +
        '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3a9 9 0 1 0 0 18c1.1 0 1.8-.8 1.8-1.7 0-.5-.2-.9-.5-1.2-.3-.3-.5-.7-.5-1.2 0-.9.8-1.7 1.7-1.7H16a5 5 0 0 0 5-5c0-3.9-4-7.2-9-7.2z"/><circle cx="7.5" cy="11" r="1" fill="currentColor"/><circle cx="10.5" cy="7" r="1" fill="currentColor"/><circle cx="15" cy="7.5" r="1" fill="currentColor"/></svg>' +
      '</button>' +
      '<div class="color-menu" role="dialog">' +
        '<input class="color-range" type="range" min="0" max="360" step="1">' +
        '<div class="color-swatches"></div>' +
        '<div class="color-modes-title"></div>' +
        '<div class="color-modes" role="radiogroup">' + STYLES.map((m) => '<button type="button" role="radio" data-m="' + m + '" class="md-ripple"></button>').join('') + '</div>' +
        '<label class="color-save"><input type="checkbox"><span class="color-save-label"></span></label>' +
        '<button type="button" class="color-random md-ripple"></button>' +
      '</div>';
    toggles.insertBefore(wrap, toggles.querySelector('.lang-wrap, .lang-toggle'));

    const btn = wrap.querySelector('.color-toggle');
    const menu = wrap.querySelector('.color-menu'); // js/appearance.js moves it into its sheet
    const range = menu.querySelector('.color-range');
    const sw = menu.querySelector('.color-swatches');
    const chk = menu.querySelector('input[type=checkbox]');
    const rand = menu.querySelector('.color-random');
    range.value = hue;
    chk.checked = read(localStorage, KEY) !== null;
    chk.checked = chk.checked || rdMode(localStorage) !== null || rdFlag(localStorage) !== null;

    HUES.forEach((h) => {
      const b = document.createElement('button');
      b.type = 'button'; b.className = 'color-sw'; b.dataset.h = h;
      b.style.background = swatch(h);
      b.addEventListener('click', () => softSwap(() => set(h)));
      sw.appendChild(b);
    });

    function marks() {
      sw.querySelectorAll('.color-sw').forEach((b) => b.classList.toggle('is-active', !randomOn && +b.dataset.h === hue));
      rand.classList.toggle('is-active', randomOn); rand.setAttribute('aria-pressed', randomOn);
      range.style.setProperty('--thumb', swatch(hue));
      menu.querySelectorAll('.color-modes button').forEach((b) => { const on = b.dataset.m === mode; b.classList.toggle('is-active', on); b.setAttribute('aria-checked', on); });
      document.dispatchEvent(new Event('accentchange'));
    }
    function persist() {
      try {
        if (chk.checked) {
          if (randomOn) localStorage.removeItem(KEY); else localStorage.setItem(KEY, hue);
          localStorage.setItem(RKEY, randomOn ? '1' : '0'); localStorage.setItem(MKEY, mode);
        } else {
          localStorage.removeItem(KEY); localStorage.removeItem(RKEY); localStorage.removeItem(MKEY);
        }
        sessionStorage.setItem(SKEY, hue); sessionStorage.setItem(RKEY, randomOn ? '1' : '0'); sessionStorage.setItem(MKEY, mode);
      } catch (e) {}
    }
    function set(h, keepRandom) { hue = +h; if (!keepRandom) randomOn = false; range.value = hue; apply(hue); persist(); marks(); }
    function labels() {
      btn.setAttribute('aria-label', t('color.pick', 'Color')); btn.title = t('color.pick', 'Color');
      menu.querySelector('.color-save-label').textContent = t('color.save', 'Remember on this browser');
      rand.textContent = t('color.random', 'Random');
      menu.querySelector('.color-modes-title').textContent = t('color.style', 'Style');
      STYLES.forEach((m) => { menu.querySelector('[data-m=' + m + ']').textContent = styleName(m); });
    }

    const setStyle = (m) => softSwap(() => { mode = m; apply(hue); persist(); marks(); });
    menu.querySelectorAll('.color-modes button').forEach((b) => b.addEventListener('click', () => setStyle(b.dataset.m)));
    // same choices for the colour block of the home page (js/home.js)
    window.LSAccent = {
      hues: HUES, styles: STYLES, swatch, styleName,
      label: () => t('color.pick', 'Color'),
      current: () => ({ hue: randomOn ? null : hue, style: mode }),
      hue: () => hue, // the colour on screen, random or picked
      // the app's own colours for a hue and a style (share.html draws its pictures with them)
      scheme: (h, style, dark) => scheme(h, style, dark),
      pick: (h) => softSwap(() => set(h)),
      pickStyle: setStyle,
    };
    range.addEventListener('input', () => set(range.value));
    chk.addEventListener('change', persist);
    rand.addEventListener('click', () => {
      randomOn = !randomOn;
      if (randomOn) softSwap(() => set(rnd(), true)); else { persist(); marks(); }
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
    document.addEventListener('keydown', (e) => { if (e.key === 'Escape') { wrap.classList.remove('is-open'); btn.setAttribute('aria-expanded', 'false'); } });
    labels(); marks();
    if (window.i18n && window.i18n.onChange) window.i18n.onChange(labels);
  }
  onPage(build);
})();
