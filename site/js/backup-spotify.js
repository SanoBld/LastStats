// Reads the listening history files of the music platforms in the browser, with the same rules as the app
// (domain/ImportFormats.kt and domain/SpotifyHistory.kt). Nothing is sent anywhere: the files are opened here.
//
// - Spotify: the JSON files of the data export. `ts` / `endTime` is when the play ended, in UTC.
// - Deezer: the .xlsx of "My personal data", sheet "10_listeningHistory".
// - Apple Music: "Apple Music Play Activity.csv" and "Apple Music - Play History Daily Tracks.csv".
// - YouTube Music: the watch history of Google Takeout, in JSON.
// - Amazon Music: "Listening History.csv" with "Saved Music.csv" (the only one naming the artists).
// - Any CSV with a title, an artist and a date column.
// A zip of any of them can be given as it is, zips inside it included.
(function () {
  'use strict';

  // The platforms in the app's order (ImportSource). `url` is where the data is asked for.
  const SOURCES = [
    { id: 'sp', label: 'Spotify', url: 'https://www.spotify.com/account/privacy/' },
    { id: 'dz', label: 'Deezer', url: 'https://www.deezer.com/account' },
    { id: 'am', label: 'Apple Music', url: 'https://privacy.apple.com' },
    { id: 'yt', label: 'YouTube Music', url: 'https://takeout.google.com' },
    { id: 'az', label: 'Amazon Music', url: 'https://www.amazon.com/hz/privacy-central/data-requests/preview.html' },
    { id: 'csv', label: 'CSV', url: '' },
  ];

  // Last.fm scrobbles a track after 30 seconds: shorter plays are left out the same way.
  const MIN_MS = 30000;
  class ZipUnsupported extends Error {}

  const text = (v) => (typeof v === 'string' ? v.trim() : '');
  const baseName = (path) => String(path).split(/[\\/]/).pop().toLowerCase();
  const decode = (bytes) => new TextDecoder('utf-8').decode(bytes).replace(/^\uFEFF/, '');
  const result = (source, plays, short, unnamed, pods) => ({ source, plays, tooShort: short || 0, noArtist: unnamed || 0, podcasts: pods || 0 });

<<<<<<< HEAD
  // ── Day-only plays ─────────────────────────────────────────────────────────
  // Some files only say on which day a song was played (Apple Music "Daily Tracks", a CSV with dates and no
  // times). Their plays end on the last seconds of an hour, which tells them apart (HistoryMerge.isDayOnly).
  const isDayOnly = (ts) => ((ts % 3600) + 3600) % 3600 > 3590;
  // The time of the nth play (from 0) of one song on a day; dayStart is its midnight.
  const dayOnlyTime = (dayStart, hour, n) => dayStart + ((hour + n) % 24) * 3600 + 3599 - Math.min(8, Math.floor(n / 24));

=======
>>>>>>> origin/master
  // ── Dates ──────────────────────────────────────────────────────────────────
  const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
  const utc = (y, mo, d, h, mi, s) => {
    if (mo < 1 || mo > 12 || d < 1 || d > 31) return null;
<<<<<<< HEAD
    if (h === undefined) return dayOnlyTime(Date.UTC(y, mo - 1, d) / 1000, 12, 0);
    return Math.floor(Date.UTC(y, mo - 1, d, +h, +(mi || 0), +(s || 0)) / 1000);
=======
    return Math.floor(Date.UTC(y, mo - 1, d, h === undefined ? 12 : +h, +(mi || 0), +(s || 0)) / 1000);
>>>>>>> origin/master
  };
  // Unix seconds of the dates these files write. Without a time zone, the time is UTC.
  function parseDate(value) {
    const t = String(value || '').trim();
    if (!t) return null;
    if (/^\d+$/.test(t)) {
      const n = Number(t);
      if (n > 1e11) return Math.floor(n / 1000);
      return n > 1e8 && t.length >= 9 && t.length <= 10 ? n : null;
    }
    // ISO with its time zone
    if (/^\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}(:\d{2}(\.\d+)?)?(Z|[+-]\d{2}:?\d{2})$/i.test(t)) {
      const ms = Date.parse(t.replace(' ', 'T'));
      if (Number.isFinite(ms)) return Math.floor(ms / 1000);
    }
    let m = /^(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[ T](\d{1,2}):(\d{2})(?::(\d{2}))?)?/.exec(t);
    if (m) return utc(+m[1], +m[2], +m[3], m[4], m[5], m[6]);
    m = /^(\d{1,2})[/.](\d{1,2})[/.](\d{4}),?(?: (\d{1,2}):(\d{2})(?::(\d{2}))?)?/.exec(t);
    if (m) return utc(+m[3], +m[2], +m[1], m[4], m[5], m[6]);
    m = /^(\d{1,2}) ([A-Za-z]{3})[a-z]* (\d{4}),? (\d{1,2}):(\d{2})/.exec(t);
    if (m) return utc(+m[3], MONTHS.indexOf(m[2].toLowerCase()) + 1, +m[1], m[4], m[5]);
    return null;
  }

  // ── Spotify ────────────────────────────────────────────────────────────────
  // Music history files of the export (not video, not podcasts).
  function isSpotifyFile(path) {
    const name = baseName(path);
    if (!name.endsWith('.json') || name.includes('video') || name.includes('podcast')) return false;
    return name.startsWith('streaming_history_audio') || name.startsWith('streaminghistory') || name.startsWith('endsong');
  }
  function parseSpotify(items) {
    const plays = [];
    let short = 0, pods = 0, known = false;
    for (const o of items) {
      if (!o || typeof o !== 'object') continue;
      const extended = 'ts' in o && 'ms_played' in o;
      const basic = 'endTime' in o && 'msPlayed' in o;
      if (!extended && !basic) continue;
      known = true;
      const ms = Number(extended ? o.ms_played : o.msPlayed) || 0;
      const track = text(extended ? o.master_metadata_track_name : o.trackName);
      const artist = text(extended ? o.master_metadata_album_artist_name : o.artistName);
      const album = extended ? text(o.master_metadata_album_album_name) : '';
      // Podcast episodes and audiobooks have no track name
      if (!track || !artist) { pods++; continue; }
      if (ms < MIN_MS) { short++; continue; }
      const end = parseDate(extended ? o.ts : o.endTime);
      if (end === null) continue;
      plays.push({ ts: end - Math.floor(ms / 1000), track, artist, album });
    }
    return known ? result('sp', plays, short, 0, pods) : null;
  }

  // ── YouTube Music ──────────────────────────────────────────────────────────
  // "Watched X" in the languages Takeout writes it in, and the French "X consulté".
  const WATCHED = ['Watched ', 'Listened to ', 'Vous avez regardé ', 'Vous avez écouté ', 'A regardé ', 'Regardé : ', 'Has visto ', 'Viste ',
    'Angesehen: ', 'Hai guardato ', 'Assistiu a ', 'Assistiu ', 'Bekeken: ', 'Obejrzano: ', 'Вы посмотрели ', 'Просмотрено: '];
  function parseYouTube(items) {
    const plays = [];
    let unnamed = 0;
    for (const o of items) {
      if (!o || typeof o !== 'object' || typeof o.titleUrl !== 'string') continue;
      if (o.header !== 'YouTube Music' && !o.titleUrl.startsWith('https://music.youtube.com/')) continue;
      if (typeof o.title !== 'string') continue;
      const lead = WATCHED.find((w) => o.title.startsWith(w));
      const title = (lead ? o.title.slice(lead.length) : o.title.replace(/ consulté\(s\)$/, '')).trim();
      const channel = text(o.subtitles && o.subtitles[0] && o.subtitles[0].name);
      const artist = channel.replace(/ - Topic$/, '').replace(/VEVO$/, '').trim();
      // A video that was taken down only shows its address
      if (!artist || title.startsWith('https://')) { unnamed++; continue; }
      const ts = parseDate(o.time);
      if (ts === null) continue;
      plays.push({ ts, track: title, artist, album: '' });
    }
    return plays.length ? result('yt', plays, 0, unnamed) : null;
  }

  // ── CSV ────────────────────────────────────────────────────────────────────
  // Rows of a CSV text: quoted fields, doubled quotes, "," ";" or tab.
  function parseCsv(src) {
    const first = src.slice(0, (src.indexOf('\n') + 1 || src.length + 1) - 1);
    const count = (c) => first.split(c).length;
    const sep = [',', ';', '\t'].reduce((a, b) => (count(b) > count(a) ? b : a));
    const rows = [];
    let row = [], field = '', quoted = false;
    const endRow = () => {
      row.push(field); field = '';
      if (row.some((v) => v)) rows.push(row);
      row = [];
    };
    for (let i = 0; i < src.length; i++) {
      const c = src[i];
      if (quoted) {
        if (c !== '"') field += c;
        else if (src[i + 1] === '"') { field += '"'; i++; } else quoted = false;
      } else if (c === '"' && !field) quoted = true;
      else if (c === sep) { row.push(field); field = ''; } else if (c === '\n') endRow();
      else if (c !== '\r') field += c;
    }
    endRow();
    return rows;
  }
  const table = (rows) => {
    const header = rows[0].map((h) => String(h).trim().toLowerCase());
    return { col: (...names) => { for (const n of names) { const i = header.indexOf(n); if (i >= 0) return i; } return -1; }, body: rows.slice(1) };
  };
  // "None" and "Not Available" are how Deezer and Amazon write "nothing"
  const at = (r, i) => {
    const v = i < 0 ? '' : String(r[i] === undefined ? '' : r[i]).trim();
    return v === 'None' || v === 'Not Available' ? '' : v;
  };
  const num = (v) => (v !== '' && Number.isFinite(Number(v)) ? Number(v) : null);

  // Rows with a title, an artist and a date, whatever wrote them. Deezer's sheet comes here too.
  function parseGeneric(rows, deezer) {
    const t = table(rows);
    const title = t.col('song title', 'track', 'track name', 'track_name', 'title', 'song', 'song name', 'titre', 'titre de la chanson', 'titre du morceau', 'trackname');
    const artist = t.col('artist', 'artist name', 'artist_name', 'artists', 'artiste', 'artistname', "nom de l'artiste");
    const date = t.col('uts', 'date', 'timestamp', 'utc_time', 'played at', 'played_at', 'listened_at', 'time', 'datetime', "date d'écoute", 'endtime', 'ts');
    if (title < 0 || artist < 0 || date < 0) return null;
    const album = t.col('album title', 'album', 'album name', 'album_name', "titre de l'album");
    // Seconds in Deezer's sheet; "ms" columns elsewhere
    const seconds = t.col('listening time', "temps d'écoute", "durée d'écoute", 'seconds played');
    const millis = t.col('ms_played', 'ms played', 'msplayed', 'play duration milliseconds');
    const plays = [];
<<<<<<< HEAD
    // Plays of the same song on a day written without times: how many so far
    const sameDay = new Map();
=======
>>>>>>> origin/master
    let short = 0;
    for (const r of t.body) {
      const track = at(r, title), by = at(r, artist);
      if (!track || !by) continue;
      const sec = num(at(r, seconds)), ms = num(at(r, millis));
      // -1 means "not written down", not "not listened to"
      if ((sec !== null && sec >= 0 && sec * 1000 < MIN_MS) || (ms !== null && ms >= 0 && ms < MIN_MS)) { short++; continue; }
<<<<<<< HEAD
      let ts = parseDate(at(r, date));
      if (ts === null) continue;
      if (isDayOnly(ts) && !at(r, date).includes(':')) {
        const id = ts + '\u0001' + track + '\u0001' + by;
        const n = sameDay.get(id) || 0;
        sameDay.set(id, n + 1);
        ts = dayOnlyTime(ts - (ts % 86400), 12, n);
      }
=======
      const ts = parseDate(at(r, date));
      if (ts === null) continue;
>>>>>>> origin/master
      plays.push({ ts, track, artist: by, album: at(r, album) });
    }
    if (!plays.length && !short) return null;
    return result(deezer || (seconds >= 0 && t.col('isrc') >= 0) ? 'dz' : 'csv', plays, short, 0);
  }

  // Apple's two logs tell the same plays. "Play Activity" has one row per event with its time; recent ones often
  // lack the artist, which "Daily Tracks" writes ("Artist - Title", one row per day). The one naming most plays is kept.
  function appleFiles() {
    let activity = null, daily = null;
    return {
      take(rows) {
        const t = table(rows);
        const description = t.col('track description');
        const song = t.col('song name'), start = t.col('event start timestamp'), end = t.col('event end timestamp');
        const played = t.col('play duration milliseconds');
        const plays = [];
        let short = 0, unnamed = 0;
        if (description >= 0 && t.col('date played') >= 0) {
          const date = t.col('date played'), count = t.col('play count'), hours = t.col('hours');
          for (const r of t.body) {
            const label = at(r, description), cut = label.indexOf(' - '), day = at(r, date);
            if (cut < 0 || day.length < 8) continue;
            const c = num(at(r, count)), n = c === null ? 1 : Math.floor(c);
            if (n <= 0 || (num(at(r, played)) || 0) < MIN_MS) { short++; continue; }
            const iso = /^\d+$/.test(day) ? day.slice(0, 4) + '-' + day.slice(4, 6) + '-' + day.slice(6, 8) : day.slice(0, 10);
            const h = parseInt(at(r, hours).split(',')[0], 10);
            const hour = Number.isFinite(h) ? Math.min(23, Math.max(0, h)) : 12;
<<<<<<< HEAD
            const midnight = parseDate(iso + ' 00:00');
            if (midnight === null) continue;
            // The plays of a day share one row: one time each so they all count
            for (let i = 0; i < Math.min(n, 200); i++) plays.push({ ts: dayOnlyTime(midnight, hour, i), track: label.slice(cut + 3).trim(), artist: label.slice(0, cut).trim(), album: '' });
=======
            const ts = parseDate(iso + ' ' + String(hour).padStart(2, '0') + ':00');
            if (ts === null) continue;
            // The plays of a day share one row: spread a few minutes apart so each one counts
            for (let i = 0; i < Math.min(n, 200); i++) plays.push({ ts: ts + i * 200, track: label.slice(cut + 3).trim(), artist: label.slice(0, cut).trim(), album: '' });
>>>>>>> origin/master
          }
          daily = result('am', plays, short, 0);
          return true;
        }
        if (song < 0 || (start < 0 && end < 0) || played < 0) return false;
        const artist = t.col('artist name'), container = t.col('container artist name');
        const album = t.col('album name', 'container album name'), event = t.col('event type');
        for (const r of t.body) {
          const type = at(r, event);
          if (type && type !== 'PLAY_END') continue;
          const track = at(r, song);
          if (!track) continue;
          const ms = num(at(r, played)) || 0;
          if (ms < MIN_MS) { short++; continue; }
          const by = at(r, artist) || at(r, container);
          if (!by) { unnamed++; continue; }
          let ts = parseDate(at(r, start));
          if (ts === null) { const e = parseDate(at(r, end)); ts = e === null ? null : e - Math.floor(ms / 1000); }
          if (ts === null) continue;
          plays.push({ ts, track, artist: by, album: at(r, album) });
        }
        activity = result('am', plays, short, unnamed);
        return true;
      },
      result() {
        if (!activity || !daily) return activity || daily;
        return activity.plays.length >= daily.plays.length * 0.8 ? activity : daily;
      },
    };
  }

  // Amazon's history names the artist by an id only: "Saved Music" says who it is.
  function amazonFiles() {
    let history = null;
    const artistById = new Map(), byTrackId = new Map();
    return {
      take(file, rows) {
        const t = table(rows);
        if (t.col('product name') >= 0 && t.col('listen duration in milliseconds') >= 0) { history = t; return true; }
        const artistId = t.col('artist asin'), artist = t.col('artist name');
        if (artistId >= 0 && artist >= 0) {
          const id = t.col('asin'), album = t.col('album name');
          for (const r of t.body) {
            const by = at(r, artist);
            if (!by) continue;
            if (at(r, artistId)) artistById.set(at(r, artistId), by);
            if (at(r, id)) byTrackId.set(at(r, id), [by, at(r, album)]);
          }
          return true;
        }
        // The other files of the archive are not histories
        return file === 'playlists.csv' || file === 'playlist metadata.csv';
      },
      result() {
        const t = history;
        if (!t) return null;
        const id = t.col('asin'), artistId = t.col('artist asin'), title = t.col('product name');
        const date = t.col('date'), listened = t.col('listen duration in milliseconds');
        const plays = [];
        let short = 0, unnamed = 0;
        for (const r of t.body) {
          const track = at(r, title);
          if (!track) continue;
          if ((num(at(r, listened)) || 0) < MIN_MS) { short++; continue; }
          const known = byTrackId.get(at(r, id));
          const by = known ? known[0] : artistById.get(at(r, artistId));
          if (!by) { unnamed++; continue; }
          const ts = parseDate(at(r, date));
          if (ts === null) continue;
          plays.push({ ts, track, artist: by, album: known ? known[1] : '' });
        }
        return result('az', plays, short, unnamed);
      },
    };
  }

  // ── Zip ────────────────────────────────────────────────────────────────────
  // Calls onEntry(name, bytes) for each wanted file of a zip, one after the other.
  async function eachEntry(u8, wanted, onEntry) {
    const v = new DataView(u8.buffer, u8.byteOffset, u8.byteLength);
    // End of the central directory: the last "PK\x05\x06" (a comment can follow it)
    let eocd = -1;
    for (let i = u8.length - 22; i >= Math.max(0, u8.length - 65557); i--) {
      if (v.getUint32(i, true) === 0x06054b50) { eocd = i; break; }
    }
    if (eocd < 0) throw new Error('not a zip');
    const count = v.getUint16(eocd + 10, true);
    let p = v.getUint32(eocd + 16, true);
    const dec = new TextDecoder('utf-8');
    for (let n = 0; n < count; n++) {
      if (v.getUint32(p, true) !== 0x02014b50) throw new Error('bad zip');
      const method = v.getUint16(p + 10, true);
      const size = v.getUint32(p + 20, true);
      const nameLen = v.getUint16(p + 28, true);
      const extraLen = v.getUint16(p + 30, true);
      const commentLen = v.getUint16(p + 32, true);
      const local = v.getUint32(p + 42, true);
      const name = dec.decode(u8.subarray(p + 46, p + 46 + nameLen));
      p += 46 + nameLen + extraLen + commentLen;
      if (name.endsWith('/') || !wanted(name)) continue;
      const start = local + 30 + v.getUint16(local + 26, true) + v.getUint16(local + 28, true);
      let data = u8.subarray(start, start + size);
      if (method === 8) {
        if (typeof DecompressionStream === 'undefined') throw new ZipUnsupported('no DecompressionStream');
        const stream = new Blob([data]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
        data = new Uint8Array(await new Response(stream).arrayBuffer());
      } else if (method !== 0) continue;
      await onEntry(name, data);
    }
  }
  const isZip = (u8) => u8[0] === 0x50 && u8[1] === 0x4b;

  // ── Excel ──────────────────────────────────────────────────────────────────
  const unescapeXml = (s) => (s.indexOf('&') < 0 ? s : s
    .replace(/&#x([0-9a-f]+);/gi, (m, h) => String.fromCodePoint(parseInt(h, 16)))
    .replace(/&#(\d+);/g, (m, d) => String.fromCodePoint(Number(d)))
    .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, '&'));
  const inner = (xml) => Array.from(xml.matchAll(/<(?:x:)?t(?: [^>]*)?>([\s\S]*?)<\/(?:x:)?t>/g), (m) => unescapeXml(m[1])).join('');
  // Excel date number (days since 1899-12-30) written as text
  const excelDate = (v) => {
    const d = Number(v);
    return v !== '' && d >= 30000 && d <= 80000 ? String(Math.floor((d - 25569) * 86400)) : v;
  };
  // The first sheet of an .xlsx that reads as a listening history (Deezer's "10_listeningHistory").
  async function parseXlsx(u8) {
    let shared = [], workbook = '';
    const sheets = [];
    try {
      await eachEntry(u8, (n) => n.startsWith('xl/') && n.endsWith('.xml'), (name, data) => {
        if (name === 'xl/sharedStrings.xml') shared = Array.from(decode(data).matchAll(/<(?:x:)?si>([\s\S]*?)<\/(?:x:)?si>/g), (m) => inner(m[1]));
        else if (name.startsWith('xl/worksheets/')) sheets.push(decode(data));
        else if (name === 'xl/workbook.xml') workbook = decode(data);
      });
    } catch (e) { if (e instanceof ZipUnsupported) throw e; return null; }
    for (const xml of sheets) {
      const rows = [];
      for (const row of xml.matchAll(/<(?:x:)?row[ >][\s\S]*?<\/(?:x:)?row>/g)) {
        const cells = [];
        for (const cell of row[0].matchAll(/<(?:x:)?c ([^>]*?)(?:\/>|>([\s\S]*?)<\/(?:x:)?c>)/g)) {
          const attrs = cell[1], body = cell[2] || '';
          let column = 0;
          for (const ch of (/r="([A-Z]+)/.exec(attrs) || ['', ''])[1]) column = column * 26 + (ch.charCodeAt(0) - 64);
          while (cells.length < column - 1) cells.push('');
          const value = (/<(?:x:)?v>([\s\S]*?)<\/(?:x:)?v>/.exec(body) || ['', ''])[1];
          if (attrs.includes('t="s"')) cells.push(shared[Number(value)] || '');
          else if (attrs.includes('t="inlineStr"')) cells.push(inner(body));
          else cells.push(unescapeXml(value));
        }
        rows.push(cells);
      }
      if (rows.length < 2) continue;
      const date = rows[0].findIndex((h) => ['date', "date d'écoute"].includes(String(h).trim().toLowerCase()));
      if (date < 0) continue;
      for (let i = 1; i < rows.length; i++) if (rows[i][date]) rows[i][date] = excelDate(rows[i][date]);
      const found = parseGeneric(rows, workbook.includes('listeningHistory'));
      if (found) return found;
    }
    return null;
  }

  // ── One picked file ────────────────────────────────────────────────────────
  const wantedInZip = (path) => {
    const n = baseName(path);
    if (n.startsWith('.') || path.startsWith('__MACOSX')) return false;
    return /\.(zip|json|xlsx|csv)$/.test(n);
  };
<<<<<<< HEAD
  // Two exports often have the same name (my_spotify_data.zip): size and date tell them apart.
  const fileId = (f) => f.name + '|' + f.size + '|' + f.lastModified;
=======
>>>>>>> origin/master
  // {source, plays (oldest first), tooShort, podcasts, noArtist, name}, or null when nothing in it is a history.
  async function readFile(f) {
    const parts = [];
    const apple = appleFiles(), amazon = amazonFiles();
    async function one(path, data, depth) {
      const file = baseName(path);
      const zip = file.endsWith('.zip') || (depth === 0 && isZip(data));
      if (file.endsWith('.xlsx')) {
        const r = await parseXlsx(data);
        if (r) parts.push(r);
      } else if (zip) {
        if (depth >= 3) return;
        // An .xlsx renamed or picked without its extension is a zip too
        const sheet = depth === 0 && !file.endsWith('.zip') ? await parseXlsx(data) : null;
        if (sheet) parts.push(sheet);
        else await eachEntry(data, wantedInZip, (p, b) => one(p, b, depth + 1));
      } else if (file.endsWith('.json')) {
        let items;
        try { items = JSON.parse(decode(data)); } catch (e) { return; }
        if (!Array.isArray(items)) return;
        // Inside an archive only the history files of Spotify are read as such
        const r = (depth === 0 || isSpotifyFile(path) ? parseSpotify(items) : null) || parseYouTube(items);
        if (r) parts.push(r);
      } else if (file.endsWith('.csv') || file.endsWith('.txt')) {
        const rows = parseCsv(decode(data));
        if (rows.length > 1 && !apple.take(rows) && !amazon.take(file, rows)) {
          const r = parseGeneric(rows);
          if (r) parts.push(r);
        }
      }
    }
    await one(f.name, new Uint8Array(await f.arrayBuffer()), 0);
    for (const r of [apple.result(), amazon.result()]) if (r) parts.push(r);
    if (!parts.length) return null;
    // One platform per file: the one with the most plays
    const bySource = new Map();
    for (const p of parts) bySource.set(p.source, (bySource.get(p.source) || []).concat(p));
    const size = (list) => list.reduce((n, p) => n + p.plays.length, 0);
    const best = [...bySource.values()].reduce((a, b) => (size(b) > size(a) ? b : a));
    const out = result(best[0].source, [], 0, 0, 0);
    for (const p of best) {
      for (const x of p.plays) out.plays.push(x);
      out.tooShort += p.tooShort; out.podcasts += p.podcasts; out.noArtist += p.noArtist;
    }
    for (const x of out.plays) x.src = out.source;
    out.plays.sort((a, b) => a.ts - b.ts);
    out.name = f.name;
<<<<<<< HEAD
    out.id = fileId(f);
=======
>>>>>>> origin/master
    return out;
  }

  // Reads the picked files. Amazon's and Apple's CSVs picked side by side (not zipped) are read together.
  async function readFiles(fileList) {
    const files = Array.from(fileList);
    const csv = files.filter((f) => /\.csv$/i.test(f.name));
    const out = [];
    let rest = files;
    if (csv.length > 1) {
      const apple = appleFiles(), amazon = amazonFiles(), used = [];
      for (const f of csv) {
        const rows = parseCsv(decode(new Uint8Array(await f.arrayBuffer())));
        if (rows.length > 1 && (apple.take(rows) || amazon.take(baseName(f.name), rows))) used.push(f);
      }
      for (const r of [apple.result(), amazon.result()]) {
        if (!r || !r.plays.length) continue;
        for (const x of r.plays) x.src = r.source;
        r.plays.sort((a, b) => a.ts - b.ts);
        r.name = used.map((f) => f.name).join(', ');
<<<<<<< HEAD
        r.id = used.map(fileId).join(',');
=======
>>>>>>> origin/master
        out.push(r);
      }
      if (out.length) rest = files.filter((f) => !used.includes(f));
    }
    const failed = [];
    for (const f of rest) {
      const r = await readFile(f);
      if (r && r.plays.length) out.push(r); else failed.push(f.name);
    }
    return { files: out, failed };
  }

<<<<<<< HEAD
  window.BkImport = { SOURCES, readFiles, ZipUnsupported, parseDate, isDayOnly, dayOnlyTime, MIN_MS };
=======
  window.BkImport = { SOURCES, readFiles, ZipUnsupported, parseDate, MIN_MS };
>>>>>>> origin/master
})();
