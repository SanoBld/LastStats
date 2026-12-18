// Reads the listening history of a Spotify data export in the browser, with the same rules as the app
// (domain/SpotifyHistory.kt). Nothing is sent anywhere: the zip is opened here.
//
// Two formats exist:
// - "Extended streaming history" (Streaming_History_Audio_*.json): every play since the account was made, with the
//   album. `ts` is when the play ENDED, in UTC.
// - "Account data" (StreamingHistory_music_*.json): the last year only, without the album. `endTime` is
//   "yyyy-MM-dd HH:mm", in UTC.
// A scrobble is dated when the play started, so the time played is taken off the end time.
(function () {
  'use strict';

  // Last.fm scrobbles a track after 30 seconds: shorter plays are left out the same way.
  const MIN_MS = 30000;

  // Music history files of the export (not video, not podcasts).
  function isHistoryFile(path) {
    const name = String(path).split(/[\\/]/).pop().toLowerCase();
    if (!name.endsWith('.json')) return false;
    if (name.includes('video') || name.includes('podcast')) return false;
    return name.startsWith('streaming_history_audio') || name.startsWith('streaminghistory') || name.startsWith('endsong');
  }

  function parseBasic(s) {
    const m = /^(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2})(?::(\d{2}))?/.exec(String(s || '').trim());
    if (!m) return null;
    return Math.floor(Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +(m[6] || 0)) / 1000);
  }
  function parseIso(s) {
    const t = Date.parse(s);
    return Number.isFinite(t) ? Math.floor(t / 1000) : null;
  }
  const text = (v) => (typeof v === 'string' ? v.trim() : '');

  // One file: {plays, tooShort, podcasts} or null when it is not a Spotify listening history.
  function parse(str) {
    let items;
    try { items = JSON.parse(String(str).replace(/^\uFEFF/, '')); } catch (e) { return null; }
    if (!Array.isArray(items)) return null;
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
      const end = extended ? parseIso(o.ts) : parseBasic(o.endTime);
      if (end === null) continue;
      plays.push({ ts: end - Math.floor(ms / 1000), track, artist, album, src: 'sp' });
    }
    return known ? { plays, tooShort: short, podcasts: pods } : null;
  }

  // ── Zip ────────────────────────────────────────────────────────────────────────────────────
  class ZipUnsupported extends Error {}

  // Calls onEntry(name, text) for each wanted file of a zip, one after the other.
  async function eachZipText(buf, wanted, onEntry) {
    const v = new DataView(buf);
    const u8 = new Uint8Array(buf);
    // End of the central directory: the last "PK\x05\x06" (a comment can follow it)
    let eocd = -1;
    for (let i = buf.byteLength - 22; i >= Math.max(0, buf.byteLength - 65557); i--) {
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
      const data = u8.subarray(start, start + size);
      let str;
      if (method === 0) str = dec.decode(data);
      else if (method === 8) {
        if (typeof DecompressionStream === 'undefined') throw new ZipUnsupported('no DecompressionStream');
        const stream = new Blob([data]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
        str = await new Response(stream).text();
      } else continue;
      await onEntry(name, str);
    }
  }

  // Reads the picked files (the zip of the export or its JSON files). Returns
  // {plays, tooShort, podcasts, files} with plays oldest first; throws ZipUnsupported when the browser cannot
  // open the zip.
  async function readFiles(fileList) {
    const out = { plays: [], tooShort: 0, podcasts: 0, files: 0 };
    const add = (r) => {
      if (!r) return;
      for (const x of r.plays) out.plays.push(x);
      out.tooShort += r.tooShort;
      out.podcasts += r.podcasts;
      out.files++;
    };
    for (const f of Array.from(fileList)) {
      const buf = await f.arrayBuffer();
      const head = new Uint8Array(buf, 0, Math.min(4, buf.byteLength));
      const isZip = (head[0] === 0x50 && head[1] === 0x4b) || /\.zip$/i.test(f.name);
      // One file of the archive at a time: only its plays are kept, not its text
      if (isZip) await eachZipText(buf, isHistoryFile, (name, str) => add(parse(str)));
      else add(parse(new TextDecoder('utf-8').decode(buf)));
    }
    out.plays.sort((a, b) => a.ts - b.ts);
    return out;
  }

  window.BkSpotify = { readFiles, parse, isHistoryFile, ZipUnsupported, MIN_MS };
})();
