// The history given to share.html, kept on this device only (IndexedDB), so the file is picked once.
// backup.html also puts the fetched history here before opening share.html.
(function () {
  'use strict';
  const DB = 'ls_share', STORE = 'data', KEY = 'history';
  function open() {
    return new Promise((ok, no) => {
      const r = indexedDB.open(DB, 1);
      r.onupgradeneeded = () => r.result.createObjectStore(STORE);
      r.onsuccess = () => ok(r.result);
      r.onerror = () => no(r.error);
    });
  }
  async function run(mode, fn) {
    const db = await open();
    try {
      return await new Promise((ok, no) => {
        const t = db.transaction(STORE, mode);
        const q = fn(t.objectStore(STORE));
        t.oncomplete = () => ok(q.result);
        t.onerror = t.onabort = () => no(t.error);
      });
    } finally {
      db.close();
    }
  }
  // One row per play, [time, title, artist, album]: much smaller than objects
  const save = (plays, meta) => run('readwrite', (s) => s.put(Object.assign({ rows: plays.map((p) => [p.ts, p.track, p.artist, p.album || '']) }, meta), KEY));
  async function load() {
    try {
      const v = await run('readonly', (s) => s.get(KEY));
      if (!v || !v.rows || !v.rows.length) return null;
      return { name: v.name || '', service: v.service || '', plays: v.rows.map((r) => ({ ts: r[0], track: r[1], artist: r[2], album: r[3] })) };
    } catch (e) { return null; }
  }
  const clear = () => run('readwrite', (s) => s.delete(KEY));
  window.BkShareStore = { save, load, clear };
})();
