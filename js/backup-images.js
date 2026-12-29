// Pictures of the scrobble backup page (backup.html): artist photos and covers of the most played
// artists, tracks and albums, for the HTML report, the PDF and the Excel file.
// Same search as the app (shared/.../data/remote/ImageService.kt): the services are asked in the app's
// order, and a result only counts when its title and artist really match. Only the services a browser
// may call are here: YouTube Music refuses web pages, and TheAudioDB pictures cannot be read by a page
// (no CORS header), so both stay in the app only.
// Each picture is made small (a square JPEG) so it can be put inside the files.
(function () {
  'use strict';

  // The app's order (ImageService.defaultOrder / artistDefault), without the two services above.
  const SOURCES = ['apple', 'deezer', 'musicbrainz', 'wikipedia', 'lastfm'];
  const ARTIST_ORDER = ['apple', 'deezer', 'musicbrainz', 'wikipedia', 'lastfm'];
  const NAMES = { apple: 'Apple Music', deezer: 'Deezer', musicbrainz: 'MusicBrainz', wikipedia: 'Wikipedia', lastfm: 'Last.fm' };
  const SIZE = 160; // pixels of the square kept for each picture
  const PER_KIND = 50; // the most played artists, tracks and albums that get a picture

  // The search itself: matching, services, ask(). A function on its own (no outside names) so the HTML
  // report can carry a copy of it (imageCore.toString()) and find the pictures of its other rows when opened.
  function imageCore() {
    'use strict';
    const LASTFM_PLACEHOLDER = '2a96cbd8b46e442fc41c2b86b821562f';
    // ── Matching, as in the app ─────────────────────────────────────────────────────────────────
    const fold = (s) => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '');
    function normalize(s) {
      const n = fold(s).toLowerCase().trim().replace(/^(the|a|le|la|les)\s+/, '');
      return n.replace(/[^\p{L}\p{N}]/gu, '');
    }
    const QUALIFIER = /\s*[([].*?[)\]]/g;
    const TITLE_TAIL = /\s+[-–—]\s+(single|ep|deluxe|remaster\w*|live|mono|stereo|version|edition|bonus|expanded|anniversary|\d{4}).*$/i;
    const FEAT_TAIL = /\s+(feat\.?|ft\.?|featuring)\s.*$/i;
    const CREDIT_SPLIT = /\s*(?:,|&|;|\/|\bfeat\.?|\bft\.?|\bfeaturing\b|\bwith\b|\bx\b|\band\b)\s*/i;
    function titleKey(s) {
      const k = normalize(String(s || '').replace(QUALIFIER, '').replace(TITLE_TAIL, '').replace(FEAT_TAIL, ''));
      return k || normalize(s);
    }
    const sameTitle = (a, b) => { const x = titleKey(a); return !!x && x === titleKey(b); };
    const artistKey = (s) => normalize(String(s || '').replace(QUALIFIER, '').replace(/&/g, ' and ').replace(/\+/g, ' and '));
    const sameArtist = (a, b) => { const x = artistKey(a); return !!x && x === artistKey(b); };
    function words(s) {
      return new Set(String(s || '').replace(/[([].*?[)\]]/g, ' ').split(/[^\p{L}\p{N}]+/u).map(normalize).filter(Boolean));
    }
    function sharesAllWords(a, b) {
      const x = words(a), y = words(b);
      if (!x.size || !y.size) return false;
      const small = x.size <= y.size ? x : y, big = small === x ? y : x;
      return [...small].join('').length >= 3 && [...small].every((w) => big.has(w));
    }
    function creditMatch(expected, candidate) {
      if (sameArtist(expected, candidate) || sharesAllWords(expected, candidate)) return true;
      return String(candidate || '').split(CREDIT_SPLIT).some((p) => p.trim() && (sameArtist(expected, p) || sharesAllWords(expected, p)));
    }

    // ── Network ─────────────────────────────────────────────────────────────────────────────────
    class Throttled extends Error {}
    const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    // A refusal for too many requests often comes without a CORS header: the page then only sees a
    // network error. Both count as a strike against the service (see collect).
    async function json(url) {
      let res;
      try { res = await fetch(url); } catch (e) { throw new Throttled('network'); }
      if (res.status === 403 || res.status === 429 || res.status === 503) throw new Throttled(String(res.status));
      if (!res.ok) return null;
      return res.json().catch(() => null);
    }
    // Deezer gives no CORS header but answers in JSONP (its official way for web pages).
    let jsonpN = 0;
    function jsonp(url) {
      return new Promise((resolve) => {
        const name = '__bkDz' + (++jsonpN);
        const s = document.createElement('script');
        const done = (v) => { clearTimeout(t); delete window[name]; s.remove(); resolve(v); };
        const t = setTimeout(() => done(null), 10000);
        window[name] = (v) => done(v);
        s.onerror = () => done(null);
        s.src = url + (url.includes('?') ? '&' : '?') + 'output=jsonp&callback=' + name;
        document.head.appendChild(s);
      });
    }
    // MusicBrainz allows one request a second.
    let mbNext = 0;
    async function mbJson(url, again) {
      const wait = mbNext - Date.now();
      mbNext = Math.max(Date.now(), mbNext) + 1100;
      if (wait > 0) await sleep(wait);
      try {
        return await json(url);
      } catch (e) {
        if (again) throw e;
        mbNext = Date.now() + 2500; // "busy": one more try after a pause
        return mbJson(url, true);
      }
    }
    const qs = (o) => new URLSearchParams(o).toString();

    // ── Services ────────────────────────────────────────────────────────────────────────────────
    async function itunes(term, entity, attribute, expectArtist, expectTitle) {
      const q = { term, entity, limit: '8', media: 'music' };
      if (attribute) q.attribute = attribute;
      const j = await json('https://itunes.apple.com/search?' + qs(q));
      for (const r of (j && j.results) || []) {
        if (expectArtist && !(entity === 'musicArtist' ? sameArtist(expectArtist, r.artistName) : creditMatch(expectArtist, r.artistName))) continue;
        if (expectTitle && !sameTitle(expectTitle, entity === 'song' ? r.trackName : r.collectionName)) continue;
        const raw = r.artworkUrl100 || '';
        if (raw) return raw.replace('100x100bb', '600x600bb').replace('100x100', '600x600');
      }
      return '';
    }
    // Deezer allows 50 requests every 5 seconds: one every 125 ms stays under it. Past it, it answers
    // "quota" (error code 4) instead of results: wait for the window to pass and ask again.
    let dzNext = 0;
    async function deezerList(path, q, again) {
      const wait = dzNext - Date.now();
      dzNext = Math.max(Date.now(), dzNext) + 125;
      if (wait > 0) await sleep(wait);
      const j = await jsonp('https://api.deezer.com' + path + '?' + qs({ q, limit: '10' }));
      if (j && j.error && j.error.code === 4) {
        if (again) throw new Throttled('quota');
        dzNext = Math.max(dzNext, Date.now() + 5000);
        return deezerList(path, q, true);
      }
      return (j && j.data) || [];
    }
    async function deezerArtist(artist) {
      let best = null;
      for (const it of await deezerList('/search/artist', artist)) {
        if (!sameArtist(artist, it.name)) continue;
        const pic = it.picture_big || it.picture_xl || '';
        if (!pic || pic.includes('/images/artist//')) continue;
        if (!best || (it.nb_fan || 0) > (best.nb_fan || 0)) best = it;
      }
      return best ? best.picture_big || best.picture_xl : '';
    }
    async function deezerAlbum(album, artist) {
      for (const it of await deezerList('/search/album', artist + ' ' + album)) {
        if (!sameTitle(album, it.title) || !creditMatch(artist, it.artist && it.artist.name)) continue;
        const c = it.cover_big || it.cover_xl || '';
        if (c && !c.includes('/images/cover//')) return c;
      }
      return '';
    }
    async function deezerTrack(track, artist) {
      for (const it of await deezerList('/search/track', artist + ' ' + track)) {
        if (!sameTitle(track, it.title) || !creditMatch(artist, it.artist && it.artist.name)) continue;
        const c = (it.album && (it.album.cover_big || it.album.cover_xl)) || '';
        if (c && !c.includes('/images/cover//')) return c;
      }
      return '';
    }
    async function mbArtist(artist) {
      const j = await mbJson('https://musicbrainz.org/ws/2/artist/?' + qs({ query: 'artist:"' + artist + '"', limit: '5', fmt: 'json' }));
      const cand = ((j && j.artists) || []).find((a) => sameArtist(artist, a.name));
      if (!cand) return '';
      const rel = await mbJson('https://musicbrainz.org/ws/2/artist/' + cand.id + '?' + qs({ inc: 'url-rels', fmt: 'json' }));
      const img = ((rel && rel.relations) || []).find((x) => x.type === 'image');
      const page = img && img.url && img.url.resource;
      if (!page || !page.includes('/wiki/')) return '';
      const title = decodeURIComponent(page.split('/wiki/').pop());
      const c = await json('https://commons.wikimedia.org/w/api.php?' + qs({ action: 'query', titles: title, prop: 'imageinfo', iiprop: 'url', iiurlwidth: '400', format: 'json', origin: '*' }));
      for (const p of Object.values((c && c.query && c.query.pages) || {})) {
        const info = p.imageinfo && p.imageinfo[0];
        if (info) return info.thumburl || info.url || '';
      }
      return '';
    }
    async function mbAlbum(album, artist) {
      const j = await mbJson('https://musicbrainz.org/ws/2/release/?' + qs({ query: 'release:"' + album + '" AND artist:"' + artist + '"', limit: '6', fmt: 'json' }));
      for (const c of (j && j.releases) || []) {
        if (!sameTitle(album, c.title)) continue;
        const ok = (c['artist-credit'] || []).some((a) => creditMatch(artist, a.name) || creditMatch(artist, a.artist && a.artist.name));
        if (ok && c.id) return 'https://coverartarchive.org/release/' + c.id + '/front-250';
      }
      return '';
    }
    const MUSIC_HINTS = ['singer', 'musician', 'band', 'rapper', 'songwriter', 'composer', 'dj', 'record producer', 'music group', 'vocalist',
      'guitarist', 'drummer', 'rock band', 'pop group', 'album', 'song by', 'music duo', 'hip hop group', 'girl group', 'boy band', 'instrumentalist', 'orchestra'];
    async function wikipedia(query, expect, isArtist) {
      const j = await json('https://en.wikipedia.org/w/api.php?' + qs({
        action: 'query', generator: 'search', gsrsearch: query, gsrlimit: '5', prop: 'pageimages|pageterms', piprop: 'thumbnail',
        pithumbsize: '400', wbptterms: 'description', format: 'json', origin: '*',
      }));
      const pages = Object.values((j && j.query && j.query.pages) || {}).sort((a, b) => (a.index || 99) - (b.index || 99));
      for (const p of pages) {
        const thumb = p.thumbnail && p.thumbnail.source;
        if (!thumb) continue;
        if (!(isArtist ? sameArtist(expect, p.title) : sameTitle(expect, p.title))) continue;
        const desc = String((p.terms && p.terms.description && p.terms.description[0]) || '').toLowerCase();
        if (desc && !MUSIC_HINTS.some((h) => desc.includes(h))) continue;
        return thumb;
      }
      return '';
    }
    // Last.fm has no artist photos any more (a grey star for everyone): albums and tracks only.
    async function lastfm(kind, name, artist, key) {
      if (!key || kind === 'artists') return '';
      const method = kind === 'albums' ? 'album.getinfo' : 'track.getinfo';
      const q = { method, api_key: key, artist, format: 'json', autocorrect: '1' };
      q[kind === 'albums' ? 'album' : 'track'] = name;
      const j = await json('https://ws.audioscrobbler.com/2.0/?' + qs(q));
      const imgs = (j && (kind === 'albums' ? j.album && j.album.image : j.track && j.track.album && j.track.album.image)) || [];
      const big = imgs.map((i) => i['#text']).filter(Boolean).pop() || '';
      return big && !big.includes(LASTFM_PLACEHOLDER) ? big : '';
    }

    function ask(id, kind, name, artist, key) {
      switch (id) {
        case 'apple':
          if (kind === 'artists') return itunes(name, 'musicArtist', 'artistTerm', name, null);
          return itunes(artist + ' ' + name, kind === 'albums' ? 'album' : 'song', null, artist, name);
        case 'deezer':
          return kind === 'artists' ? deezerArtist(name) : kind === 'albums' ? deezerAlbum(name, artist) : deezerTrack(name, artist);
        case 'musicbrainz':
          return kind === 'artists' ? mbArtist(name) : kind === 'albums' ? mbAlbum(name, artist) : Promise.resolve('');
        case 'wikipedia':
          if (kind === 'artists') return wikipedia(name, name, true);
          return wikipedia(artist + ' ' + name + (kind === 'albums' ? ' album' : ' song'), name, false);
        case 'lastfm':
          return lastfm(kind, name, artist, key);
        default:
          return Promise.resolve('');
      }
    }

    return { ask, Throttled };
  }
  const { ask, Throttled } = imageCore();

  // A small square JPEG of the picture (cropped to the middle), or null when it cannot be read.
  async function thumb(url) {
    try {
      const res = await fetch(url, { mode: 'cors' });
      if (!res.ok) return null;
      const bmp = await createImageBitmap(await res.blob());
      const side = Math.min(bmp.width, bmp.height);
      const c = document.createElement('canvas');
      c.width = c.height = SIZE;
      c.getContext('2d').drawImage(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side, 0, 0, SIZE, SIZE);
      bmp.close && bmp.close();
      const blob = await new Promise((r) => c.toBlob(r, 'image/jpeg', 0.85));
      if (!blob) return null;
      const bytes = new Uint8Array(await blob.arrayBuffer());
      let bin = '';
      for (let i = 0; i < bytes.length; i += 32768) bin += String.fromCharCode.apply(null, bytes.subarray(i, i + 32768));
      return { url, bytes, data: 'data:image/jpeg;base64,' + btoa(bin) };
    } catch (e) {
      return null;
    }
  }

  // Key of an entry of BkExport.tops(): kind letter (as in the report: a, t, b) + the lower case names.
  const LETTER = { artists: 'a', tracks: 't', albums: 'b' };
  const keyOf = (kind, label) => LETTER[kind] + '|' + label.map((x) => String(x || '').trim().toLowerCase()).join('\u0001');

  /**
   * Pictures of the PER_KIND most played artists, tracks and albums.
   * opts: {sources: ids in order, lfmKey, onProgress(f), stop()}. Returns a Map keyOf -> {url, bytes, data}.
   * A service that starts refusing (too many requests) is left out for the rest of the run.
   */
  async function collect(r, opts) {
    const T = window.BkExport.tops(r.list);
    const chosen = SOURCES.filter((id) => opts.sources.includes(id));
    const jobs = [];
    for (const kind of ['artists', 'tracks', 'albums']) {
      for (const e of T[kind].slice(0, PER_KIND)) jobs.push({ kind, label: e.label });
    }
    const out = new Map();
    const off = new Set(); // services left out for the rest of the run (3 refusals)
    const strikes = {};
    let done = 0, next = 0;
    const one = async (job) => {
      const [name, artist] = job.label;
      const order = (job.kind === 'artists' ? ARTIST_ORDER : SOURCES).filter((id) => chosen.includes(id));
      for (const id of order) {
        if (off.has(id) || (opts.stop && opts.stop())) continue;
        let url = '';
        try {
          url = await ask(id, job.kind, name, artist || '', opts.lfmKey);
        } catch (e) {
          if (e instanceof Throttled && (strikes[id] = (strikes[id] || 0) + 1) >= 3) off.add(id);
        }
        if (!url) continue;
        const t = await thumb(url);
        if (t) { t.source = id; out.set(keyOf(job.kind, job.label), t); return; }
      }
    };
    const worker = async () => {
      while (next < jobs.length) {
        if (opts.stop && opts.stop()) return;
        const job = jobs[next++];
        await one(job);
        done++;
        if (opts.onProgress) opts.onProgress(done / jobs.length);
      }
    };
    await Promise.all([worker(), worker(), worker(), worker()]);
    return out;
  }

  window.BkImages = { SOURCES, ARTIST_ORDER, NAMES, ask, collect, keyOf, PER_KIND, coreSource: imageCore.toString() };
})();
