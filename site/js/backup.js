// Scrobble backup page (backup.html).
// Downloads the whole listening history from Last.fm and/or ListenBrainz, straight from the browser,
// joins the two like the app does (domain/HistoryMerge.kt), then offers several files.
// The "LastStats" file is the app's own backup format (system/BackupService.kt + ScrobblesStore.kt),
// so the app imports it from Settings > Backup > Import.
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
  const df = (ts) => new Intl.DateTimeFormat(lang(), { dateStyle: 'medium' }).format(new Date(ts * 1000));
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

  const LFM_API = 'https://ws.audioscrobbler.com/2.0/';
  const LB_API = 'https://api.listenbrainz.org/1';
  const STORE = 'ls_backup_form';

  // ── Text matching, same rules as the app (domain/LibraryMerge.kt) ───────────────────────────
  const FROM = 'àáâãäåāçćčèéêëēěìíîïīñńòóôõöøōùúûüūýÿžśšß';
  const TO = 'aaaaaaaccceeeeeeiiiiinnooooooouuuuuyyzsss';
  const FOLD = {};
  for (let i = 0; i < FROM.length; i++) FOLD[FROM[i]] = TO[i];
  const fold = (s) => { let o = ''; for (const c of s.toLowerCase()) o += FOLD[c] || c; return o; };
  const alnum = (s) => fold(s).replace(/[^\p{L}\p{N}]/gu, '');

  const bracket = /\s*[(\[{]([^)\]}]*)[)\]}]/g;
  const trailBracket = /\s*[(\[{]([^)\]}]*)[)\]}]\s*$/;
  const dashTail = /\s[-–—]\s([^-–—]+)$/;
  const featTail = /\s+(feat\.?|ft\.?|featuring)\s+.+$/i;
  const trackNoise = new RegExp(
    'remaster|version|\\bedit\\b|\\bmono\\b|stereo|deluxe|bonus|explicit|\\bclean\\b|' +
    '\\bsingle\\b|\\balbum\\b|radio|\\bfeat|\\bft\\.|featuring|\\bwith |\\bfrom |' +
    '\\boriginal\\b|official|lyric|\\bvideo\\b|\\baudio\\b|expanded|anniversary|' +
    're-?record|taylor.?s version|soundtrack|\\bost\\b|\\btheme\\b|anthem|edition', 'i');
  const trackDistinct = new RegExp(
    'remix|rmx|mix|instrumental|acoustic|cover|demo|karaoke|sped|slowed|' +
    'reverb|nightcore|vip|flip|bootleg|mashup|cappella|interlude|skit|live|' +
    'unplugged|session|\\bpt\\b|part|vol|\\bno\\.?\\s*\\d|\\bii+\\b|' +
    '\\bdub\\b|extended|orchestral|piano|stripped|medley', 'i');
  const alwaysNoise = /remaster|radio edit|single version|album version|\bfeat|\bft\.|featuring/i;
  const stripTrack = (c) => alwaysNoise.test(c) || !trackDistinct.test(c);

  function cleanTrack(title) {
    let t = title.trim();
    t = t.replace(bracket, (m, inner) => (alwaysNoise.test(inner) ? '' : m));
    for (let i = 0; i < 6; i++) {
      let changed = false;
      const b = trailBracket.exec(t);
      if (b && b.index > 0 && stripTrack(b[1])) { t = t.slice(0, b.index).trimEnd(); changed = true; }
      const d = dashTail.exec(t);
      if (d && trackNoise.test(d[1]) && !trackDistinct.test(d[1])) { t = t.slice(0, d.index).trimEnd(); changed = true; }
      const f = featTail.exec(t);
      if (f && f.index > 0) { t = t.slice(0, f.index).trimEnd(); changed = true; }
      if (!changed) break;
    }
    t = t.trim();
    return t || title.trim();
  }
  function artistKey(name) {
    let k = alnum(name);
    if (!k) return fold(name.trim());
    if (k.startsWith('the') && k.length > 6) k = k.slice(3);
    return k;
  }
  const sameArtist = (a, b) => a === b || (a.length >= 3 && b.length >= 3 && (a.includes(b) || b.includes(a)));

  // The records of `extra` that are not already in `base`: same title and artist within 60 s = same play.
  // One base record absorbs one extra record, so a real repeat stays (HistoryMerge.fill).
  const TOLERANCE = 60;
  function fill(base, extra) {
    const groups = new Map();
    for (const r of base.slice().sort(byTs)) {
      const k = alnum(cleanTrack(r.track));
      let g = groups.get(k);
      if (!g) { g = { t: [], a: [], u: [] }; groups.set(k, g); }
      g.t.push(r.ts); g.a.push(artistKey(r.artist)); g.u.push(false);
    }
    const out = [];
    for (const r of extra.slice().sort(byTs)) {
      const g = groups.get(alnum(cleanTrack(r.track)));
      let hit = -1;
      if (g) {
        let lo = 0, hi = g.t.length;
        while (lo < hi) { const m = (lo + hi) >>> 1; if (g.t[m] < r.ts - TOLERANCE) lo = m + 1; else hi = m; }
        const a = artistKey(r.artist);
        let best = Infinity;
        for (let i = lo; i < g.t.length && g.t[i] <= r.ts + TOLERANCE; i++) {
          if (!g.u[i] && sameArtist(g.a[i], a)) { const d = Math.abs(g.t[i] - r.ts); if (d < best) { best = d; hit = i; } }
        }
        if (hit >= 0) g.u[hit] = true;
      }
      if (hit < 0) out.push(r);
    }
    return out;
  }

  // Same play twice in one service (same second, title and artist): kept once, like the app's store.
  function dedupe(list) {
    const seen = new Set();
    const out = [];
    for (const r of list) {
      const k = r.ts + '\u0001' + r.track + '\u0001' + r.artist;
      if (!seen.has(k)) { seen.add(k); out.push(r); }
    }
    return out;
  }
  const byTs = (a, b) => a.ts - b.ts;

  // ── Network ─────────────────────────────────────────────────────────────────────────────────
  class StopError extends Error {}
  class UserError extends Error {}
  class BlockedError extends Error {}
  let stopFlag = false;
  const checkStop = () => { if (stopFlag) throw new StopError('stopped'); };

  // GET with 3 tries for network errors, server errors and rate limits. `parse` may throw UserError.
  async function getJson(url, opts) {
    let last = null;
    for (let attempt = 0; attempt < 4; attempt++) {
      checkStop();
      try {
        const res = await fetch(url, opts);
        if (res.status === 429) {
          const wait = Number(res.headers.get('X-RateLimit-Reset-In')) || 2 + attempt * 3;
          await sleep(wait * 1000);
          continue;
        }
        if (res.status === 204) return null;
        // ListenBrainz may answer with a "verifying your browser" page instead of JSON.
        if (!/json/i.test(res.headers.get('Content-Type') || '')) throw new BlockedError('html');
        const body = await res.json().catch(() => null);
        return { status: res.status, body };
      } catch (e) {
        if (e instanceof BlockedError) throw e;
        last = e;
        await sleep(800 * (attempt + 1));
      }
    }
    throw last || new Error('network');
  }

  // Last.fm: page 1 gives the page count, then 4 pages at a time.
  async function fetchLastFm(user, key, from, to, progress) {
    const call = async (page) => {
      const q = new URLSearchParams({
        method: 'user.getrecenttracks', user, api_key: key, format: 'json', limit: '200', page: String(page), to: String(to),
      });
      if (from) q.set('from', String(from));
      for (let attempt = 0; attempt < 4; attempt++) {
        const r = await getJson(LFM_API + '?' + q.toString());
        const b = r && r.body;
        if (b && b.error) {
          if (b.error === 6) throw new UserError(tr('bk.err.lfm_user', 'Utilisateur Last.fm introuvable : {u}.', { u: user }));
          if (b.error === 10 || b.error === 26) throw new UserError(tr('bk.err.lfm_key', 'Cette clé API Last.fm ne fonctionne pas. Ouvre « Clé API Last.fm » et colle la tienne.'));
          if (b.error === 17) throw new UserError(tr('bk.err.lfm_private', 'Ce profil Last.fm cache ses écoutes récentes.'));
          await sleep(1500 * (attempt + 1)); // 8, 11, 16, 29: Last.fm is busy, try again
          continue;
        }
        if (b && b.recenttracks) return b.recenttracks;
        await sleep(1500 * (attempt + 1));
      }
      throw new Error('Last.fm page ' + page);
    };
    const rows = (rt) => {
      let t = rt.track || [];
      if (!Array.isArray(t)) t = [t];
      const out = [];
      for (const x of t) {
        if (x['@attr'] && x['@attr'].nowplaying) continue;
        const ts = Number(x.date && x.date.uts);
        if (!ts) continue;
        out.push({
          ts,
          track: String(x.name || ''),
          artist: String((x.artist && (x.artist['#text'] || x.artist.name)) || ''),
          album: String((x.album && x.album['#text']) || ''),
        });
      }
      return out;
    };

    const first = await call(1);
    const attr = first['@attr'] || {};
    const pages = Math.max(1, Number(attr.totalPages) || 1);
    const total = Number(attr.total) || 0;
    const all = rows(first);
    progress(all.length, total);
    let next = 2;
    const worker = async () => {
      while (next <= pages) {
        const p = next++;
        const rt = await call(p);
        for (const r of rows(rt)) all.push(r);
        progress(all.length, total);
      }
    };
    await Promise.all([worker(), worker(), worker(), worker()]);
    return all;
  }

  // ListenBrainz: 1000 listens a page, walking back in time with max_ts (no token needed, listens are public).
  // Its listen count endpoint cannot be read from a browser (no CORS), so the bar follows time instead:
  // each page says when the oldest listen is.
  async function fetchListenBrainz(user, token, from, to, progress) {
    try {
      return await lbPages(user, token, from, to, progress);
    } catch (e) {
      if (e instanceof StopError || e instanceof UserError) throw e;
      // Refused (bot check, no CORS header) or down: the token is what lets the API know who asks.
      throw new UserError(token
        ? tr('bk.err.lb_blocked_token', 'ListenBrainz refuse la demande pour le moment. Vérifie ton jeton ou réessaie dans quelques minutes.')
        : tr('bk.err.lb_blocked', 'ListenBrainz refuse la demande. Ouvre « Jeton ListenBrainz », colle ton jeton et réessaie.'));
    }
  }
  async function lbPages(user, token, from, to, progress) {
    const enc = encodeURIComponent(user);
    const opts = token ? { headers: { Authorization: 'Token ' + token } } : undefined;
    const out = [];
    let max = to + 1;
    let oldest = 0;
    progress(0, 0);
    for (;;) {
      const q = new URLSearchParams({ count: '1000', max_ts: String(max) });
      const r = await getJson(LB_API + '/user/' + enc + '/listens?' + q.toString(), opts);
      if (!r) break;
      if (r.status === 404) throw new UserError(tr('bk.err.lb_user', 'Utilisateur ListenBrainz introuvable : {u}.', { u: user }));
      if (r.status !== 200) throw new Error('ListenBrainz HTTP ' + r.status);
      const payload = (r.body && r.body.payload) || {};
      if (!oldest) oldest = Math.max(Number(payload.oldest_listen_ts) || 0, from || 0);
      const ls = payload.listens || [];
      if (!ls.length) break;
      let reached = false;
      for (const l of ls) {
        const ts = Number(l.listened_at);
        if (!ts) continue;
        if (from && ts < from) { reached = true; continue; }
        const m = l.track_metadata || {};
        out.push({ ts, track: String(m.track_name || ''), artist: String(m.artist_name || ''), album: String(m.release_name || '') });
      }
      const last = Number(ls[ls.length - 1].listened_at);
      const span = to - oldest;
      progress(out.length, 0, span > 0 && last ? Math.min(1, (to - last) / span) : null);
      if (reached || ls.length < 1000 || !last) break;
      max = last;
      await sleep(250);
    }
    return out;
  }

  // ── Files ───────────────────────────────────────────────────────────────────────────────────
  const pad = (n) => String(n).padStart(2, '0');
  const today = () => { const d = new Date(); return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()); };
  const safe = (s) => String(s || 'scrobbles').replace(/[^\w.-]+/g, '_');

  function download(name, text, type) {
    const blob = new Blob([text], { type });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = name;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 4000);
  }

  // The app's backup file: one entry per year, each one a JSON text {v:2, ts, ok, data:[[ts,track,artist,album]]}.
  // Years are split in local time, like the app. A year cut by the chosen dates is marked not complete,
  // so the app downloads the rest of it at its next sync.
  function buildLastStats(r) {
    const years = new Map();
    for (const s of r.list) {
      const y = new Date(s.ts * 1000).getFullYear();
      if (!years.has(y)) years.set(y, []);
      years.get(y).push([s.ts, s.track, s.artist, s.album]);
    }
    const fromYear = r.from ? new Date(r.from * 1000).getFullYear() : null;
    const toYear = r.partialEnd ? new Date(r.to * 1000).getFullYear() : null;
    const now = Date.now();
    const scrobbles = {};
    const sorted = [...years.keys()].sort((a, b) => a - b);
    for (const y of sorted) {
      const ok = y !== fromYear && y !== toYear;
      scrobbles['year_' + y] = JSON.stringify({ v: 2, ts: now, ok, data: years.get(y) });
    }
    scrobbles.meta = JSON.stringify({ ts: now, data: { loaded_years: sorted, last_sync_ts: now } });
    return JSON.stringify({
      app: 'LastStats',
      version: '4',
      exported_at: new Date().toISOString(),
      source: r.main,
      username: r.users[r.main] || '',
      api_key: '',
      prefs: {},
      scrobbles,
    });
  }

  // Texts of the Excel file and of the report, in the page's language.
  function labels() {
    const l = lang();
    return {
      lang: l, rtl: document.documentElement.dir === 'rtl',
      colDate: tr('bk.x.date', 'Date'), colArtist: tr('bk.x.artist', 'Artiste'), colTrack: tr('bk.x.track', 'Titre'),
      colAlbum: tr('bk.x.album', 'Album'), colSource: tr('bk.x.source', 'Source'), colPlays: tr('bk.x.plays', 'Écoutes'),
      sheetScrobbles: tr('bk.x.sheet_scrobbles', 'Scrobbles'), sheetArtists: tr('bk.x.sheet_artists', 'Artistes'),
      sheetTracks: tr('bk.x.sheet_tracks', 'Titres'), sheetAlbums: tr('bk.x.sheet_albums', 'Albums'),
      reportTitle: tr('bk.r.title', 'Mon historique d’écoute'), total: tr('bk.res.total', 'scrobbles au total'),
      artists: tr('bk.r.artists', 'artistes'), tracks: tr('bk.r.tracks', 'titres'), albums: tr('bk.r.albums', 'albums'),
      perDay: tr('bk.r.per_day', 'écoutes par jour'), byYear: tr('bk.r.by_year', 'Par année'), topsTitle: tr('bk.r.tops', 'Classements'),
      topArtists: tr('bk.r.top_artists', 'Artistes les plus écoutés'), topTracks: tr('bk.r.top_tracks', 'Titres les plus écoutés'),
      topAlbums: tr('bk.r.top_albums', 'Albums les plus écoutés'), history: tr('bk.r.history', 'Historique complet'),
      search: tr('bk.r.search', 'Rechercher un titre, un artiste, un album…'), page: tr('bk.r.page', 'Page {p} sur {n}'),
      madeWith: tr('bk.r.made_with', 'Créé avec'),
    };
  }
  const baseName = (r) => 'scrobbles_' + safe(r.users[r.main]) + '_' + today();
  function downloadBlob(name, blob) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = name;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 4000);
  }

  const FORMATS = {
    laststats: (r) => download('laststats_backup_' + today() + '.json', buildLastStats(r), 'application/json'),
    xlsx: (r) => downloadBlob(baseName(r) + '.xlsx', window.BkExport.xlsx(r, labels())),
    html: (r) => download(baseName(r) + '.html', window.BkExport.report(r, labels()), 'text/html;charset=utf-8'),
    // PDF: the report laid out for paper, opened in a new tab where the browser's print dialog saves it as PDF.
    // That is the only way every alphabet (Japanese, Arabic...) shows right without shipping huge fonts.
    pdf: (r) => {
      const blob = new Blob([window.BkExport.report(r, labels(), { print: true })], { type: 'text/html;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const w = window.open(url, '_blank');
      if (!w) { downloadBlob(baseName(r) + '_print.html', blob); setStatus(tr('bk.err.popup', 'Ton navigateur a bloqué le nouvel onglet : ouvre le fichier téléchargé puis choisis « Enregistrer au format PDF » dans l’impression.'), 'error'); }
      setTimeout(() => URL.revokeObjectURL(url), 120000);
    },
  };

  // ── Page ────────────────────────────────────────────────────────────────────────────────────
  let running = false;
  let result = null;

  const el = {
    lfmUser: $('bk-lfm-user'), lfmKey: $('bk-lfm-key'), lbUser: $('bk-lb-user'), lbToken: $('bk-lb-token'),
    mainBox: $('bk-main'), rangeTo: $('bk-to'), rangeFrom: $('bk-from'), rangeBox: $('bk-range-dates'),
    start: $('bk-start'), stop: $('bk-stop'), status: $('bk-status'), progress: $('bk-progress'),
    result: $('bk-result'), summary: $('bk-summary'),
  };
  const state = { main: 'lfm', range: 'all' };

  function setSeg(box, value) {
    box.querySelectorAll('[data-value]').forEach((b) => {
      const on = b.dataset.value === value;
      b.classList.toggle('is-active', on);
      b.setAttribute('aria-checked', on ? 'true' : 'false');
    });
  }
  function bindSeg(id, key, after) {
    const box = $(id);
    box.addEventListener('click', (e) => {
      const b = e.target.closest('[data-value]');
      if (!b || running) return;
      state[key] = b.dataset.value;
      setSeg(box, state[key]);
      save();
      if (after) after();
    });
  }

  function refreshForm() {
    const both = el.lfmUser.value.trim() && el.lbUser.value.trim();
    el.mainBox.hidden = !both;
    el.rangeBox.hidden = state.range !== 'dates';
    el.start.disabled = running || !(el.lfmUser.value.trim() || el.lbUser.value.trim());
  }

  function save() {
    try {
      localStorage.setItem(STORE, JSON.stringify({
        lfm: el.lfmUser.value.trim(), lb: el.lbUser.value.trim(), main: state.main,
      }));
    } catch (e) {}
  }
  function load() {
    try {
      const s = JSON.parse(localStorage.getItem(STORE) || '{}');
      if (s.lfm) el.lfmUser.value = s.lfm;
      if (s.lb) el.lbUser.value = s.lb;
      if (s.main === 'lb' || s.main === 'lfm') state.main = s.main;
    } catch (e) {}
  }

  // Built-in Last.fm key, when the site publishes one (data/keys.json, made at deploy time).
  let siteKeys = null;
  async function siteKey() {
    if (siteKeys === null) {
      try {
        const r = await fetch('data/keys.json', { cache: 'no-store' });
        const j = r.ok ? await r.json() : {};
        siteKeys = Array.isArray(j.lastfm) ? j.lastfm.filter(Boolean) : [];
      } catch (e) { siteKeys = []; }
    }
    return siteKeys.length ? siteKeys[Math.floor(Math.random() * siteKeys.length)] : '';
  }

  // One row per service: name, count and a bar.
  function progressRow(id, label) {
    const row = document.createElement('div');
    row.className = 'bk-prog-row';
    row.innerHTML = '<div class="bk-prog-head"><span class="bk-prog-name"></span><span class="bk-prog-count"></span></div>' +
      '<div class="bk-bar"><div class="bk-bar-fill"></div></div>';
    row.querySelector('.bk-prog-name').textContent = label;
    el.progress.appendChild(row);
    const count = row.querySelector('.bk-prog-count');
    const bar = row.querySelector('.bk-bar-fill');
    return {
      // `fraction` is used when the total is unknown but the share of time already covered is.
      set(n, total, fraction) {
        count.textContent = total ? nf(n) + ' / ' + nf(total) : nf(n);
        const f = total ? n / total : fraction;
        if (f != null) { row.classList.remove('is-indeterminate'); bar.style.width = Math.min(100, f * 100) + '%'; }
        else row.classList.add('is-indeterminate');
      },
      done(n) { count.textContent = nf(n); bar.style.width = '100%'; row.classList.remove('is-indeterminate'); row.classList.add('is-done'); },
      fail() { row.classList.add('is-failed'); row.classList.remove('is-indeterminate'); },
    };
  }

  function setStatus(text, kind) {
    el.status.textContent = text || '';
    el.status.className = 'bk-status' + (kind ? ' is-' + kind : '');
    el.status.hidden = !text;
  }

  function dayStart(v) { const d = new Date(v + 'T00:00:00'); return Math.floor(d.getTime() / 1000); }
  function dayEnd(v) { const d = new Date(v + 'T23:59:59'); return Math.floor(d.getTime() / 1000); }

  async function start() {
    const lfm = el.lfmUser.value.trim();
    const lb = el.lbUser.value.trim();
    const token = el.lbToken.value.trim();
    if (!lfm && !lb) return;
    const now = Math.floor(Date.now() / 1000);
    let from = 0, to = now, partialEnd = false;
    if (state.range === 'dates') {
      if (el.rangeFrom.value) from = dayStart(el.rangeFrom.value);
      if (el.rangeTo.value) { to = Math.min(now, dayEnd(el.rangeTo.value)); partialEnd = to < now; }
      if (from && to < from) { setStatus(tr('bk.err.dates', 'La date de fin est avant la date de début.'), 'error'); return; }
    }
    let key = el.lfmKey.value.trim();
    if (lfm && !key) key = await siteKey();
    if (lfm && !key) {
      setStatus(tr('bk.err.no_key', 'La clé Last.fm de LastStats n’est pas disponible : ouvre « Clé API Last.fm » et colle la tienne.'), 'error');
      $('bk-key-details').open = true;
      el.lfmKey.focus();
      return;
    }

    save();
    running = true; stopFlag = false; result = null;
    el.result.hidden = true;
    el.progress.innerHTML = '';
    el.progress.hidden = false;
    el.stop.hidden = false;
    document.body.classList.add('bk-running');
    refreshForm();
    setStatus(tr('bk.status.loading', 'Téléchargement en cours. Garde cette page ouverte.'));

    const main = lfm && lb ? state.main : (lfm ? 'lfm' : 'lb');
    const jobs = [];
    const got = {};
    if (lfm) {
      const p = progressRow('lfm', 'Last.fm · ' + lfm);
      jobs.push(fetchLastFm(lfm, key, from, to, p.set).then((l) => { got.lfm = dedupe(l.sort(byTs)); p.done(got.lfm.length); }, (e) => { p.fail(); throw e; }));
    }
    if (lb) {
      const p = progressRow('lb', 'ListenBrainz · ' + lb);
      jobs.push(fetchListenBrainz(lb, token, from, to, p.set).then((l) => { got.lb = dedupe(l.sort(byTs)); p.done(got.lb.length); }, (e) => { p.fail(); throw e; }));
    }

    try {
      const settled = await Promise.allSettled(jobs);
      const bad = settled.find((s) => s.status === 'rejected');
      if (bad) { stopFlag = true; throw bad.reason; }

      const base = (got[main] || []).map((s) => Object.assign(s, { src: main }));
      const otherKey = main === 'lfm' ? 'lb' : 'lfm';
      let added = [];
      if (got[otherKey]) {
        setStatus(tr('bk.status.merging', 'Fusion des deux historiques…'));
        await sleep(30);
        added = fill(base, got[otherKey]).map((s) => Object.assign(s, { src: otherKey }));
      }
      const list = base.concat(added).sort(byTs);
      result = {
        list, main, from, to, partialEnd,
        users: Object.assign({}, lfm ? { lfm } : {}, lb ? { lb } : {}),
        counts: { lfm: got.lfm ? got.lfm.length : null, lb: got.lb ? got.lb.length : null, added: added.length, other: otherKey },
      };
      revealResult();
      setStatus('');
    } catch (e) {
      if (e instanceof StopError) setStatus(tr('bk.status.stopped', 'Téléchargement arrêté.'));
      else if (e instanceof UserError) setStatus(e.message, 'error');
      else setStatus(tr('bk.err.network', 'Le téléchargement a échoué (réseau ou service indisponible). Réessaie dans un moment.'), 'error');
    } finally {
      running = false;
      el.stop.hidden = true;
      document.body.classList.remove('bk-running');
      refreshForm();
    }
  }

  function chip(label, value) {
    const d = document.createElement('div');
    d.className = 'bk-stat';
    d.innerHTML = '<span class="bk-stat-value"></span><span class="bk-stat-label"></span>';
    d.firstChild.textContent = value;
    d.lastChild.textContent = label;
    return d;
  }

  function showResult() {
    if (!result) return;
    const r = result;
    el.summary.innerHTML = '';
    el.summary.appendChild(chip(tr('bk.res.total', 'scrobbles au total'), nf(r.list.length)));
    if (r.counts.lfm !== null) el.summary.appendChild(chip(tr('bk.res.from_lfm', 'depuis Last.fm'), nf(r.counts.lfm)));
    if (r.counts.lb !== null) el.summary.appendChild(chip(tr('bk.res.from_lb', 'depuis ListenBrainz'), nf(r.counts.lb)));
    if (r.counts.lfm !== null && r.counts.lb !== null) {
      const other = r.counts.other === 'lfm' ? 'Last.fm' : 'ListenBrainz';
      el.summary.appendChild(chip(tr('bk.res.added', 'ajoutés par {s} à la fusion', { s: other }), nf(r.counts.added)));
    }
    if (r.list.length) {
      el.summary.appendChild(chip(tr('bk.res.period', 'période'), df(r.list[0].ts) + ' → ' + df(r.list[r.list.length - 1].ts)));
    }
    el.result.querySelectorAll('[data-format]').forEach((b) => { b.disabled = !r.list.length; });
    $('bk-empty').hidden = r.list.length > 0;
    el.result.hidden = false;
  }
  function revealResult() {
    showResult();
    el.result.scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'start' });
  }

  function init() {
    if (!el.start) return;
    load();
    setSeg(el.mainBox, state.main);
    setSeg($('bk-range'), state.range);
    bindSeg('bk-main', 'main');
    bindSeg('bk-range', 'range', refreshForm);
    [el.lfmUser, el.lbUser].forEach((i) => i.addEventListener('input', () => { refreshForm(); save(); }));
    el.lfmKey.addEventListener('input', refreshForm);
    $('bk-form').addEventListener('submit', (e) => { e.preventDefault(); if (!running) start(); });
    el.stop.addEventListener('click', () => { stopFlag = true; });
    el.result.addEventListener('click', (e) => {
      const b = e.target.closest('[data-format]');
      if (b && result && FORMATS[b.dataset.format]) FORMATS[b.dataset.format](result);
    });
    window.addEventListener('beforeunload', (e) => { if (running) { e.preventDefault(); e.returnValue = ''; } });
    const placeholders = () => document.querySelectorAll('[data-i18n-ph]').forEach((i) => {
      if (!i.dataset.phFr) i.dataset.phFr = i.placeholder;
      i.placeholder = tr(i.dataset.i18nPh, i.dataset.phFr);
    });
    placeholders();
    if (window.i18n) window.i18n.onChange(() => { placeholders(); if (!el.result.hidden) showResult(); refreshForm(); });
    refreshForm();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
