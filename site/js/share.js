// share.html: pictures of an artist, an album, a track or a top 5, made from the visitor's own file
// (a LastStats backup, or the export of a platform) and drawn like the app's share cards
// (js/share-card.js). Everything stays in the browser; only picture and info lookups go out.
(function () {
  'use strict';

  const $ = (id) => document.getElementById(id);
  const tr = (key, fallback, vars) => {
    let s = fallback;
    if (window.i18n) { const v = window.i18n.t(key); if (v && v !== key) s = v; }
    if (vars) Object.keys(vars).forEach((k) => { s = s.split('{' + k + '}').join(vars[k]); });
    return s;
  };
  const lang = () => (window.i18n && window.i18n.lang) || document.documentElement.lang || 'fr';
  const nf = (n) => new Intl.NumberFormat(lang()).format(n);
  // Same short numbers as the app (fmtCompact)
  const compact = (n) => (n >= 1e6 ? (n / 1e6).toFixed(1) + 'M' : n >= 1000 ? (n / 1000).toFixed(1) + 'k' : String(n));
  const dateOf = (ts, o) => new Intl.DateTimeFormat(lang(), o).format(ts * 1000);
  const fold = (s) => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const low = (s) => String(s || '').trim().toLowerCase();

  const PREFS = 'ls_share_prefs';
  const LIST = 40; // rows shown in the search list
  const prefs = { format: '9:16', shape: 'mix', me: true, stats: true, tags: true, sources: true, cover: false, logo: false, dark: null, hue: null, style: null };
  const state = { plays: [], service: '', kind: 'artists', period: 'all', query: '', tops: null, pick: null };

  const savePrefs = () => { try { localStorage.setItem(PREFS, JSON.stringify(prefs)); } catch (e) {} };

  // ── The file ────────────────────────────────────────────────────────────────────────────────
  function setStatus(text, error) {
    const p = $('sh-status');
    p.textContent = text || '';
    p.hidden = !text;
    p.classList.toggle('is-error', !!error);
  }

  async function readFiles(files) {
    if (!files.length) return;
    setStatus(tr('sh.reading', 'Lecture du fichier…'));
    try {
      const r = await window.BkImport.readFiles(files);
      const seen = new Set();
      const plays = [];
      for (const f of r.files) {
        for (const p of f.plays) {
          const k = p.ts + '\u0001' + p.track + '\u0001' + p.artist;
          if (!seen.has(k)) { seen.add(k); plays.push({ ts: p.ts, track: p.track, artist: p.artist, album: p.album || '' }); }
        }
      }
      if (!plays.length) {
        setStatus(tr('sh.err.file', 'Aucune écoute trouvée dans ce fichier.'), true);
        return;
      }
      plays.sort((a, b) => a.ts - b.ts);
      setStatus(r.failed.length ? tr('sh.err.some', 'Fichiers non reconnus : {f}', { f: r.failed.join(', ') }) : '', true);
      use(plays, '');
      try { await window.BkShareStore.save(plays, { name: $('sh-name').value.trim(), service: '' }); } catch (e) {}
    } catch (e) {
      console.error(e);
      setStatus(e instanceof window.BkImport.ZipUnsupported
        ? tr('bk.sp.zip', 'Ce navigateur ne sait pas ouvrir les fichiers zip. Décompressez le fichier et choisissez ceux qu’il contient.')
        : tr('sh.err.read', 'Ce fichier n’a pas pu être lu.'), true);
    }
  }

  function use(plays, service) {
    state.plays = plays;
    state.service = service;
    state.pick = null;
    state.period = 'all';
    state.query = '';
    $('sh-search').value = '';
    $('sh-studio').hidden = false;
    $('sh-load').classList.add('is-loaded');
    fillPeriods();
    loadedText();
    count();
    choose(null);
  }

  function loadedText() {
    const on = state.plays.length > 0;
    $('sh-loaded').hidden = !on;
    if (on) $('sh-loaded-text').textContent = tr('sh.loaded', '{n} écoutes, du {a} au {b}', {
      n: nf(state.plays.length), a: dateOf(state.plays[0].ts, { dateStyle: 'medium' }), b: dateOf(state.plays[state.plays.length - 1].ts, { dateStyle: 'medium' }),
    });
  }

  async function forget() {
    try { await window.BkShareStore.clear(); } catch (e) {}
    state.plays = [];
    state.pick = null;
    $('sh-studio').hidden = true;
    $('sh-load').classList.remove('is-loaded');
    setStatus('');
    loadedText();
  }

  // ── Period and rankings ─────────────────────────────────────────────────────────────────────
  function periodPlays() {
    const all = state.plays, p = state.period;
    if (p === 'all' || !all.length) return all;
    const last = all[all.length - 1].ts;
    if (p === 'd30') return all.filter((x) => x.ts > last - 30 * 86400);
    if (p === 'd365') return all.filter((x) => x.ts > last - 365 * 86400);
    const y = Number(p);
    return all.filter((x) => new Date(x.ts * 1000).getFullYear() === y);
  }
  function periodLabel() {
    const p = state.period;
    if (p === 'all') return tr('sh.p.all', 'Depuis toujours');
    if (p === 'd30') return tr('sh.p.d30', '30 derniers jours');
    if (p === 'd365') return tr('sh.p.d365', '12 derniers mois');
    return p;
  }
  function fillPeriods() {
    const sel = $('sh-period');
    const years = [...new Set(state.plays.map((x) => new Date(x.ts * 1000).getFullYear()))].sort((a, b) => b - a);
    sel.innerHTML = '';
    for (const v of ['all', 'd30', 'd365', ...years.map(String)]) {
      const o = document.createElement('option');
      o.value = v;
      const keep = state.period;
      state.period = v;
      o.textContent = periodLabel();
      state.period = keep;
      sel.appendChild(o);
    }
    sel.value = state.period;
  }

  function count() {
    state.tops = window.BkExport.tops(periodPlays());
    // The album of a track is not part of its ranking: taken from its latest play that names one
    const album = new Map();
    for (const p of state.plays) if (p.album) album.set(low(p.track) + '\u0001' + low(p.artist), p.album);
    for (const e of state.tops.tracks) e.album = album.get(low(e.label[0]) + '\u0001' + low(e.label[1])) || '';
    list();
  }

  const idOf = (kind, e) => kind + '|' + e.label.map(low).join('\u0001');
  const entry = (kind, i) => {
    const e = state.tops[kind][i];
    return { kind, name: e.label[0], artist: kind === 'artists' ? '' : e.label[1], album: e.album || '', n: e.n, rank: i + 1, first: e.first, id: idOf(kind, e) };
  };

  function list() {
    const box = $('sh-list');
    const all = state.tops[state.kind];
    const q = fold(state.query.trim());
    box.innerHTML = '';
    const add = (html, on, fn) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'sh-item md-ripple';
      b.setAttribute('aria-pressed', on ? 'true' : 'false');
      b.innerHTML = html;
      b.addEventListener('click', () => {
        box.querySelectorAll('.sh-item').forEach((x) => x.setAttribute('aria-pressed', x === b ? 'true' : 'false'));
        fn();
        if (matchMedia('(max-width: 860px)').matches) $('sh-preview').scrollIntoView({ behavior: 'smooth', block: 'start' });
      });
      box.appendChild(b);
      return b;
    };
    const text = (b, sel, t) => { b.querySelector(sel).textContent = t; };
    if (!q && all.length) {
      const b = add('<span class="sh-rank ms" aria-hidden="true">format_list_numbered</span><span class="sh-item-text"><span class="sh-item-name"></span></span>',
        !!state.pick && state.pick.top === state.kind, () => choose({ top: state.kind }));
      b.classList.add('is-top');
      text(b, '.sh-item-name', topTitle(state.kind));
    }
    let shown = 0;
    for (let i = 0; i < all.length && shown < LIST; i++) {
      const e = all[i];
      if (q && !fold(e.label.join(' ')).includes(q)) continue;
      const it = entry(state.kind, i);
      const b = add('<span class="sh-rank"></span><span class="sh-item-text"><span class="sh-item-name"></span><span class="sh-item-sub"></span></span><span class="sh-item-n"></span>',
        !!state.pick && state.pick.id === it.id, () => choose(it));
      text(b, '.sh-rank', String(it.rank));
      text(b, '.sh-item-name', it.name);
      text(b, '.sh-item-sub', it.artist);
      text(b, '.sh-item-n', nf(it.n));
      shown++;
    }
    $('sh-none').hidden = shown > 0;
  }

  function topTitle(kind) {
    return kind === 'artists' ? tr('sh.top.artists', 'Top artistes') : kind === 'albums' ? tr('sh.top.albums', 'Top albums') : tr('sh.top.tracks', 'Top titres');
  }
  const typeLabel = (kind) => (kind === 'artists' ? tr('sh.type.artist', 'Artiste') : kind === 'albums' ? tr('sh.type.album', 'Album') : tr('sh.type.track', 'Titre'));

  // ── Pictures ────────────────────────────────────────────────────────────────────────────────
  // id -> {img, source} ; source 'mine' for the visitor's own photo, '' when nothing was found
  const pictures = new Map();
  const pending = new Map();
  const SOURCES = window.BkImages ? window.BkImages.SOURCES : [];

  async function bitmap(url) {
    try {
      const res = await fetch(url, { mode: 'cors', signal: AbortSignal.timeout(15000) });
      if (!res.ok) return null;
      return await createImageBitmap(await res.blob());
    } catch (e) { return null; }
  }

  // First picture of the services, in the app's order (Apple Music first), from position `from`
  async function search(item, from) {
    const key = await lfmKey();
    const order = item.kind === 'artists' ? window.BkImages.ARTIST_ORDER : SOURCES;
    for (let i = from; i < order.length; i++) {
      let url = '';
      try { url = await window.BkImages.ask(order[i], item.kind, item.name, item.artist, key); } catch (e) {}
      if (!url) continue;
      if (order[i] === 'apple') url = url.replace('600x600', '1200x1200');
      const img = await bitmap(url);
      if (img) return { img, source: order[i] };
    }
    return { img: null, source: '' };
  }
  function pictureOf(item) {
    const got = pictures.get(item.id);
    if (got) return Promise.resolve(got);
    let p = pending.get(item.id);
    if (!p) {
      p = search(item, 0).then((v) => { pending.delete(item.id); if (!pictures.has(item.id)) pictures.set(item.id, v); return pictures.get(item.id); });
      pending.set(item.id, p);
    }
    return p;
  }
  // "Another picture": the next service that has one, then the initials, then round again
  async function nextPicture() {
    const item = state.pick;
    if (!item || item.top) return;
    const got = await pictureOf(item);
    const order = item.kind === 'artists' ? window.BkImages.ARTIST_ORDER : SOURCES;
    const from = got.source === 'mine' || !got.source ? 0 : order.indexOf(got.source) + 1;
    $('sh-next').disabled = true;
    pictures.set(item.id, await search(item, from));
    render();
  }
  async function myPicture(file) {
    const item = state.pick;
    if (!item || item.top || !file) return;
    try {
      pictures.set(item.id, { img: await createImageBitmap(file), source: 'mine' });
      render();
    } catch (e) { setStatus(tr('sh.err.read', 'Ce fichier n’a pas pu être lu.'), true); }
  }

  // ── Last.fm details and logos ───────────────────────────────────────────────────────────────
  let keyPromise = null;
  function lfmKey() {
    if (!keyPromise) {
      keyPromise = fetch('data/keys.json', { cache: 'no-store' })
        .then((r) => (r.ok ? r.json() : {}))
        .then((j) => (Array.isArray(j.lastfm) && j.lastfm.filter(Boolean)[0]) || '')
        .catch(() => '');
    }
    return keyPromise;
  }
  const infos = new Map();
  async function info(item) {
    if (infos.has(item.id)) return infos.get(item.id);
    const out = { listeners: 0, tags: [] };
    const key = await lfmKey();
    if (key) {
      try {
        const kind = item.kind === 'artists' ? 'artist' : item.kind === 'albums' ? 'album' : 'track';
        const q = new URLSearchParams({ method: kind + '.getinfo', api_key: key, format: 'json', autocorrect: '1', artist: item.artist || item.name });
        if (kind !== 'artist') q.set(kind, item.name);
        const j = await (await fetch('https://ws.audioscrobbler.com/2.0/?' + q, { signal: AbortSignal.timeout(8000) })).json();
        const o = j[kind] || {};
        out.listeners = Number((o.stats && o.stats.listeners) || o.listeners || 0);
        const tags = (o.tags && o.tags.tag) || (o.toptags && o.toptags.tag) || [];
        out.tags = [].concat(tags).map((t) => t.name).slice(0, 4);
      } catch (e) {}
    }
    infos.set(item.id, out);
    return out;
  }

  // The logo a name is written with (Wikidata "logo image", as the app does after Apple Music)
  const logos = new Map();
  const wd = async (host, q) => (await fetch('https://' + host + '/w/api.php?' + new URLSearchParams(Object.assign({ format: 'json', origin: '*' }, q)), { signal: AbortSignal.timeout(8000) })).json();
  const MUSIC = /singer|musician|band|rapper|songwriter|composer|dj|producer|music|vocalist|guitarist|drummer|group|duo|album|song|single/i;
  async function findLogo(item) {
    try {
      const found = await wd('www.wikidata.org', { action: 'wbsearchentities', search: item.name, language: 'en', uselang: 'en', type: 'item', limit: '6' });
      const ids = (found.search || []).filter((x) => MUSIC.test(x.description || '') &&
        (item.kind === 'artists' || fold(x.description).includes(fold(item.artist)))).map((x) => x.id);
      if (!ids.length) return null;
      const ent = await wd('www.wikidata.org', { action: 'wbgetentities', ids: ids.join('|'), props: 'claims' });
      for (const id of ids) {
        const c = ent.entities && ent.entities[id] && ent.entities[id].claims && ent.entities[id].claims.P154;
        const file = c && c[0].mainsnak.datavalue && c[0].mainsnak.datavalue.value;
        if (!file) continue;
        const j = await wd('commons.wikimedia.org', { action: 'query', titles: 'File:' + file, prop: 'imageinfo', iiprop: 'url', iiurlwidth: '1000' });
        const page = Object.values((j.query && j.query.pages) || {})[0];
        const url = page && page.imageinfo && page.imageinfo[0].thumburl;
        const img = url && (await bitmap(url));
        if (img && transparent(img)) return img;
      }
    } catch (e) {}
    return null;
  }
  function transparent(img) {
    const c = document.createElement('canvas');
    c.width = 100;
    c.height = Math.max(1, Math.round((100 * img.height) / img.width));
    const g = c.getContext('2d', { willReadFrequently: true });
    g.drawImage(img, 0, 0, c.width, c.height);
    const px = g.getImageData(0, 0, c.width, c.height).data;
    let clear = 0;
    for (let i = 3; i < px.length; i += 4) if (px[i] < 128) clear++;
    return clear > px.length / 4 / 6;
  }
  function logoOf(item) {
    if (!logos.has(item.id)) logos.set(item.id, findLogo(item));
    return logos.get(item.id);
  }

  // ── The picture ─────────────────────────────────────────────────────────────────────────────
  const darkNow = () => (prefs.dark === null ? document.documentElement.getAttribute('data-theme') === 'dark' : prefs.dark);
  const hueNow = () => (prefs.hue === null ? window.LSAccent.hue() : prefs.hue);
  const styleNow = () => prefs.style || window.LSAccent.current().style;

  function baseData() {
    return {
      scheme: window.LSAccent.scheme(hueNow(), styleNow(), darkNow()), format: prefs.format, shape: prefs.shape,
      kicker: prefs.me ? $('sh-name').value.trim() : '', cover: prefs.cover,
    };
  }
  const sourcesLine = (names) => (prefs.sources ? tr('sh.source', 'Source : {source}', { source: [...new Set(names.filter(Boolean))].join(' · ') }) : '');
  const serviceName = () => state.service || 'LastStats';
  const sourceName = (id) => (window.BkImages.NAMES[id] || '');

  // Data of the card for the chosen item. `wait` false: what is already there, without the network.
  async function cardData(item) {
    const d = baseData();
    if (item.top) {
      const rows = state.tops[item.top].slice(0, 5).map((e, i) => entry(item.top, i));
      const pics = await Promise.all(rows.map(pictureOf));
      return Object.assign(d, {
        kind: 'list', title: topTitle(item.top), period: periodLabel(),
        sources: sourcesLine([serviceName(), ...pics.map((p) => sourceName(p.source))]),
        rows: rows.map((r, i) => ({ name: r.name, sub: r.artist, value: nf(r.n), image: pics[i].img })),
      });
    }
    const [pic, more, logo] = await Promise.all([pictureOf(item), info(item), prefs.logo ? logoOf(item) : null]);
    const stats = [[tr('sh.stat.plays', 'vos écoutes'), compact(item.n)], [tr('sh.stat.rank', 'classement'), '#' + item.rank]];
    if (more.listeners) stats.push([tr('sh.stat.listeners', 'Auditeurs'), compact(more.listeners)]);
    else stats.push([tr('sh.stat.since', 'depuis'), dateOf(item.first, { month: 'short', year: 'numeric' })]);
    return Object.assign(d, {
      kind: 'detail', title: typeLabel(item.kind), period: state.period === 'all' ? '' : periodLabel(),
      name: item.name, sub: logo ? '' : [item.artist, item.kind === 'tracks' ? item.album : ''].filter(Boolean).join(' · '),
      image: pic.img, logo, stats: prefs.stats ? stats : [], tags: prefs.tags ? more.tags : [],
      sources: sourcesLine([serviceName(), sourceName(pic.source)]),
    });
  }

  let turn = 0;
  async function render() {
    const item = state.pick;
    if (!item || !state.tops) return;
    const mine = ++turn;
    const canvas = $('sh-canvas');
    const actions = ['sh-share', 'sh-download', 'sh-copy', 'sh-next'];
    actions.forEach((id) => { $(id).disabled = true; });
    $('sh-preview').classList.add('is-busy');
    try {
      await Promise.all(['400', '600', '700'].map((w) => document.fonts.load(w + " 16px 'Google Sans Flex'")));
      // The logo switch only shows for a name that has one
      if (!item.top) logoOf(item).then((l) => { if (state.pick === item) $('sh-logo-row').hidden = !l; });
      const data = await cardData(item);
      if (mine !== turn) return;
      window.BkShareCard.draw(canvas, data);
      canvas.setAttribute('aria-label', data.title + (data.name ? ' : ' + data.name : ''));
      actions.forEach((id) => { $(id).disabled = false; });
    } catch (e) {
      console.error(e);
      if (mine === turn) setStatus(tr('sh.err.draw', 'L’image n’a pas pu être créée.'), true);
    } finally {
      if (mine === turn) $('sh-preview').classList.remove('is-busy');
    }
  }

  function choose(item) {
    // Without a choice yet, the top artist is shown, so there is always a picture on screen
    state.pick = item || (state.tops[state.kind].length ? entry(state.kind, 0) : null);
    if (!item) list();
    const top = !!(state.pick && state.pick.top);
    $('sh-preview').hidden = !state.pick;
    $('sh-picture-actions').hidden = top;
    ['sh-stats-row', 'sh-tags-row', 'sh-logo-row'].forEach((id) => { $(id).hidden = top || id === 'sh-logo-row'; });
    render();
  }

  const fileName = () => 'laststats_' + (state.pick.top ? 'top_' + state.pick.top : state.pick.name.slice(0, 24).replace(/[^\p{L}\p{N}]+/gu, '_')) + '_' + prefs.format.replace(':', 'x') + '.png';
  const png = () => new Promise((ok, no) => $('sh-canvas').toBlob((b) => (b ? ok(b) : no(new Error('png'))), 'image/png'));

  async function download() {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(await png());
    a.download = fileName();
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 60000);
  }
  async function share() {
    const file = new File([await png()], fileName(), { type: 'image/png' });
    try {
      if (navigator.canShare && navigator.canShare({ files: [file] })) await navigator.share({ files: [file] });
      else await download();
    } catch (e) {
      if (e.name !== 'AbortError') await download();
    }
  }
  async function copy() {
    try {
      await navigator.clipboard.write([new ClipboardItem({ 'image/png': png() })]);
      setStatus(tr('sh.copied', 'Image copiée.'));
      setTimeout(() => setStatus(''), 2500);
    } catch (e) { await download(); }
  }

  // ── Controls ────────────────────────────────────────────────────────────────────────────────
  function segment(id, value, on) {
    const box = $(id);
    const mark = (v) => box.querySelectorAll('[data-value]').forEach((b) => {
      b.classList.toggle('is-active', b.dataset.value === v);
      b.setAttribute('aria-checked', b.dataset.value === v ? 'true' : 'false');
    });
    mark(value);
    box.addEventListener('click', (e) => {
      const b = e.target.closest('[data-value]');
      if (b) { mark(b.dataset.value); on(b.dataset.value); }
    });
    return mark;
  }

  let themeMarks = () => {};
  function themeUi() {
    const A = window.LSAccent;
    const sw = $('sh-swatches');
    for (const h of A.hues) {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'sh-swatch md-ripple';
      b.dataset.h = h;
      b.style.background = A.swatch(h);
      b.setAttribute('aria-label', tr('color.pick', 'Couleur') + ' ' + h);
      b.addEventListener('click', () => { prefs.hue = h; changed(); });
      sw.appendChild(b);
    }
    for (const m of A.styles) {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'sh-chip md-ripple';
      b.dataset.m = m;
      b.addEventListener('click', () => { prefs.style = m; changed(); });
      $('sh-styles').appendChild(b);
    }
    $('sh-hue').addEventListener('input', (e) => { prefs.hue = Number(e.target.value); changed(); });
    const mode = segment('sh-mode', darkNow() ? 'dark' : 'light', (v) => { prefs.dark = v === 'dark'; changed(); });
    themeMarks = () => {
      mode(darkNow() ? 'dark' : 'light');
      $('sh-hue').value = hueNow();
      sw.querySelectorAll('.sh-swatch').forEach((b) => b.classList.toggle('is-active', Number(b.dataset.h) === hueNow()));
      $('sh-styles').querySelectorAll('[data-m]').forEach((b) => {
        b.textContent = A.styleName(b.dataset.m);
        b.setAttribute('aria-pressed', b.dataset.m === styleNow() ? 'true' : 'false');
      });
    };
    // The site's own theme buttons move the picture too, until a choice is made here
    const follow = () => { themeMarks(); render(); };
    document.addEventListener('accentchange', follow);
    new MutationObserver(follow).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
    themeMarks();
  }
  function changed() { savePrefs(); themeMarks(); render(); }

  async function init() {
    if (!$('sh-canvas')) return;
    try { Object.assign(prefs, JSON.parse(localStorage.getItem(PREFS) || '{}')); } catch (e) {}
    try {
      const f = JSON.parse(localStorage.getItem('ls_backup_form') || '{}');
      $('sh-name').value = localStorage.getItem('ls_share_name') || f.lfm || f.lb || f.sono || f.teal || '';
    } catch (e) {}

    const pick = $('sh-file');
    $('sh-pick').addEventListener('click', () => pick.click());
    pick.addEventListener('change', () => { readFiles(Array.from(pick.files)); pick.value = ''; });
    const drop = $('sh-load');
    drop.addEventListener('dragover', (e) => { e.preventDefault(); drop.classList.add('is-drop'); });
    drop.addEventListener('dragleave', () => drop.classList.remove('is-drop'));
    drop.addEventListener('drop', (e) => { e.preventDefault(); drop.classList.remove('is-drop'); readFiles(Array.from(e.dataTransfer.files)); });
    $('sh-forget').addEventListener('click', forget);

    segment('sh-kind', state.kind, (v) => { state.kind = v; list(); choose(state.pick && state.pick.top ? { top: v } : null); });
    segment('sh-format', prefs.format, (v) => { prefs.format = v; changed(); });
    segment('sh-shape', prefs.shape, (v) => { prefs.shape = v; changed(); });
    for (const k of ['me', 'stats', 'tags', 'sources', 'cover', 'logo']) {
      const c = $('sh-opt-' + k);
      c.checked = !!prefs[k];
      c.addEventListener('change', () => { prefs[k] = c.checked; changed(); });
    }
    $('sh-period').addEventListener('change', (e) => {
      state.period = e.target.value;
      const old = state.pick;
      count();
      // Same item in the new period, if it was played then
      let next = null;
      if (old && old.top) next = { top: old.top };
      else if (old) {
        const i = state.tops[old.kind].findIndex((x) => idOf(old.kind, x) === old.id);
        if (i >= 0) next = entry(old.kind, i);
      }
      choose(next);
      list();
    });
    $('sh-search').addEventListener('input', (e) => { state.query = e.target.value; list(); });
    let typing = 0;
    $('sh-name').addEventListener('input', () => {
      try { localStorage.setItem('ls_share_name', $('sh-name').value.trim()); } catch (e) {}
      clearTimeout(typing);
      typing = setTimeout(render, 300);
    });
    $('sh-next').addEventListener('click', nextPicture);
    $('sh-own').addEventListener('click', () => $('sh-own-file').click());
    $('sh-own-file').addEventListener('change', (e) => { myPicture(e.target.files[0]); e.target.value = ''; });
    $('sh-share').addEventListener('click', share);
    $('sh-download').addEventListener('click', download);
    $('sh-copy').addEventListener('click', copy);
    $('sh-copy').hidden = !(window.ClipboardItem && navigator.clipboard && navigator.clipboard.write);

    themeUi();
    if (window.i18n) {
      window.i18n.onChange(() => {
        themeMarks();
        if (!state.plays.length) return;
        fillPeriods();
        loadedText();
        list();
        render();
      });
    }
    const kept = await window.BkShareStore.load();
    if (kept && !state.plays.length) {
      if (kept.name && !$('sh-name').value) $('sh-name').value = kept.name;
      use(kept.plays, kept.service);
    }
  }

  onPage(init);
})();
