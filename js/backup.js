// Scrobble backup page (backup.html).
// Downloads the whole listening history from Last.fm, ListenBrainz, Sonosphere and/or teal.fm, straight from the browser, adds the
// plays of the data exports of other platforms if files are picked (js/backup-spotify.js), joins them in the order the person
// chose, like the app does (domain/HistoryMerge.kt), then offers several files.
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
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

  const LFM_API = 'https://ws.audioscrobbler.com/2.0/';
  const LB_API = 'https://api.listenbrainz.org/1';
  // Sonosphere answers with the same API as ListenBrainz
  const SONO_API = 'https://sonosphere.fm/1';
  // teal.fm has no server of its own: plays are public records of an AT Protocol (Bluesky) account
  const BSKY_API = 'https://public.api.bsky.app/xrpc';
  const PLC = 'https://plc.directory/';
  const TEAL_COLLECTIONS = ['fm.teal.feed.play', 'fm.teal.alpha.feed.play'];
  const STORE = 'ls_backup_form';
  // The services read from an account, in their default order of priority
  const ACCOUNTS = ['lfm', 'lb', 'sono', 'teal'];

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
  // Same text, or (both at least 4 characters) one character added, removed or changed:
  // "Ke$ha" / "Kesha" (HistoryMerge.near).
  function near(a, b) {
    if (a === b) return true;
    if (a.length < 4 || b.length < 4 || Math.abs(a.length - b.length) > 1) return false;
    let i = 0, j = 0, diff = 0;
    while (i < a.length && j < b.length) {
      if (a[i] === b[j]) { i++; j++; continue; }
      if (++diff > 1) return false;
      if (a.length > b.length) i++;
      else if (a.length < b.length) j++;
      else { i++; j++; }
    }
    return diff + (a.length - i) + (b.length - j) <= 1;
  }
  const sameArtist = (a, b) => a === b || (a.length >= 3 && b.length >= 3 && (a.includes(b) || b.includes(a))) || near(a, b);

  // The records of `extra` that are not already in `base`: same title and artist within 60 s = same play,
  // also when a name is written with one character apart. A day-only record (see BkImport.isDayOnly) matches
  // the same song of that day. One base record absorbs one extra record, so a real repeat stays; an exact
  // match is preferred to a near one. Same rules as the app (HistoryMerge.fill).
  // onMatch(baseRecord, extraRecord) is called for each pair found as the same play.
  const TOLERANCE = 60;
  // How far the real time of a play can be from a day-only one (time zones included).
  const DAY_WINDOW = 14 * 3600;
  function fill(base, extra, onMatch) {
    const isDayOnly = window.BkImport.isDayOnly;
    const B = base.slice().sort(byTs);
    const n = B.length;
    const ts = B.map((r) => r.ts);
    // Each name is cleaned once, and only for the plays that have to be compared
    const titleOf = new Map(), artistOf = new Map();
    const memo = (map, make, s) => { let v = map.get(s); if (v === undefined) { v = make(s); map.set(s, v); } return v; };
    const titleKey = (s) => memo(titleOf, (x) => alnum(cleanTrack(x)), s);
    const artKey = (s) => memo(artistOf, artistKey, s);
    const used = new Uint8Array(n);
    const out = [];
    const vague = [];
    for (let i = 0; i < n; i++) if (isDayOnly(ts[i])) vague.push(i);
    const firstFrom = (length, at, min) => {
      let lo = 0, hi = length;
      while (lo < hi) { const m = (lo + hi) >>> 1; if (at(m) < min) lo = m + 1; else hi = m; }
      return lo;
    };
    // Day-only plays go last: they take what the plays with a real time have left
    for (const r of extra.slice().sort((a, b) => isDayOnly(a.ts) - isDayOnly(b.ts) || a.ts - b.ts)) {
      const span = isDayOnly(r.ts) ? DAY_WINDOW : TOLERANCE;
      const lo = firstFrom(n, (i) => ts[i], r.ts - span);
      let hit = -1;
      // Most often the very same record: nothing can beat it
      for (let i = lo; i < n && ts[i] <= r.ts; i++) {
        if (!used[i] && ts[i] === r.ts && B[i].track === r.track && B[i].artist === r.artist) { hit = i; break; }
      }
      if (hit < 0 && lo < n && ts[lo] <= r.ts + span) {
        const k = titleKey(r.track), a = artKey(r.artist);
        let bestExact = false, best = Infinity;
        for (let i = lo; i < n && ts[i] <= r.ts + span; i++) {
          if (used[i]) continue;
          const bt = titleKey(B[i].track), ba = artKey(B[i].artist);
          if (!near(bt, k) || !sameArtist(ba, a)) continue;
          const exact = bt === k && ba === a;
          const d = Math.abs(ts[i] - r.ts);
          if ((exact && !bestExact) || (exact === bestExact && d < best)) { hit = i; bestExact = exact; best = d; }
        }
      }
      // A play with a real time can be one the history only knows by its day
      if (hit < 0 && span === TOLERANCE && vague.length) {
        let v = firstFrom(vague.length, (i) => ts[vague[i]], r.ts - DAY_WINDOW);
        while (hit < 0 && v < vague.length && ts[vague[v]] <= r.ts + DAY_WINDOW) {
          const j = vague[v++];
          if (!used[j] && near(titleKey(B[j].track), titleKey(r.track)) && sameArtist(artKey(B[j].artist), artKey(r.artist))) hit = j;
        }
      }
      if (hit >= 0) { used[hit] = 1; if (onMatch) onMatch(B[hit], r); } else out.push(r);
    }
    return out.sort(byTs);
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

  // GET that keeps trying through network errors, server errors and rate limits.
  // When ListenBrainz refuses requests that come too fast, its answer has no CORS header: the browser
  // then only sees a network error. So network errors are tried again too, waiting longer each time
  // (1, 2, 4, 8, 15, 15, 15 s: about a minute and a half before giving up).
  async function getJson(url, opts) {
    let last = null;
    for (let attempt = 0; attempt < 8; attempt++) {
      checkStop();
      try {
        const res = await fetch(url, opts);
        const left = Number(res.headers.get('X-RateLimit-Remaining'));
        const resetIn = Number(res.headers.get('X-RateLimit-Reset-In'));
        if (res.status === 429) {
          const wait = Number(res.headers.get('X-RateLimit-Reset-In')) || 2 + attempt * 3;
          await sleep(wait * 1000);
          continue;
        }
        // Nearly out of requests: wait for the window to reset instead of being refused.
        if (res.headers.has('X-RateLimit-Remaining') && left <= 1 && resetIn > 0) await sleep(resetIn * 1000);
        if (res.status === 204) return null;
        // ListenBrainz may answer with a "verifying your browser" page instead of JSON.
        if (!/json/i.test(res.headers.get('Content-Type') || '')) throw new BlockedError('html');
        const body = await res.json().catch(() => null);
        return { status: res.status, body };
      } catch (e) {
        if (e instanceof BlockedError) throw e;
        last = e;
        if (attempt < 7) await sleep(Math.min(15000, 1000 * 2 ** attempt));
      }
    }
    throw last || new Error('network');
  }

  // Last.fm: page 1 gives the page count, then 4 pages at a time.
  async function fetchLastFm(user, key, from, to, progress) {
    const call = async (page) => {
      const q = new URLSearchParams({
        method: 'user.getrecenttracks', user, api_key: key, format: 'json', limit: '200', page: String(page), to: String(to),
        extended: '1', // artist page and MusicBrainz id, and whether the track is loved
      });
      if (from) q.set('from', String(from));
      for (let attempt = 0; attempt < 4; attempt++) {
        const r = await getJson(LFM_API + '?' + q.toString());
        const b = r && r.body;
        if (b && b.error) {
          if (b.error === 6) throw new UserError(tr('bk.err.lfm_user', 'Utilisateur Last.fm introuvable : {u}.', { u: user }));
          if (b.error === 10 || b.error === 26) throw new UserError(tr('bk.err.lfm_key', 'Cette clé API Last.fm ne fonctionne pas. Réessayez plus tard, ou collez votre propre clé si vous avez un abonnement Last.fm Pro.'));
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
        const rec = {
          ts,
          track: String(x.name || ''),
          artist: String((x.artist && (x.artist['#text'] || x.artist.name)) || ''),
          album: String((x.album && x.album['#text']) || ''),
        };
        // Details: Last.fm page of the track, MusicBrainz ids it knows, loved or not (no duration here)
        if (x.url) rec.lfm = String(x.url);
        if (x.mbid) rec.mb = String(x.mbid);
        if (x.album && x.album.mbid) rec.mbRel = String(x.album.mbid);
        if (x.artist && x.artist.mbid) rec.mbArtist = String(x.artist.mbid);
        if (x.loved === '1') rec.loved = true;
        out.push(rec);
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
      return await lbPages(LB_API, 'ListenBrainz', user, token, from, to, progress);
    } catch (e) {
      if (e instanceof StopError || e instanceof UserError) throw e;
      // Refused (bot check, no CORS header) or down: the token is what lets the API know who asks.
      throw new UserError(token
        ? tr('bk.err.lb_blocked_token', 'ListenBrainz refuse la demande pour le moment. Vérifiez votre jeton ou réessayez dans quelques minutes.')
        : tr('bk.err.lb_blocked', 'ListenBrainz refuse la demande. Ouvrez « Jeton ListenBrainz », collez votre jeton et réessayez.'));
    }
  }
  async function fetchSonosphere(user, token, from, to, progress) {
    try {
      return await lbPages(SONO_API, 'Sonosphere', user, token, from, to, progress);
    } catch (e) {
      if (e instanceof StopError || e instanceof UserError) throw e;
      throw new UserError(tr('bk.err.sono_blocked', 'Sonosphere ne répond pas pour le moment. Réessayez dans quelques minutes.'));
    }
  }
  async function lbPages(api, name, user, token, from, to, progress) {
    const enc = encodeURIComponent(user);
    const opts = token ? { headers: { Authorization: 'Token ' + token } } : undefined;
    const out = [];
    let max = to + 1;
    let oldest = 0;
    progress(0, 0);
    for (;;) {
      const q = new URLSearchParams({ count: '1000', max_ts: String(max) });
      const r = await getJson(api + '/user/' + enc + '/listens?' + q.toString(), opts);
      if (!r) break;
      if (r.status === 404) {
        throw new UserError(api === SONO_API ? tr('bk.err.sono_user', 'Utilisateur Sonosphere introuvable : {u}.', { u: user })
          : tr('bk.err.lb_user', 'Utilisateur ListenBrainz introuvable : {u}.', { u: user }));
      }
      // Sonosphere refuses even public reads when the token is wrong
      if (r.status === 401 && api === SONO_API) throw new UserError(tr('bk.err.sono_token', 'Sonosphere refuse ce jeton. Vérifiez-le, ou laissez le champ vide.'));
      if (r.status !== 200) throw new Error(name + ' HTTP ' + r.status);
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
        const info = m.additional_info || {};
        const map = m.mbid_mapping || {};
        const rec = { ts, track: String(m.track_name || ''), artist: String(m.artist_name || ''), album: String(m.release_name || '') };
        // Details: length, player, MusicBrainz ids (ListenBrainz links most plays to MusicBrainz) and a
        // link to listen to the track (Spotify, Deezer, Tidal, YouTube...)
        const ms = Number(info.duration_ms) || (Number(info.duration) || 0) * 1000;
        if (ms > 0) rec.dur = Math.round(ms / 1000);
        const client = info.submission_client || info.media_player || info.music_service_name || '';
        if (client) rec.client = String(client);
        const mb = map.recording_mbid || info.recording_mbid;
        if (mb) rec.mb = String(mb);
        const rel = map.release_mbid || info.release_mbid;
        if (rel) rec.mbRel = String(rel);
        const am = (map.artist_mbids && map.artist_mbids[0]) || (info.artist_mbids && info.artist_mbids[0]);
        if (am) rec.mbArtist = String(am);
        const play = info.origin_url || ((map.url_rels || []).find((u) => /streaming/.test(u.type || '')) || {}).url || '';
        if (play) rec.play = String(play);
        out.push(rec);
      }
      const last = Number(ls[ls.length - 1].listened_at);
      const span = to - oldest;
      progress(out.length, 0, span > 0 && last ? Math.min(1, (to - last) / span) : null);
      if (reached || ls.length < 1000 || !last) break;
      max = last;
      await sleep(300); // a short pause between pages keeps ListenBrainz from refusing the next one
    }
    return out;
  }

  // teal.fm: the handle gives the account id (DID), the DID gives the account's server, and the server lists the
  // plays, 100 a page. No password: these records are public (app: data/remote/TealRepo.kt).
  function cleanHandle(input) {
    let t = input.trim().replace(/\/$/, '');
    if (t.includes('/profile/')) t = t.split('/profile/')[1].split('/')[0];
    t = t.replace(/^at:\/\//, '').replace(/^@/, '').trim();
    if (t.startsWith('did:')) return t;
    t = t.toLowerCase();
    return t && !t.includes('.') ? t + '.bsky.social' : t;
  }
  async function tealAccount(input) {
    const name = cleanHandle(input);
    const unknown = () => new UserError(tr('bk.err.teal_user', 'Compte introuvable : {u}. Écrivez l’identifiant complet, par exemple nom.bsky.social.', { u: name }));
    let did = name;
    if (!name.startsWith('did:')) {
      const r = await getJson(BSKY_API + '/com.atproto.identity.resolveHandle?handle=' + encodeURIComponent(name));
      did = (r && r.body && r.body.did) || '';
    }
    let url = '';
    if (did.startsWith('did:plc:')) url = PLC + did;
    else if (did.startsWith('did:web:')) url = 'https://' + did.slice(8) + '/.well-known/did.json';
    if (!url) throw unknown();
    const doc = await getJson(url);
    const service = ((doc && doc.body && doc.body.service) || []).find((x) => String(x.id).endsWith('#atproto_pds'));
    const pds = String((service && service.serviceEndpoint) || '').replace(/\/+$/, '');
    if (!pds.startsWith('https://')) throw unknown();
    return { did, pds };
  }
  async function fetchTeal(account, from, to, progress) {
    const out = [];
    progress(0, 0);
    // Records come in the order they were written, not listened to: everything is read, then cut to the dates
    for (const collection of TEAL_COLLECTIONS) {
      let cursor = '';
      do {
        checkStop();
        const q = new URLSearchParams({ repo: account.did, collection, limit: '100' });
        if (cursor) q.set('cursor', cursor);
        const r = await getJson(account.pds + '/xrpc/com.atproto.repo.listRecords?' + q.toString());
        if (!r || r.status !== 200) throw new Error('teal.fm HTTP ' + (r && r.status));
        const records = (r.body && r.body.records) || [];
        for (const record of records) {
          const v = record.value || {};
          const ts = Math.floor(Date.parse(v.playedTime) / 1000);
          const track = String(v.trackName || '').trim();
          if (!track || !(ts > 0) || ts < from || ts > to) continue;
          let artists = (v.artists || []).map((a) => String(a.artistName || '').trim()).filter(Boolean);
          if (!artists.length) artists = (v.artistNames || []).map((a) => String(a).trim()).filter(Boolean);
          const rec = { ts, track, artist: artists.join(', '), album: String(v.releaseName || '').trim() };
          if (Number(v.duration) > 0) rec.dur = Math.round(Number(v.duration));
          if (v.recordingMbId) rec.mb = String(v.recordingMbId).replace(/^mbid:/, '');
          if (v.releaseMbId) rec.mbRel = String(v.releaseMbId).replace(/^mbid:/, '');
          if (v.originUrl) rec.play = String(v.originUrl);
          if (v.submissionClientAgent) rec.client = String(v.submissionClientAgent);
          out.push(rec);
        }
        progress(out.length, 0);
        cursor = records.length ? (r.body.cursor || '') : '';
      } while (cursor);
    }
    return out;
  }

  // ── Files ───────────────────────────────────────────────────────────────────────────────────
  const pad = (n) => String(n).padStart(2, '0');
  const today = () => { const d = new Date(); return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()); };
  const safe = (s) => String(s || 'scrobbles').replace(/[^\w.-]+/g, '_');

  // The app's backup file: one entry per year, each one a JSON text {v:2, ts, ok, data:[[ts,track,artist,album]]}.
  // Years are split in local time, like the app. A year cut by the chosen dates is marked not complete,
  // so the app downloads the rest of it at its next sync.
  //
  // Plays from files are also written apart ("imported_<year>", as the app's own backups), so the app keeps them when
  // it downloads a year again. With no account, they are written only apart: the app
  // would otherwise believe those years are downloaded and never ask the service for them.
  function buildLastStats(r) {
    const years = new Map();
    const imported = new Map();
    // Imported plays are named like the app's own files: "2020" for Spotify, "dz-2020" for the others
    const put = (m, s, from) => {
      const year = new Date(s.ts * 1000).getFullYear();
      const y = !from || from === 'sp' ? year : from + '-' + year;
      if (!m.has(y)) m.set(y, []);
      m.get(y).push([s.ts, s.track, s.artist, s.album]);
    };
    // "ls": plays of an account read back from a LastStats backup. They go in the years, never apart.
    // A year with such plays holds its imported plays too, as in the app's own files
    const lsYears = new Set(r.list.filter((s) => s.src === 'ls').map((s) => new Date(s.ts * 1000).getFullYear()));
    for (const s of r.list) {
      if (r.services || lsYears.has(new Date(s.ts * 1000).getFullYear())) put(years, s);
      if (s.src !== 'ls' && !ACCOUNTS.includes(s.src)) put(imported, s, s.src);
    }
    const fromYear = r.from ? new Date(r.from * 1000).getFullYear() : null;
    const toYear = r.partialEnd ? new Date(r.to * 1000).getFullYear() : null;
    const now = Date.now();
    const scrobbles = {};
    const sorted = [...years.keys()].sort((a, b) => a - b);
    for (const y of sorted) {
      // Without an account fetched just now, the app completes the year at its next sync
      const ok = r.services && y !== fromYear && y !== toYear;
      scrobbles['year_' + y] = JSON.stringify({ v: 2, ts: now, ok, data: years.get(y) });
    }
    if (sorted.length) scrobbles.meta = JSON.stringify({ ts: now, data: { loaded_years: sorted, last_sync_ts: now } });
    for (const y of [...imported.keys()].sort()) scrobbles['imported_' + y] = JSON.stringify(imported.get(y));
    return JSON.stringify({
      app: 'LastStats',
      version: '4',
      exported_at: new Date().toISOString(),
      source: ACCOUNTS.includes(r.main) ? r.main : 'lfm',
      username: r.users[r.main] || '',
      // For teal.fm the app keeps the public account id there; the other tokens are never written
      api_key: r.main === 'teal' ? r.tealDid || '' : '',
      prefs: {},
      scrobbles,
    });
  }

  // ── Dates and lengths in the page's language ──────────────────────────────────────────────
  const dfLong = (ts) => new Intl.DateTimeFormat(lang(), { dateStyle: 'long', timeStyle: 'short' }).format(new Date(ts * 1000));
  const dfDay = (ts) => new Intl.DateTimeFormat(lang(), { dateStyle: 'long' }).format(new Date(ts * 1000));
  // "1 year and 12 days": whole years, then months, then days, between two times.
  function duration(a, b) {
    const d1 = new Date(a * 1000), d2 = new Date(b * 1000);
    let y = d2.getFullYear() - d1.getFullYear();
    let m = d2.getMonth() - d1.getMonth();
    let d = d2.getDate() - d1.getDate();
    if (d < 0) { m--; d += new Date(d2.getFullYear(), d2.getMonth(), 0).getDate(); }
    if (m < 0) { y--; m += 12; }
    const unit = (n, u) => new Intl.NumberFormat(lang(), { style: 'unit', unit: u, unitDisplay: 'long' }).format(n);
    const parts = [];
    if (y) parts.push(unit(y, 'year'));
    if (m) parts.push(unit(m, 'month'));
    if (d || !parts.length) parts.push(unit(d, 'day'));
    try { return new Intl.ListFormat(lang(), { type: 'conjunction' }).format(parts); } catch (e) { return parts.join(', '); }
  }
  const pct = (f) => new Intl.NumberFormat(lang(), { style: 'percent', maximumFractionDigits: 0 }).format(Math.max(0, Math.min(1, f)));

  // Texts of the files (Excel, web page, PDF), in the page's language.
  function labels() {
    const l = lang();
    return {
      lang: l, rtl: document.documentElement.dir === 'rtl',
      colDate: tr('bk.x.date', 'Date'), colArtist: tr('bk.x.artist', 'Artiste'), colTrack: tr('bk.x.track', 'Titre'),
      colAlbum: tr('bk.x.album', 'Album'), colSource: tr('bk.x.source', 'Source'), colPlays: tr('bk.x.plays', 'Écoutes'), colImage: tr('bk.x.image', 'Image'),
      colLength: tr('bk.x.length', 'Durée'), colPlayer: tr('bk.x.player', 'Lecteur'), colLoved: tr('bk.x.loved', 'Aimé'),
      colListen: tr('bk.x.listen', 'Écouter'), colLinks: tr('bk.x.links', 'Liens'),
      listenTime: tr('bk.r.listen_time', 'heures d’écoute'), lovedCount: tr('bk.r.loved', 'titres aimés'),
      sheetScrobbles: tr('bk.x.sheet_scrobbles', 'Scrobbles'), sheetArtists: tr('bk.x.sheet_artists', 'Artistes'),
      sheetTracks: tr('bk.x.sheet_tracks', 'Titres'), sheetAlbums: tr('bk.x.sheet_albums', 'Albums'),
      reportTitle: tr('bk.r.title', 'Mon historique d’écoute'), total: tr('bk.res.total', 'scrobbles au total'),
      artists: tr('bk.r.artists', 'artistes'), tracks: tr('bk.r.tracks', 'titres'), albums: tr('bk.r.albums', 'albums'),
      perDay: tr('bk.r.per_day', 'écoutes par jour'), byYear: tr('bk.r.by_year', 'Par année'), topsTitle: tr('bk.r.tops', 'Classements'),
      topArtists: tr('bk.r.top_artists', 'Artistes les plus écoutés'), topTracks: tr('bk.r.top_tracks', 'Titres les plus écoutés'),
      topAlbums: tr('bk.r.top_albums', 'Albums les plus écoutés'), history: tr('bk.r.history', 'Historique complet'),
      search: tr('bk.r.search', 'Rechercher un titre, un artiste, un album'), page: tr('bk.r.page', 'Page {p} sur {n}'),
      madeWith: tr('bk.r.made_with', 'Créé avec'),
      overview: tr('bk.r.overview', 'Vue d’ensemble'), byMonth: tr('bk.r.by_month', 'Par mois'),
      byHour: tr('bk.r.by_hour', 'Par heure'), byWeekday: tr('bk.r.by_weekday', 'Par jour de la semaine'),
      first: tr('bk.res.first', 'premier scrobble'), last: tr('bk.res.last', 'dernier scrobble'), length: tr('bk.res.length', 'durée'),
      activeDays: tr('bk.r.active_days', 'jours d’écoute'), bestDay: tr('bk.r.best_day', 'journée record'),
      sources: tr('bk.r.sources', 'Sources'), all: tr('bk.r.all', 'Tout'), allYears: tr('bk.r.all_years', 'Toutes les années'),
      noMatch: tr('bk.r.no_match', 'Aucun résultat'),
      firstListen: tr('bk.r.first_listen', 'première écoute'),
      periodText: (a, b) => tr('bk.r.period', 'Du {a} au {b}', { a: dfDay(a), b: dfDay(b) }),
      dateLong: dfLong, duration,
    };
  }

  const baseName = (r) => 'scrobbles_' + safe(r.users[r.main]) + '_' + today();
  function downloadBlob(name, blob) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = name;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 60000);
  }

  // Pictures of the most played artists, tracks and albums, when asked: searched once per choice of
  // services, then kept for the other files. They take the first part of the file's progress line.
  async function withImages(r, onProgress) {
    if (!imgState.on || !imgState.sources.length || !window.BkImages) { r.images = null; return onProgress; }
    const id = imgState.sources.join(',');
    if (!r.imgCache || r.imgCache.id !== id) {
      const key = el.lfmKey.value.trim() || (await siteKey());
      r.imgCache = { id, map: await window.BkImages.collect(r, { sources: imgState.sources, lfmKey: key, onProgress: (f) => onProgress(f * 0.7) }) };
    }
    r.images = r.imgCache.map;
    r.imgSources = imgState.sources.slice();
    return (f) => onProgress(0.7 + f * 0.3);
  }

  // Each format gives a file. The PDF takes a while on a big history: it reports its progress.
  const FORMATS = {
    laststats: async (r) => downloadBlob('laststats_backup_' + today() + '.zip', window.BkExport.zip(window.BkFormat.files(buildLastStats(r), r.list), 'application/zip')),
    xlsx: async (r, onProgress) => { await withImages(r, onProgress); downloadBlob(baseName(r) + '.xlsx', window.BkExport.xlsx(r, labels())); },
    html: async (r, onProgress) => { await withImages(r, onProgress); downloadBlob(baseName(r) + '.html', new Blob([await window.BkExport.report(r, labels())], { type: 'text/html;charset=utf-8' })); },
    pdf: async (r, onProgress) => { const p = await withImages(r, onProgress); downloadBlob(baseName(r) + '.pdf', await window.BkPdf.build(r, labels(), p)); },
  };

  // ── Page ────────────────────────────────────────────────────────────────────────────────────
  let running = false;
  let building = false;
  let result = null;
  const baseTitle = document.title;

  const el = {
    lfmUser: $('bk-lfm-user'), lfmKey: $('bk-lfm-key'), lbUser: $('bk-lb-user'), sonoUser: $('bk-sono-user'), sonoToken: $('bk-sono-token'), tealUser: $('bk-teal-user'), lbToken: $('bk-lb-token'),
    mainBox: $('bk-main'), rangeTo: $('bk-to'), rangeFrom: $('bk-from'), rangeBox: $('bk-range-dates'),
    start: $('bk-start'), stop: $('bk-stop'), status: $('bk-status'), progress: $('bk-progress'),
    result: $('bk-result'), summary: $('bk-summary'), notify: $('bk-notify'), notifyRow: $('bk-notify-row'),
    order: $('bk-order'), spFile: $('bk-sp-file'), spPick: $('bk-sp-pick'), spStatus: $('bk-sp-status'), files: $('bk-imp-files'),
  };
  // order: which service wins when a play is in several of them (the first keeps all its plays, the next ones
  // only add the plays missing so far). Same default as the app: Last.fm or ListenBrainz, then the files.
  const IMPORTS = window.BkImport ? window.BkImport.SOURCES : [];
  const SERVICES = ACCOUNTS.concat(IMPORTS.map((x) => x.id));
  const NAMES = { lfm: 'Last.fm', lb: 'ListenBrainz', sono: 'Sonosphere', teal: 'teal.fm' };
  IMPORTS.forEach((x) => { NAMES[x.id] = x.label; });
  const state = { order: SERVICES.slice(), range: 'all' };
  // The picked files: {source, name, plays, tooShort, podcasts, noArtist}
  let imports = [];
  // All the plays of one platform. A play in two exports of one period is kept once, even written a few
  // seconds apart (ImportedPlaysStore.add). Worked out again from the files left, so removing one loses nothing.
  function importPlays(id) {
    let out = [];
    const seen = new Set();
    for (const f of imports) {
      if (f.source !== id) continue;
      const fresh = f.plays.filter((r) => {
        const k = r.ts + '\u0001' + r.track + '\u0001' + r.artist;
        return !seen.has(k) && !!seen.add(k);
      });
      out = out.concat(fill(out, fresh)).sort(byTs);
    }
    return out;
  }
  // Pictures in the files: off by default; services in the app's order, all on
  const imgState = { on: false, sources: (window.BkImages ? window.BkImages.SOURCES : []).slice() };
  const S = window.Smooth || { show: (e) => { e.hidden = false; }, hide: (e) => { e.hidden = true; }, toggle: (e, on) => { e.hidden = !on; } };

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

  const userField = (k) => ({ lfm: el.lfmUser, lb: el.lbUser, sono: el.sonoUser, teal: el.tealUser }[k]);

  // The services filled in, in the order of priority.
  function activeOrder() {
    const on = {};
    ACCOUNTS.forEach((k) => { on[k] = !!userField(k).value.trim(); });
    imports.forEach((f) => { on[f.source] = true; });
    return state.order.filter((k) => on[k]);
  }

  // Ordered list of the services filled in: a number, the name and buttons to move it up or down.
  function renderOrder() {
    const act = activeOrder();
    el.order.innerHTML = '';
    act.forEach((k, i) => {
      const li = document.createElement('li');
      li.className = 'bk-order-row' + (i === 0 ? ' is-first' : '');
      li.innerHTML = '<span class="bk-order-n"></span><span class="bk-order-name"></span><span class="bk-order-role"></span>' +
        '<button type="button" class="bk-icon-btn md-ripple" data-move="-1"><span class="ms" aria-hidden="true">arrow_upward</span></button>' +
        '<button type="button" class="bk-icon-btn md-ripple" data-move="1"><span class="ms" aria-hidden="true">arrow_downward</span></button>';
      li.querySelector('.bk-order-n').textContent = String(i + 1);
      li.querySelector('.bk-order-name').textContent = NAMES[k];
      li.querySelector('.bk-order-role').textContent = i === 0 ? tr('bk.order.first', 'garde tout') : tr('bk.order.fills', 'complète');
      const up = li.querySelector('[data-move="-1"]'), down = li.querySelector('[data-move="1"]');
      up.disabled = running || i === 0;
      down.disabled = running || i === act.length - 1;
      up.setAttribute('aria-label', tr('bk.order.up', 'Monter {s}', { s: NAMES[k] }));
      down.setAttribute('aria-label', tr('bk.order.down', 'Descendre {s}', { s: NAMES[k] }));
      li.dataset.key = k;
      el.order.appendChild(li);
    });
  }

  // Moves a service one place among the ones filled in.
  function move(key, dir) {
    const act = activeOrder();
    const i = act.indexOf(key), j = i + dir;
    if (i < 0 || j < 0 || j >= act.length) return;
    const a = state.order.indexOf(act[i]), b = state.order.indexOf(act[j]);
    [state.order[a], state.order[b]] = [state.order[b], state.order[a]];
    save();
    refreshForm();
  }

  function refreshForm() {
    const act = activeOrder();
    S.toggle(el.mainBox, act.length >= 2);
    renderOrder();
    S.toggle(el.rangeBox, state.range === 'dates');
    el.start.disabled = running || act.length === 0;
    if (el.spPick) el.spPick.disabled = running;
    renderFiles();
  }

  // The picked files, one row each: platform, name, number of plays and a button to take it off.
  function renderFiles() {
    if (!el.files) return;
    el.files.innerHTML = '';
    el.files.hidden = !imports.length;
    imports.forEach((f, i) => {
      const li = document.createElement('li');
      li.className = 'bk-file-row';
      li.innerHTML = brandIcon(f.source) + '<span class="bk-file-info"><span class="bk-file-src"></span><span class="bk-file-meta"></span></span>' +
        '<button type="button" class="bk-icon-btn md-ripple" data-remove="' + i + '"><span class="ms" aria-hidden="true">close</span></button>';
      li.querySelector('.bk-file-src').textContent = NAMES[f.source] + ' · ' + f.name;
      let meta = tr('bk.imp.read', '{n} écoutes lues', { n: nf(f.plays.length) });
      const left = f.tooShort + f.podcasts;
      if (left) meta += ' · ' + tr('bk.sp.left', '{n} ignorées (moins de 30 s, podcasts)', { n: nf(left) });
      if (f.noArtist) meta += ' · ' + tr('bk.imp.unnamed', '{n} écoutes sans nom d’artiste dans le fichier sont ignorées.', { n: nf(f.noArtist) });
      li.querySelector('.bk-file-meta').textContent = meta;
      const b = li.querySelector('[data-remove]');
      b.disabled = running;
      b.setAttribute('aria-label', tr('bk.imp.remove', 'Retirer ce fichier') + ' : ' + f.name);
      el.files.appendChild(li);
    });
  }

  function brandIcon(id) {
    const svg = window.BrandIcons && window.BrandIcons[id];
    return svg ? '<span class="bk-brand" aria-hidden="true">' + svg + '</span>' : '<span class="bk-brand ms" aria-hidden="true">description</span>';
  }

  // Picked files are read at once, so the person sees what was found before starting.
  async function readImports(files) {
    if (!files || !files.length || !window.BkImport) return;
    const fail = (key, fallback) => { el.spStatus.className = 'bk-hint bk-sp-error'; el.spStatus.textContent = tr(key, fallback); el.spStatus.hidden = false; };
    el.spStatus.className = 'bk-hint';
    el.spStatus.textContent = tr('bk.imp.reading', 'Lecture du fichier…');
    el.spStatus.hidden = false;
    try {
      const r = await window.BkImport.readFiles(files);
      for (const f of r.files) {
        // The same file picked again replaces its earlier reading
        imports = imports.filter((x) => !(x.id === f.id && x.source === f.source));
        imports.push(f);
      }
      if (r.failed.length) {
        fail('bk.imp.bad', 'Ce fichier n’est pas un historique d’écoute reconnu. Choisissez le zip de l’export ou l’un de ses fichiers d’historique.');
        el.spStatus.textContent += ' (' + r.failed.join(', ') + ')';
      } else el.spStatus.hidden = true;
    } catch (e) {
      if (e instanceof window.BkImport.ZipUnsupported) fail('bk.sp.zip', 'Ce navigateur ne sait pas ouvrir les fichiers zip. Décompressez le fichier et choisissez ceux qu’il contient.');
      else fail('bk.sp.error', 'Le fichier n’a pas pu être lu. Il a peut-être été coupé pendant le téléchargement.');
    }
    refreshForm();
  }

  function save() {
    try {
      localStorage.setItem(STORE, JSON.stringify({
        lfm: el.lfmUser.value.trim(), lb: el.lbUser.value.trim(), sono: el.sonoUser.value.trim(), teal: el.tealUser.value.trim(),
        order: state.order, notify: el.notify.checked,
        img: imgState.on, imgSources: imgState.sources,
      }));
    } catch (e) {}
  }
  function load() {
    try {
      const s = JSON.parse(localStorage.getItem(STORE) || '{}');
      if (s.lfm) el.lfmUser.value = s.lfm;
      if (s.lb) el.lbUser.value = s.lb;
      if (s.sono) el.sonoUser.value = s.sono;
      if (s.teal) el.tealUser.value = s.teal;
      // Unknown entries are dropped and missing ones added in the default order, like the app
      let saved = Array.isArray(s.order) ? s.order : s.main === 'lb' ? ['lb', 'lfm'] : [];
      saved = saved.filter((k, i) => SERVICES.includes(k) && saved.indexOf(k) === i);
      // An account service that did not exist when the order was saved goes after the other accounts, before the files
      ACCOUNTS.filter((k) => saved.length && !saved.includes(k)).forEach((k) => {
        let after = -1;
        saved.forEach((x, i) => { if (ACCOUNTS.includes(x)) after = i; });
        saved.splice(after < 0 ? saved.length : after + 1, 0, k);
      });
      state.order = saved.concat(SERVICES.filter((k) => !saved.includes(k)));
      el.notify.checked = !!s.notify && 'Notification' in window && Notification.permission === 'granted';
      imgState.on = !!s.img;
      if (Array.isArray(s.imgSources) && window.BkImages) imgState.sources = window.BkImages.SOURCES.filter((x) => s.imgSources.includes(x));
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
    return siteKeys.length ? siteKeys[Math.floor(Date.now() / 1000) % siteKeys.length] : '';
  }

  // ── Progress: the app's wavy line, and the percentage in the tab title ──
  // Wavy line of Material 3 Expressive: a moving wave up to the progress, a small gap, then the flat track
  // with a stop dot at its end. Without a known total it runs as an indeterminate wave.
  function wave() {
    const w = document.createElement('div');
    w.className = 'bk-wave is-indeterminate';
    w.setAttribute('role', 'progressbar');
    w.setAttribute('aria-valuemin', '0');
    w.setAttribute('aria-valuemax', '100');
    w.innerHTML = '<span class="bk-wave-active"></span><span class="bk-wave-track"></span>';
    return {
      el: w,
      set(f) {
        if (f == null) { w.classList.add('is-indeterminate'); w.removeAttribute('aria-valuenow'); return; }
        w.classList.remove('is-indeterminate');
        const v = Math.max(0, Math.min(1, f));
        w.style.setProperty('--p', v);
        w.classList.toggle('is-full', v >= 1);
        w.setAttribute('aria-valuenow', String(Math.round(v * 100)));
      },
    };
  }

  const shares = new Map(); // job -> fraction done, for the tab title
  function titleProgress() {
    if (!shares.size) { document.title = baseTitle; return; }
    let sum = 0;
    shares.forEach((v) => { sum += v; });
    document.title = pct(sum / shares.size) + ' | ' + baseTitle;
  }

  // One row per service: name, count and the wavy line.
  function progressRow(id, label) {
    const row = document.createElement('div');
    row.className = 'bk-prog-row';
    row.innerHTML = '<div class="bk-prog-head"><span class="bk-prog-name"></span><span class="bk-prog-count"></span></div>';
    row.querySelector('.bk-prog-name').textContent = label;
    const w = wave();
    row.appendChild(w.el);
    el.progress.appendChild(row);
    const count = row.querySelector('.bk-prog-count');
    shares.set(id, 0);
    return {
      // `fraction` is used when the total is unknown but the share of time already covered is.
      set(n, total, fraction) {
        const f = total ? n / total : fraction;
        count.textContent = (total ? nf(n) + ' / ' + nf(total) : nf(n)) + (f != null ? ', ' + pct(f) : '');
        w.set(f == null ? null : f);
        if (f != null) { shares.set(id, Math.min(1, f)); titleProgress(); }
      },
      done(n) { count.textContent = nf(n); w.set(1); row.classList.add('is-done'); shares.set(id, 1); titleProgress(); },
      fail() { row.classList.add('is-failed'); w.set(0); },
    };
  }

  function setStatus(text, kind) {
    el.status.textContent = text || '';
    el.status.className = 'bk-status' + (kind ? ' is-' + kind : '');
    S.toggle(el.status, !!text);
  }

  // ── Notification at the end (also when the tab is in the background) ──
  const canNotify = () => 'Notification' in window && window.isSecureContext;
  async function askNotify() {
    if (!canNotify()) return false;
    if (Notification.permission === 'granted') return true;
    if (Notification.permission === 'denied') return false;
    return (await Notification.requestPermission()) === 'granted';
  }
  function notify(title, body) {
    if (!el.notify.checked || !canNotify() || Notification.permission !== 'granted') return;
    try {
      const n = new Notification(title, { body, icon: 'assets/img/favicon-light.png', tag: 'ls-backup' });
      n.onclick = () => { window.focus(); n.close(); };
    } catch (e) { /* some phones only allow notifications from an installed app */ }
  }

  function dayStart(v) { const d = new Date(v + 'T00:00:00'); return Math.floor(d.getTime() / 1000); }
  function dayEnd(v) { const d = new Date(v + 'T23:59:59'); return Math.floor(d.getTime() / 1000); }

  async function start() {
    const lfm = el.lfmUser.value.trim();
    const lb = el.lbUser.value.trim();
    const token = el.lbToken.value.trim();
    const sono = el.sonoUser.value.trim();
    const sonoToken = el.sonoToken.value.trim();
    const teal = el.tealUser.value.trim();
    if (!lfm && !lb && !sono && !teal && !imports.length) return;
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
      setStatus(tr('bk.err.no_key', 'La clé Last.fm de LastStats n’est pas disponible pour le moment.'), 'error');
      $('bk-key-details').open = true;
      el.lfmKey.focus();
      return;
    }

    save();
    running = true; stopFlag = false; result = null;
    shares.clear();
    S.hide(el.result);
    el.progress.innerHTML = '';
    S.show(el.progress);
    S.show(el.stop);
    document.body.classList.add('bk-running');
    refreshForm();
    setStatus(tr('bk.status.loading', 'Téléchargement en cours. Gardez cette page ouverte.'));

    const order = activeOrder();
    const jobs = [];
    const got = {};
    // Plays of the files in the chosen period, copied so a second run starts from the files again
    const files = order.filter((k) => !ACCOUNTS.includes(k));
    let tealDid = '';
    for (const k of files) got[k] = importPlays(k).filter((s) => s.ts >= from && s.ts <= to).map((s) => Object.assign({}, s));
    if (lfm) {
      const p = progressRow('lfm', 'Last.fm: ' + lfm);
      jobs.push(fetchLastFm(lfm, key, from, to, p.set).then((l) => { got.lfm = dedupe(l.sort(byTs)); p.done(got.lfm.length); }, (e) => { p.fail(); throw e; }));
    }
    if (lb) {
      const p = progressRow('lb', 'ListenBrainz: ' + lb);
      jobs.push(fetchListenBrainz(lb, token, from, to, p.set).then((l) => { got.lb = dedupe(l.sort(byTs)); p.done(got.lb.length); }, (e) => { p.fail(); throw e; }));
    }
    if (sono) {
      const p = progressRow('sono', 'Sonosphere: ' + sono);
      jobs.push(fetchSonosphere(sono, sonoToken, from, to, p.set).then((l) => { got.sono = dedupe(l.sort(byTs)); p.done(got.sono.length); }, (e) => { p.fail(); throw e; }));
    }
    if (teal) {
      const p = progressRow('teal', 'teal.fm: ' + cleanHandle(teal));
      jobs.push(tealAccount(teal).then((a) => { tealDid = a.did; return fetchTeal(a, from, to, p.set); })
        .then((l) => { got.teal = dedupe(l.sort(byTs)); p.done(got.teal.length); }, (e) => { p.fail(); throw e; }));
    }

    try {
      const settled = await Promise.allSettled(jobs);
      const bad = settled.find((s) => s.status === 'rejected');
      if (bad) { stopFlag = true; throw bad.reason; }

      // The first service keeps all its plays; each next one adds only the plays still missing.
      // A play found in several keeps the details only the others have (length, ids, links)
      const DETAILS = ['dur', 'client', 'mb', 'mbRel', 'mbArtist', 'play', 'lfm', 'loved'];
      const share = (b, x) => { for (const k of DETAILS) if (b[k] === undefined && x[k] !== undefined) b[k] = x[k]; };
      let list = (got[order[0]] || []).map((s) => Object.assign(s, { src: order[0] }));
      const added = {};
      for (const k of order.slice(1)) {
        setStatus(tr('bk.status.merging', 'Fusion des historiques'));
        await sleep(0);
        const extra = fill(list, got[k] || [], share).map((s) => Object.assign(s, { src: k }));
        added[k] = extra.length;
        list = list.concat(extra);
      }
      list.sort(byTs);
      // The account the app file is for: the first account service in the order
      const main = order.find((k) => ACCOUNTS.includes(k)) || order[0];
      const users = Object.assign({}, lfm ? { lfm } : {}, lb ? { lb } : {}, sono ? { sono } : {}, teal ? { teal: cleanHandle(teal) } : {});
      const fromFiles = {};
      for (const k of files) { users[k] = ''; fromFiles[k] = got[k].length; }
      result = {
        list, main, order, services: !!(lfm || lb || sono || teal), from, to, partialEnd, users, names: NAMES, tealDid,
        counts: { accounts: ACCOUNTS.filter((k) => got[k]).map((k) => [k, got[k].length]), files: fromFiles, added },
      };
      setStatus('');
      S.hide(el.progress);
      revealResult();
      notify(tr('bk.n.done_title', 'Vos scrobbles sont prêts'), tr('bk.n.done_body', '{n} scrobbles récupérés. Choisissez un format de fichier.', { n: nf(list.length) }));
    } catch (e) {
      let msg;
      if (e instanceof StopError) msg = tr('bk.status.stopped', 'Téléchargement arrêté.');
      else if (e instanceof UserError) msg = e.message;
      else msg = tr('bk.err.network', 'Le téléchargement a échoué (réseau ou service indisponible). Réessayez dans un moment.');
      setStatus(msg, e instanceof StopError ? '' : 'error');
      if (!(e instanceof StopError)) notify(tr('bk.n.fail_title', 'Le téléchargement a échoué'), msg);
    } finally {
      running = false;
      shares.clear();
      titleProgress();
      S.hide(el.stop);
      document.body.classList.remove('bk-running');
      refreshForm();
    }
  }

  function tile(label, value, wide) {
    const d = document.createElement('div');
    d.className = 'bk-stat' + (wide ? ' is-wide' : '');
    d.innerHTML = '<span class="bk-stat-value"></span><span class="bk-stat-label"></span>';
    d.firstChild.textContent = value;
    d.lastChild.textContent = label;
    return d;
  }

  function showResult() {
    if (!result) return;
    const r = result;
    el.summary.innerHTML = '';
    el.summary.appendChild(tile(tr('bk.res.total', 'scrobbles au total'), nf(r.list.length)));
    for (const [k, n] of r.counts.accounts) el.summary.appendChild(tile(tr('bk.res.from_' + k, 'depuis ' + NAMES[k]), nf(n)));
    for (const k of Object.keys(r.counts.files)) {
      el.summary.appendChild(tile(tr('bk.res.from_file', '{s}, dans vos fichiers', { s: NAMES[k] }), nf(r.counts.files[k])));
    }
    for (const k of r.order.slice(1)) {
      el.summary.appendChild(tile(tr('bk.res.added', 'ajoutés par {s} à la fusion', { s: NAMES[k] }), nf(r.counts.added[k] || 0)));
    }
    if (r.list.length) {
      const a = r.list[0].ts, b = r.list[r.list.length - 1].ts;
      el.summary.appendChild(tile(tr('bk.res.first', 'premier scrobble'), dfLong(a), true));
      el.summary.appendChild(tile(tr('bk.res.last', 'dernier scrobble'), dfLong(b), true));
      el.summary.appendChild(tile(tr('bk.res.length', 'durée'), duration(a, b), true));
    }
    el.result.querySelectorAll('[data-format]').forEach((b) => { b.disabled = !r.list.length || building; });
    $('bk-empty').hidden = r.list.length > 0;
    if ($('bk-share')) $('bk-share').hidden = !r.list.length;
  }
  function revealResult() {
    showResult();
    S.show(el.result, { scroll: true });
  }

  // A file button shows its own wavy line while the file is made.
  async function makeFile(btn) {
    if (!result || building) return;
    const kind = btn.dataset.format;
    building = true;
    el.result.querySelectorAll('[data-format]').forEach((b) => { b.disabled = true; });
    btn.classList.add('is-busy');
    const w = wave();
    w.el.classList.add('bk-file-wave');
    btn.querySelector('.bk-file-text').appendChild(w.el);
    shares.clear();
    shares.set('file', 0);
    const onProgress = (f) => { w.set(f); shares.set('file', f); titleProgress(); };
    try {
      await new Promise((res) => requestAnimationFrame(() => res())); // let the line show before the work starts
      await FORMATS[kind](result, onProgress);
      if (kind === 'pdf') notify(tr('bk.n.pdf_title', 'Votre PDF est prêt'), tr('bk.n.pdf_body', 'Il est dans vos téléchargements.'));
    } catch (e) {
      setStatus(tr('bk.err.file', 'Le fichier n’a pas pu être créé. Réessayez.'), 'error');
    } finally {
      building = false;
      shares.clear();
      titleProgress();
      w.el.remove();
      btn.classList.remove('is-busy');
      showResult();
    }
  }

  // Switch and service chips of the pictures.
  function imagesUi() {
    const sw = $('bk-img'), box = $('bk-img-sources'), chips = $('bk-img-chips');
    if (!sw || !window.BkImages) { const b = document.querySelector('.bk-img-box'); if (b) b.hidden = true; return; }
    sw.checked = imgState.on;
    box.hidden = !imgState.on;
    chips.innerHTML = '';
    window.BkImages.SOURCES.forEach((id) => {
      const c = document.createElement('button');
      c.type = 'button';
      c.className = 'bk-chip md-ripple';
      c.dataset.src = id;
      c.innerHTML = '<span class="ms" aria-hidden="true">done</span><span></span>';
      c.lastChild.textContent = window.BkImages.NAMES[id];
      c.setAttribute('aria-pressed', imgState.sources.includes(id) ? 'true' : 'false');
      c.addEventListener('click', () => {
        const on = !imgState.sources.includes(id);
        imgState.sources = window.BkImages.SOURCES.filter((x) => (x === id ? on : imgState.sources.includes(x)));
        c.setAttribute('aria-pressed', on ? 'true' : 'false');
        save();
      });
      chips.appendChild(c);
    });
    sw.addEventListener('change', () => { imgState.on = sw.checked; S.toggle(box, sw.checked); save(); });
  }

  function init() {
    if (!el.start) return;
    load();
    imagesUi();
    setSeg($('bk-range'), state.range);
    bindSeg('bk-range', 'range', refreshForm);
    el.order.addEventListener('click', (e) => {
      const b = e.target.closest('[data-move]');
      if (!b || b.disabled || running) return;
      move(b.closest('[data-key]').dataset.key, Number(b.dataset.move));
    });
    if (el.spPick && window.BkImport) {
      el.spPick.addEventListener('click', () => { if (!running) el.spFile.click(); });
      el.spFile.addEventListener('change', () => { readImports(Array.from(el.spFile.files)); el.spFile.value = ''; });
      el.files.addEventListener('click', (e) => {
        const b = e.target.closest('[data-remove]');
        if (!b || running) return;
        imports.splice(Number(b.dataset.remove), 1);
        el.spStatus.hidden = true;
        refreshForm();
      });
      document.querySelectorAll('[data-brand]').forEach((n) => { n.outerHTML = brandIcon(n.dataset.brand); });
    } else {
      const box = $('bk-sp-box');
      if (box) box.hidden = true;
    }
    [el.lfmUser, el.lbUser, el.sonoUser, el.tealUser].forEach((i) => i.addEventListener('input', () => { refreshForm(); save(); }));
    el.lfmKey.addEventListener('input', refreshForm);
    $('bk-form').addEventListener('submit', (e) => { e.preventDefault(); if (!running) start(); });
    el.stop.addEventListener('click', () => { stopFlag = true; });
    // The fetched history goes to the share page, on this device only
    const shareBtn = $('bk-share');
    if (shareBtn && window.BkShareStore) {
      shareBtn.addEventListener('click', async () => {
        if (!result || !result.list.length) return;
        const service = ACCOUNTS.includes(result.main) ? NAMES[result.main] : '';
        try {
          await window.BkShareStore.save(result.list, { name: result.users[result.main] || '', service });
          result = null; // nothing is lost by leaving: the history is stored
          location.href = 'share.html';
        } catch (e) {
          setStatus(tr('bk.err.file', 'Le fichier n’a pas pu être créé. Réessayez.'), 'error');
        }
      });
    } else if (shareBtn) shareBtn.hidden = true;
    el.result.addEventListener('click', (e) => {
      const b = e.target.closest('[data-format]');
      if (b && !b.disabled) makeFile(b);
    });
    if (canNotify()) {
      el.notify.addEventListener('change', async () => {
        if (el.notify.checked && !(await askNotify())) {
          el.notify.checked = false;
          setStatus(tr('bk.err.notify', 'Les notifications sont bloquées pour ce site dans votre navigateur.'), 'error');
        }
        save();
      });
    } else {
      el.notifyRow.hidden = true;
    }
    window.addEventListener('beforeunload', (e) => { if (running || building) { e.preventDefault(); e.returnValue = ''; } });
    const placeholders = () => document.querySelectorAll('[data-i18n-ph]').forEach((i) => {
      if (!i.dataset.phFr) i.dataset.phFr = i.placeholder;
      i.placeholder = tr(i.dataset.i18nPh, i.dataset.phFr);
    });
    placeholders();
    if (window.i18n) window.i18n.onChange(() => { placeholders(); if (result) showResult(); refreshForm(); });
    refreshForm();
  }

  onPage(init);
})();
