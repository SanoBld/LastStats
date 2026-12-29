// The LastStats backup file, the same one the app writes and reads: a zip with history.json (every
// scrobble) and scrobbles.csv (opens anywhere). The app's zip also carries account, theme and settings files.
//
// KEEP IN SYNC WITH THE APP: system/BackupService.kt (zip, fields, scrobbles.csv) and
// data/local/ScrobblesStore.kt (history keys "year_<y>", "meta", "imported_<y>" / "imported_<source>-<y>").
// A change on one side goes on the other, so a file from either one opens on both.
(function () {
  'use strict';

  const csvDate = (ts) => new Date(ts * 1000).toISOString().replace('.000Z', 'Z');
  const quote = (s) => '"' + String(s || '').replace(/"/g, '""') + '"';

  // The files of the zip: `json` is the history part, `plays` every play ({ts, track, artist, album}).
  function files(json, plays) {
    const rows = ['date,artist,album,track'];
    for (const p of plays) rows.push(csvDate(p.ts) + ',' + quote(p.artist) + ',' + quote(p.album) + ',' + quote(p.track));
    return [{ name: 'history.json', data: json }, { name: 'scrobbles.csv', data: rows.join('\n') + '\n' }];
  }

  const isBackup = (o) => !!o && typeof o === 'object' && o.app === 'LastStats' && !!o.scrobbles && typeof o.scrobbles === 'object';

  // The plays of a backup, by source: the imported ones under their platform ("sp", "dz"...), all the
  // others (scrobbled by Last.fm or ListenBrainz) under "ls". Null when the backup has no history.
  function read(o) {
    if (!isBackup(o)) return null;
    const out = new Map();
    const seen = new Set();
    const key = (r) => r[0] + '\u0001' + r[1] + '\u0001' + r[2];
    const add = (source, rows) => {
      for (const r of rows) {
        if (!Array.isArray(r) || !Number.isFinite(r[0]) || !r[1] || !r[2] || seen.has(key(r))) continue;
        seen.add(key(r));
        if (!out.has(source)) out.set(source, []);
        out.get(source).push({ ts: r[0], track: r[1], artist: r[2], album: r[3] || '', src: source });
      }
    };
    const entries = Object.entries(o.scrobbles);
    const rowsOf = (text) => { try { const v = JSON.parse(text); return Array.isArray(v) ? v : Array.isArray(v && v.data) ? v.data : []; } catch (e) { return []; } };
    // Imported plays first: the years hold them too, and they must keep their platform
    for (const [k, v] of entries) {
      if (!k.startsWith('imported_')) continue;
      const name = k.slice(9);
      add(name.includes('-') ? name.split('-')[0] : 'sp', rowsOf(v));
    }
    for (const [k, v] of entries) if (k.startsWith('year_')) add('ls', rowsOf(v));
    return out.size ? out : null;
  }

  window.BkFormat = { files, read, isBackup };
})();
