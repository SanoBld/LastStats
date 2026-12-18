// File builders of the scrobble backup page (backup.html): Excel workbook and HTML / PDF report.
// No library: the .xlsx is a small zip written by hand, the report is one self-contained HTML file.
// Every scrobble is {ts (unix s), track, artist, album, src ('lfm' | 'lb' | 'sp')}, sorted by time.
(function () {
  'use strict';

  // ── Counting ──────────────────────────────────────────────────────────────────────────────
  // Plays per artist / track / album, the most played first. Names that differ only by case count together.
  function tops(list) {
    const count = (keyOf, labelOf) => {
      const m = new Map();
      for (const s of list) {
        const k = keyOf(s);
        if (!k) continue;
        const e = m.get(k);
        if (e) e.n++; else m.set(k, { n: 1, label: labelOf(s), first: s.ts });
      }
      return [...m.values()].sort((a, b) => b.n - a.n || a.first - b.first);
    };
    const low = (x) => (x || '').trim().toLowerCase();
    return {
      artists: count((s) => low(s.artist), (s) => [s.artist]),
      tracks: count((s) => low(s.track) && low(s.track) + '\u0001' + low(s.artist), (s) => [s.track, s.artist]),
      albums: count((s) => low(s.album) && low(s.album) + '\u0001' + low(s.artist), (s) => [s.album, s.artist]),
    };
  }
  function perYear(list) {
    const m = new Map();
    for (const s of list) { const y = new Date(s.ts * 1000).getFullYear(); m.set(y, (m.get(y) || 0) + 1); }
    return [...m.entries()].sort((a, b) => a[0] - b[0]);
  }

  // ── Excel (.xlsx) ─────────────────────────────────────────────────────────────────────────
  const CRC = (() => {
    const t = new Uint32Array(256);
    for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; }
    return t;
  })();
  function crc32(bytes) {
    let c = 0xFFFFFFFF;
    for (let i = 0; i < bytes.length; i++) c = CRC[(c ^ bytes[i]) & 0xFF] ^ (c >>> 8);
    return (c ^ 0xFFFFFFFF) >>> 0;
  }
  // Stored zip (no compression): enough for Excel, and fast even with a million rows.
  function zip(files) {
    const enc = new TextEncoder();
    const parts = [];
    const central = [];
    let offset = 0;
    const u16 = (v) => [v & 0xFF, (v >>> 8) & 0xFF];
    const u32 = (v) => [v & 0xFF, (v >>> 8) & 0xFF, (v >>> 16) & 0xFF, (v >>> 24) & 0xFF];
    for (const f of files) {
      const name = enc.encode(f.name);
      const data = typeof f.data === 'string' ? enc.encode(f.data) : f.data;
      const crc = crc32(data);
      const head = new Uint8Array([
        ...u32(0x04034b50), ...u16(20), ...u16(0x0800), ...u16(0), ...u16(0), ...u16(0x21),
        ...u32(crc), ...u32(data.length), ...u32(data.length), ...u16(name.length), ...u16(0),
      ]);
      parts.push(head, name, data);
      central.push(new Uint8Array([
        ...u32(0x02014b50), ...u16(20), ...u16(20), ...u16(0x0800), ...u16(0), ...u16(0), ...u16(0x21),
        ...u32(crc), ...u32(data.length), ...u32(data.length), ...u16(name.length), ...u16(0), ...u16(0),
        ...u16(0), ...u16(0), ...u32(0), ...u32(offset),
      ]), name);
      offset += head.length + name.length + data.length;
    }
    const size = central.reduce((n, p) => n + p.length, 0);
    const end = new Uint8Array([
      ...u32(0x06054b50), ...u16(0), ...u16(0), ...u16(files.length), ...u16(files.length),
      ...u32(size), ...u32(offset), ...u16(0),
    ]);
    return new Blob([...parts, ...central, end], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
  }

  // Text for XML: escaped, and without the control characters XML refuses.
  const x = (v) => String(v == null ? '' : v)
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F￾￿]/g, '')
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  const col = (i) => { let s = ''; i++; while (i) { const m = (i - 1) % 26; s = String.fromCharCode(65 + m) + s; i = Math.floor((i - 1) / 26); } return s; };

  // One sheet. A cell is a string, a number, {d: excel date number}, {t: length in seconds} or {link, text}.
  // Styles: 1 = bold header, 2 = date, 3 = length (m:ss), 4 = link (blue, underlined).
  function sheet(header, rows, widths) {
    const out = [];
    out.push('<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
      '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">' +
      '<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>' +
      '<cols>' + widths.map((w, i) => '<col min="' + (i + 1) + '" max="' + (i + 1) + '" width="' + w + '" customWidth="1"/>').join('') + '</cols><sheetData>');
    const cell = (v, r, c, style) => {
      const ref = col(c) + r;
      if (v && typeof v === 'object') {
        if (v.t !== undefined) return '<c r="' + ref + '" s="3"><v>' + v.t / 86400 + '</v></c>';
        if (v.link !== undefined) {
          // A clickable link (HYPERLINK formula); an address too long for a formula stays plain text
          if (!v.link) return '<c r="' + ref + '"/>';
          const q = (t) => String(t).replace(/"/g, '""');
          if (v.link.length > 250) return cell(v.link, r, c);
          return '<c r="' + ref + '" s="4" t="str"><f>' + x('HYPERLINK("' + q(v.link) + '","' + q(v.text || v.link).slice(0, 250) + '")') + '</f><v>' + x(v.text || v.link) + '</v></c>';
        }
        return '<c r="' + ref + '" s="2"><v>' + v.d + '</v></c>';
      }
      if (typeof v === 'number') return '<c r="' + ref + '"' + (style ? ' s="' + style + '"' : '') + '><v>' + v + '</v></c>';
      return '<c r="' + ref + '" t="inlineStr"' + (style ? ' s="' + style + '"' : '') + '><is><t xml:space="preserve">' + x(v) + '</t></is></c>';
    };
    out.push('<row r="1">' + header.map((h, c) => cell(h, 1, c, 1)).join('') + '</row>');
    for (let i = 0; i < rows.length; i++) {
      const r = i + 2;
      out.push('<row r="' + r + '">' + rows[i].map((v, c) => cell(v, r, c)).join('') + '</row>');
    }
    out.push('</sheetData><autoFilter ref="A1:' + col(header.length - 1) + (rows.length + 1) + '"/></worksheet>');
    return out.join('');
  }

  const MAX_ROWS = 1048575; // Excel's limit, header excluded

  // Links of a play: its Last.fm page (made from the names when Last.fm did not give it), its MusicBrainz
  // recording, and the name of the site where it can be listened to.
  const lfmPart = (t) => encodeURIComponent(String(t || '').trim()).replace(/%20/g, '+');
  const lfmUrl = (s) => s.lfm || (s.artist && s.track ? 'https://www.last.fm/music/' + lfmPart(s.artist) + '/_/' + lfmPart(s.track) : '');
  const mbUrl = (s) => (s.mb ? 'https://musicbrainz.org/recording/' + s.mb : '');
  const hostOf = (u) => { try { return u ? new URL(u).hostname.replace(/^(www|open|music)\./, '') : ''; } catch (e) { return ''; } };
  const mmss = (sec) => Math.floor(sec / 60) + ':' + String(sec % 60).padStart(2, '0');
  // Excel date in local time (what the person sees in the app).
  const excelDate = (ts) => (ts - new Date(ts * 1000).getTimezoneOffset() * 60) / 86400 + 25569;

  function xlsx(r, L) {
    const t = tops(r.list);
    const src = { lfm: 'Last.fm', lb: 'ListenBrainz', sp: 'Spotify' };
    // Pictures, when asked: the address of each one in a last column (a workbook cannot hold them well)
    const pics = r.images && r.images.size ? r.images : null;
    const withPic = (row, kind, e) => {
      if (!pics) return row;
      const p = pics.get(window.BkImages.keyOf(kind, e.label));
      return row.concat([p ? p.url : '']);
    };
    // Every play with its details: length, player, loved, and links (Last.fm, MusicBrainz, where to listen)
    const plays = r.list.slice(-MAX_ROWS).reverse().map((s) => [
      { d: excelDate(s.ts) }, s.artist, s.track, s.album, src[s.src] || s.src,
      s.dur ? { t: s.dur } : '', s.client || '', s.loved ? '\u2665' : '',
      { link: lfmUrl(s), text: 'Last.fm' }, { link: mbUrl(s), text: s.mb ? 'MusicBrainz' : '' }, { link: s.play || '', text: hostOf(s.play) },
      s.ts,
    ]);
    const sheets = [
      { name: L.sheetScrobbles, xml: sheet([L.colDate, L.colArtist, L.colTrack, L.colAlbum, L.colSource, L.colLength, L.colPlayer, L.colLoved, 'Last.fm', 'MusicBrainz', L.colListen, 'Timestamp'],
        plays, [18, 28, 36, 32, 14, 9, 16, 8, 11, 14, 16, 13]) },
      { name: L.sheetArtists, xml: sheet(['#', L.colArtist, L.colPlays].concat(pics ? [L.colImage] : []), t.artists.slice(0, MAX_ROWS).map((e, i) => withPic([i + 1, e.label[0], e.n], 'artists', e)), [7, 40, 12, 60]) },
      { name: L.sheetTracks, xml: sheet(['#', L.colTrack, L.colArtist, L.colPlays].concat(pics ? [L.colImage] : []), t.tracks.slice(0, MAX_ROWS).map((e, i) => withPic([i + 1, e.label[0], e.label[1], e.n], 'tracks', e)), [7, 40, 30, 12, 60]) },
      { name: L.sheetAlbums, xml: sheet(['#', L.colAlbum, L.colArtist, L.colPlays].concat(pics ? [L.colImage] : []), t.albums.slice(0, MAX_ROWS).map((e, i) => withPic([i + 1, e.label[0], e.label[1], e.n], 'albums', e)), [7, 40, 30, 12, 60]) },
    ];
    // Sheet names: 31 characters at most, none of []:*?/\
    const sheetName = (s) => x(String(s).replace(/[\[\]:*?\/\\]/g, ' ').slice(0, 31));
    const files = [
      { name: '[Content_Types].xml', data: '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">' +
        '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>' +
        '<Default Extension="xml" ContentType="application/xml"/>' +
        '<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>' +
        '<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>' +
        sheets.map((s, i) => '<Override PartName="/xl/worksheets/sheet' + (i + 1) + '.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>').join('') +
        '</Types>' },
      { name: '_rels/.rels', data: '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">' +
        '<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>' },
      { name: 'xl/workbook.xml', data: '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>' +
        sheets.map((s, i) => '<sheet name="' + sheetName(s.name) + '" sheetId="' + (i + 1) + '" r:id="rId' + (i + 1) + '"/>').join('') +
        '</sheets>' +
        '</workbook>' },
      { name: 'xl/_rels/workbook.xml.rels', data: '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">' +
        sheets.map((s, i) => '<Relationship Id="rId' + (i + 1) + '" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet' + (i + 1) + '.xml"/>').join('') +
        '<Relationship Id="rId' + (sheets.length + 1) + '" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>' },
      { name: 'xl/styles.xml', data: '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">' +
        '<numFmts count="2"><numFmt numFmtId="164" formatCode="yyyy-mm-dd hh:mm"/><numFmt numFmtId="165" formatCode="[m]:ss"/></numFmts>' +
        '<fonts count="3"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font>' +
        '<font><u/><sz val="11"/><color rgb="FF0563C1"/><name val="Calibri"/></font></fonts>' +
        '<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>' +
        '<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>' +
        '<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>' +
        '<cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>' +
        '<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>' +
        '<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>' +
        '<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>' +
        '<xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs>' +
        '<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>' +
        '</styleSheet>' },
    ];
    sheets.forEach((s, i) => files.push({ name: 'xl/worksheets/sheet' + (i + 1) + '.xml', data: s.xml }));
    return zip(files);
  }

  // ── HTML report: one self-contained file with every scrobble ─────────────────────────────────
  // Same look as the site: its colours right now, its font (embedded), its shapes. All the figures,
  // charts, rankings and the history are computed when the file opens, from the scrobbles it carries.
  function tokens() {
    const cs = getComputedStyle(document.documentElement);
    const names = ['--md-primary', '--md-on-primary', '--md-primary-container', '--md-on-primary-container',
      '--md-secondary-container', '--md-on-secondary-container', '--md-tertiary-container', '--md-on-tertiary-container',
      '--md-background', '--md-on-background', '--md-on-surface', '--md-on-surface-variant', '--md-outline-variant',
      '--md-surface-container-low', '--md-surface-container', '--md-surface-container-high', '--md-surface-container-highest'];
    return names.map((n) => n + ':' + (cs.getPropertyValue(n).trim() || 'initial') + ';').join('');
  }
  const h = (v) => String(v == null ? '' : v).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  const b64 = (bytes) => { let s = ''; for (let i = 0; i < bytes.length; i += 32768) s += String.fromCharCode.apply(null, bytes.subarray(i, i + 32768)); return btoa(s); };
  async function siteFonts() {
    const get = (u) => fetch(u).then((r) => (r.ok ? r.arrayBuffer() : null)).then((b) => (b ? b64(new Uint8Array(b)) : null)).catch(() => null);
    const [reg, med, bold] = await Promise.all(['Regular', 'Medium', 'Bold'].map((w) => get('assets/fonts/GoogleSansFlex-' + w + '.woff2')));
    const face = (data, w) => (data ? "@font-face{font-family:'Google Sans Flex';font-weight:" + w + ";font-display:swap;src:url(data:font/woff2;base64," + data + ") format('woff2')}" : '');
    return face(reg, 400) + face(med, 500) + face(bold, 700);
  }

  const REPORT_CSS = `
*{box-sizing:border-box;margin:0;padding:0}
html{scroll-behavior:smooth}
body{background:var(--md-background);color:var(--md-on-background);font-family:'Google Sans Flex','Noto Sans',system-ui,-apple-system,'Segoe UI',Roboto,sans-serif;line-height:1.5;padding:0 1rem 4rem}
main{max-width:1040px;margin:0 auto}
header{text-align:center;padding:3rem 0 1.6rem}
.logo{display:inline-flex;align-items:center;font-weight:700;color:var(--md-on-primary-container);background:var(--md-primary-container);padding:.35rem .95rem;border-radius:18px;font-size:.85rem;margin-bottom:1rem}
h1{font-size:clamp(2rem,6vw,3.2rem);font-weight:500;line-height:1.15;margin-bottom:.6rem}
.sub{color:var(--md-on-surface-variant)}
.tabs{position:sticky;top:0;z-index:5;display:flex;gap:2px;justify-content:center;padding:.8rem 0;background:var(--md-background)}
.tabs button{font:inherit;font-weight:500;font-size:.92rem;border:none;cursor:pointer;min-height:44px;padding:0 1.3rem;background:var(--md-secondary-container);color:var(--md-on-secondary-container);border-radius:6px;transition:border-radius .5s cubic-bezier(.38,1.21,.22,1),background-color .2s}
.tabs button:first-child{border-radius:22px 6px 6px 22px}.tabs button:last-child{border-radius:6px 22px 22px 6px}
.tabs button.on{background:var(--md-primary);color:var(--md-on-primary)}
section.view{display:none;animation:in .45s cubic-bezier(.05,.7,.1,1)}
section.view.on{display:block}
@keyframes in{from{opacity:0;transform:translateY(10px)}to{opacity:1;transform:none}}
h2{font-size:1.3rem;font-weight:500;margin:2rem 0 1rem}
.ones{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:.6rem;margin-bottom:.6rem}
.ones[hidden]{display:none}
.one{display:flex;gap:.9rem;align-items:center;background:var(--md-secondary-container);color:var(--md-on-secondary-container);border-radius:24px;padding:.8rem}
.one div{display:flex;flex-direction:column;min-width:0}.one span{font-size:.78rem;font-weight:600;opacity:.8}
.one b{font-size:1.05rem;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.one em{font-style:normal;font-size:.85rem;opacity:.85;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.one i{font-style:normal;font-size:.8rem;font-weight:700;margin-top:.2rem}
.big{width:84px;height:84px;border-radius:18px;flex:none;object-fit:cover;background:var(--md-surface-container-high)}
.pic{width:36px;height:36px;border-radius:10px;flex:none;object-fit:cover;background:var(--md-surface-container-high)}
.round{border-radius:50%}
.nm{display:flex;align-items:center;gap:.7rem}.nm span{min-width:0}
.stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:.6rem}
.stat{background:var(--md-primary-container);color:var(--md-on-primary-container);border-radius:20px;padding:.9rem 1.1rem}
.stat.alt{background:var(--md-secondary-container);color:var(--md-on-secondary-container)}
.stat b{display:block;font-size:1.45rem;font-weight:700;font-variant-numeric:tabular-nums;line-height:1.3}
.stat.alt b{font-size:1rem;font-weight:500}
.stat span{font-size:.82rem;opacity:.85}
.card{background:var(--md-surface-container-low);border-radius:24px;padding:1.3rem 1.4rem}
.grid2{display:grid;grid-template-columns:1fr 1fr;gap:1rem}
@media(max-width:760px){.grid2{grid-template-columns:1fr}}
.rows{display:flex;flex-direction:column;gap:.45rem}
.yr{display:grid;grid-template-columns:3.4rem 1fr 5.5rem;align-items:center;gap:.8rem;font-size:.9rem}
.bar{height:12px;border-radius:6px;background:var(--md-secondary-container);overflow:hidden}
.bar i{display:block;height:100%;background:var(--md-primary);border-radius:6px}
.yr em{font-style:normal;text-align:end;color:var(--md-on-surface-variant);font-variant-numeric:tabular-nums}
.heat{display:grid;grid-template-columns:3.4rem repeat(12,1fr);gap:3px;font-size:.72rem;align-items:center}
.heat .m{color:var(--md-on-surface-variant);text-align:center}
.heat .y{color:var(--md-on-surface-variant)}
.heat .c{aspect-ratio:1.6;border-radius:6px;background:var(--md-primary);position:relative}
.heat .c.z{background:var(--md-surface-container-high)}
.cols{display:flex;align-items:flex-end;gap:3px;height:140px}
.cols div{flex:1;display:flex;flex-direction:column;justify-content:flex-end;align-items:center;height:100%;gap:4px;min-width:0}
.cols i{display:block;width:100%;background:var(--md-primary);border-radius:6px 6px 3px 3px;min-height:3px}
.cols span{font-size:.68rem;color:var(--md-on-surface-variant)}
.tools{display:flex;gap:.5rem;flex-wrap:wrap;align-items:center;margin-bottom:1rem}
.tools input,.tools select{font:inherit;color:inherit;background:var(--md-surface-container-high);border:none;border-bottom:2px solid var(--md-outline-variant);border-radius:12px 12px 4px 4px;padding:.65rem .9rem;min-height:44px}
.tools input{flex:1 1 220px;min-width:0}
.tools input:focus,.tools select:focus{outline:none;border-bottom-color:var(--md-primary)}
.seg{display:flex;gap:2px}
.seg button,.pager button{font:inherit;font-weight:500;border:none;cursor:pointer;min-height:40px;padding:0 1.1rem;background:var(--md-secondary-container);color:var(--md-on-secondary-container);border-radius:6px}
.seg button:first-child{border-radius:20px 6px 6px 20px}.seg button:last-child{border-radius:6px 20px 20px 6px}
.seg button.on{background:var(--md-primary);color:var(--md-on-primary)}
.pager{display:flex;gap:.5rem;align-items:center;justify-content:center;margin-top:1rem}
.pager button{border-radius:20px;min-width:44px;display:inline-flex;align-items:center;justify-content:center}[dir=rtl] .pager svg{transform:scaleX(-1)}
.pager button:disabled{opacity:.4;cursor:default}
.pager span{color:var(--md-on-surface-variant);font-size:.85rem;font-variant-numeric:tabular-nums}
.wrap{overflow-x:auto}
table{width:100%;border-collapse:collapse;font-size:.88rem}
th{text-align:start;font-weight:500;color:var(--md-on-surface-variant);padding:.5rem .6rem;border-bottom:2px solid var(--md-outline-variant);white-space:nowrap}
td{padding:.5rem .6rem;border-bottom:1px solid var(--md-outline-variant);vertical-align:top;overflow-wrap:anywhere}
td.n,th.n{text-align:end;font-variant-numeric:tabular-nums;white-space:nowrap}
td.d{white-space:nowrap;color:var(--md-on-surface-variant);font-variant-numeric:tabular-nums}
td.s{white-space:nowrap;font-size:.78rem;color:var(--md-on-surface-variant)}
td{vertical-align:middle}td.links{white-space:nowrap}
.lk{display:inline-block;font-size:.75rem;font-weight:600;color:var(--md-primary);text-decoration:none;padding:.15rem .5rem;border-radius:8px;background:var(--md-surface-container-high);margin:.1rem .25rem .1rem 0}
.lk:hover{text-decoration:underline}.heart{color:var(--md-primary)}td small{color:var(--md-on-surface-variant)}
td.r{color:var(--md-on-surface-variant);font-variant-numeric:tabular-nums;width:3rem}
.empty{text-align:center;color:var(--md-on-surface-variant);padding:2rem 0}
footer{text-align:center;color:var(--md-on-surface-variant);font-size:.8rem;margin-top:3rem}
footer a{color:var(--md-primary)}
@media(max-width:560px){
  body{padding:0 .7rem 3rem}
  header{padding-top:2rem}
  .tabs button{padding:0 .8rem;font-size:.85rem}
  .card{padding:1rem .9rem;border-radius:20px}
  .stats{grid-template-columns:1fr 1fr}
  table{font-size:.82rem}
  th,td{padding:.45rem .35rem}
  .hide-s{display:none}
}
@media (prefers-reduced-motion:reduce){*{animation:none!important;transition:none!important}html{scroll-behavior:auto}}`;

  // Script of the report: everything is computed from the scrobbles when the file opens.
  const REPORT_JS = `
(function(){
var D=JSON.parse(document.getElementById('data').textContent),L=D.labels,R=D.rows,SRC=['Last.fm','ListenBrainz','Spotify'];
var nf=new Intl.NumberFormat(D.lang),dfl=new Intl.DateTimeFormat(D.lang,{dateStyle:'long',timeStyle:'short'}),dfs=new Intl.DateTimeFormat(D.lang,{dateStyle:'medium',timeStyle:'short'}),dfd=new Intl.DateTimeFormat(D.lang,{dateStyle:'long'}),dfm=new Intl.DateTimeFormat(D.lang,{month:'short'}),dfw=new Intl.DateTimeFormat(D.lang,{weekday:'short'});
function $(i){return document.getElementById(i)}
function esc(s){return String(s==null?'':s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')}
function low(s){return String(s||'').trim().toLowerCase()}
// tabs
var tabs=document.querySelectorAll('.tabs button');
tabs.forEach(function(b){b.addEventListener('click',function(){tabs.forEach(function(x){x.classList.toggle('on',x===b)});document.querySelectorAll('section.view').forEach(function(s){s.classList.toggle('on',s.id===b.dataset.v)});})});
// ---- overview
var years={},months={},hours=new Array(24).fill(0),wd=new Array(7).fill(0),days={},src=[0,0,0];
var A=new Map(),T=new Map(),B=new Map();
function add(m,k,lab,ts){if(!k)return;var e=m.get(k);if(e){e.n++;if(ts<e.f)e.f=ts}else m.set(k,{n:1,l:lab,f:ts,k:k})}
for(var i=0;i<R.length;i++){var r=R[i],d=new Date(r[0]*1000),y=d.getFullYear(),mo=d.getMonth();
 years[y]=(years[y]||0)+1;var mk=y*12+mo;months[mk]=(months[mk]||0)+1;hours[d.getHours()]++;wd[(d.getDay()+6)%7]++;
 var dk=y*10000+(mo+1)*100+d.getDate();days[dk]=(days[dk]||0)+1;src[r[4]]++;
 add(A,low(r[2]),[r[2]],r[0]);add(T,low(r[1])&&low(r[1])+'\\u0001'+low(r[2]),[r[1],r[2]],r[0]);add(B,low(r[3])&&low(r[3])+'\\u0001'+low(r[2]),[r[3],r[2]],r[0]);}
function sorted(m){return Array.from(m.values()).sort(function(a,b){return b.n-a.n||a.f-b.f})}
var LA=sorted(A),LT=sorted(T),LB=sorted(B),IMG=D.img||{},HAS=Object.keys(IMG).length>0;
function attr(s){return esc(s).replace(/"/g,'&quot;')}
var CORE=window.__core,SRCS=D.srcs||[],LAZY=!!(CORE&&SRCS.length);
function pic(kd,e,cls){var u=IMG[kd+'|'+e.k],c=(cls||'pic')+(kd==='a'?' round':'');
 if(u)return '<img class="'+c+'" src="'+u+'" alt="" loading="lazy">';
 if(LAZY)return '<span class="'+c+' none lazy" data-kd="'+kd+'" data-n="'+attr(e.l[0])+'" data-a="'+attr(e.l[1]||'')+'"></span>';
 return HAS?'<span class="'+c+' none"></span>':''}
// Pictures of the rows that have none inside the file: found when they scroll into view (needs internet),
// with the same search as the backup page, and remembered by the browser for the next opening.
var lazyCache={},lazyQ=[],lazyRun=0,off={},strikes={},KIND={a:'artists',t:'tracks',b:'albums'};
try{lazyCache=JSON.parse(localStorage.getItem('laststats-report-pics')||'{}')}catch(e){}
function lazySave(){try{localStorage.setItem('laststats-report-pics',JSON.stringify(lazyCache))}catch(e){}}
function lazyPut(el,u){if(!u)return;var i=document.createElement('img');i.className=el.className.replace(' none','').replace(' lazy','');i.alt='';i.src=u;i.onerror=function(){i.replaceWith(el)};el.replaceWith(i)}
async function lazyFind(kd,n,a){var kind=KIND[kd],order=(kind==='artists'?D.artistOrder:SRCS).filter(function(x){return SRCS.indexOf(x)>=0});
 for(var i=0;i<order.length;i++){var id=order[i];if(off[id])continue;try{var u=await CORE.ask(id,kind,n,a,'');if(u)return u}catch(e){if(e instanceof CORE.Throttled&&(strikes[id]=(strikes[id]||0)+1)>=3)off[id]=1}}return ''}
function lazyPump(){while(lazyRun<3&&lazyQ.length){var el=lazyQ.shift();if(!el.isConnected)continue;lazyRun++;
 (function(el){var k=el.dataset.kd+'|'+el.dataset.n+'\u0001'+el.dataset.a;
  lazyFind(el.dataset.kd,el.dataset.n,el.dataset.a).then(function(u){lazyCache[k]=u;lazySave();lazyPut(el,u)}).catch(function(){}).then(function(){lazyRun--;lazyPump()})})(el)}}
var lazyObs=LAZY&&'IntersectionObserver' in window?new IntersectionObserver(function(es){es.forEach(function(en){if(!en.isIntersecting)return;lazyObs.unobserve(en.target);
 var el=en.target,k=el.dataset.kd+'|'+el.dataset.n+'\u0001'+el.dataset.a;if(k in lazyCache){lazyPut(el,lazyCache[k]);return}lazyQ.push(el);lazyPump()})},{rootMargin:'200px'}):null;
function lazyWatch(root){if(lazyObs)root.querySelectorAll('.lazy').forEach(function(el){lazyObs.observe(el)})}
var first=R.length?R[R.length-1][0]:0,last=R.length?R[0][0]:0,dayKeys=Object.keys(days),best=null;
dayKeys.forEach(function(k){if(!best||days[k]>days[best])best=k});
var span=R.length?Math.max(1,Math.round((last-first)/86400)+1):0;
function tile(v,l,alt){return '<div class="stat'+(alt?' alt':'')+'"><b>'+esc(v)+'</b><span>'+esc(l)+'</span></div>'}
var st=tile(nf.format(R.length),L.total)+tile(nf.format(LA.length),L.artists)+tile(nf.format(LT.length),L.tracks)+tile(nf.format(LB.length),L.albums)+
 tile(nf.format(dayKeys.length),L.activeDays)+tile(nf.format(span?Math.round(R.length/span):0),L.perDay);
var secs=0,known=0,loved=0;for(var j=0;j<R.length;j++){if(R[j][5]){secs+=R[j][5];known++}if(R[j][9])loved++}
if(known){var hh=Math.round(secs/3600);st+=tile(nf.format(hh)+' h',L.listenTime+(known<R.length?' ('+Math.round(known/R.length*100)+' %)':''))}
if(loved)st+=tile(nf.format(loved),L.lovedCount);
if(src[0])st+=tile(nf.format(src[0]),'Last.fm');if(src[1])st+=tile(nf.format(src[1]),'ListenBrainz');if(src[2])st+=tile(nf.format(src[2]),'Spotify');
if(R.length){st+=tile(dfl.format(new Date(first*1000)),L.first,1)+tile(dfl.format(new Date(last*1000)),L.last,1)+tile(D.duration,L.length,1);
 if(best){var bd=new Date(Math.floor(best/10000),Math.floor(best/100)%100-1,best%100);st+=tile(dfd.format(bd)+', '+nf.format(days[best]),L.bestDay,1)}}
$('stats').innerHTML=st;
// the number ones, with their pictures
if(HAS&&R.length){var ones=[['a',LA[0],L.colArtist],['t',LT[0],L.colTrack],['b',LB[0],L.colAlbum]].filter(function(x){return x[1]});
 $('ones').innerHTML=ones.map(function(x){var e=x[1];return '<div class="one">'+pic(x[0],e,'big')+'<div><span>#1 '+esc(x[2])+'</span><b>'+esc(e.l[0])+'</b>'+(e.l[1]?'<em>'+esc(e.l[1])+'</em>':'')+'<i>'+nf.format(e.n)+' '+esc(D.lang==='de'?L.colPlays:L.colPlays.toLocaleLowerCase(D.lang))+'</i></div></div>'}).join('');$('ones').hidden=false;lazyWatch($('ones'))}
var ys=Object.keys(years).map(Number).sort(),maxY=Math.max.apply(null,ys.map(function(y){return years[y]}).concat([1]));
$('years').innerHTML=ys.map(function(y){return '<div class="yr"><span>'+y+'</span><div class="bar"><i style="width:'+(years[y]/maxY*100).toFixed(1)+'%"></i></div><em>'+nf.format(years[y])+'</em></div>'}).join('');
var maxM=1;for(var k in months)maxM=Math.max(maxM,months[k]);
var hm='<span></span>';for(var m=0;m<12;m++)hm+='<span class="m">'+esc(dfm.format(new Date(2024,m,1)))+'</span>';
ys.forEach(function(y){hm+='<span class="y">'+y+'</span>';for(var m=0;m<12;m++){var n=months[y*12+m]||0;hm+='<span class="c'+(n?'':' z')+'" title="'+esc(dfm.format(new Date(y,m,1)))+' '+y+': '+nf.format(n)+'"'+(n?' style="opacity:'+(.18+.82*n/maxM).toFixed(2)+'"':'')+'></span>'}});
$('heat').innerHTML=hm;
function cols(arr,lab){var mx=Math.max.apply(null,arr.concat([1]));return arr.map(function(n,i){return '<div title="'+esc(lab(i))+': '+nf.format(n)+'"><i style="height:'+(n/mx*100).toFixed(1)+'%"></i><span>'+esc(lab(i))+'</span></div>'}).join('')}
$('hours').innerHTML=cols(hours,function(i){return String(i)});
$('wd').innerHTML=cols(wd,function(i){return dfw.format(new Date(2024,0,1+i))});
// ---- pager helper
function pager(el,info,prev,next,per){var o={page:0,list:[],draw:null};
 function go(){var pages=Math.max(1,Math.ceil(o.list.length/per));if(o.page>=pages)o.page=pages-1;if(o.page<0)o.page=0;
  o.draw(o.list.slice(o.page*per,o.page*per+per),o.page*per);info.textContent=L.page.replace('{p}',nf.format(o.page+1)).replace('{n}',nf.format(pages))+', '+nf.format(o.list.length);
  prev.disabled=o.page<=0;next.disabled=o.page>=pages-1}
 prev.addEventListener('click',function(){o.page--;go();el.scrollIntoView({block:'start'})});
 next.addEventListener('click',function(){o.page++;go();el.scrollIntoView({block:'start'})});
 o.set=function(list){o.list=list;o.page=0;go()};return o}
// ---- rankings
var kind='a',rq='';
var rp=pager($('rank'),$('rinfo'),$('rprev'),$('rnext'),100);
rp.draw=function(items,off){var two=kind!=='a';
 $('rhead').innerHTML='<tr><th>#</th><th>'+esc(kind==='a'?L.colArtist:kind==='t'?L.colTrack:L.colAlbum)+'</th>'+(two?'<th>'+esc(L.colArtist)+'</th>':'')+'<th class="hide-s">'+esc(L.firstListen)+'</th><th class="n">'+esc(L.colPlays)+'</th></tr>';
 $('rbody').innerHTML=items.length?items.map(function(e){return '<tr><td class="r">'+nf.format(e.rank)+'</td><td>'+(HAS||LAZY?'<span class="nm">'+pic(kind,e)+'<span>'+esc(e.l[0])+'</span></span>':esc(e.l[0]))+'</td>'+(two?'<td>'+esc(e.l[1])+'</td>':'')+'<td class="d hide-s">'+esc(dfd.format(new Date(e.f*1000)))+'</td><td class="n">'+nf.format(e.n)+'</td></tr>'}).join(''):'<tr><td colspan="5" class="empty">'+esc(L.noMatch)+'</td></tr>';lazyWatch($('rbody'))};
[LA,LT,LB].forEach(function(l){l.forEach(function(e,i){e.rank=i+1})});
function rfilter(){var l=kind==='a'?LA:kind==='t'?LT:LB;rp.set(rq?l.filter(function(e){return (e.l.join('\\u0001')).toLowerCase().indexOf(rq)>=0}):l)}
document.querySelectorAll('#rkind button').forEach(function(b){b.addEventListener('click',function(){kind=b.dataset.k;document.querySelectorAll('#rkind button').forEach(function(x){x.classList.toggle('on',x===b)});rfilter()})});
var rt;$('rq').addEventListener('input',function(){clearTimeout(rt);rt=setTimeout(function(){rq=$('rq').value.trim().toLowerCase();rfilter()},180)});
rfilter();
// ---- history
var hp=pager($('hist'),$('hinfo'),$('hprev'),$('hnext'),200);
function lfmPart(t){return encodeURIComponent(String(t||'').trim()).replace(/%20/g,'+')}
function host(u){try{return new URL(u).hostname.replace(/^(www|open|music)\./,'')}catch(e){return ''}}
function mmss(x){return Math.floor(x/60)+':'+String(x%60).padStart(2,'0')}
function links(r){var lf=r[8]||(r[2]&&r[1]?'https://www.last.fm/music/'+lfmPart(r[2])+'/_/'+lfmPart(r[1]):''),o='';
 if(lf)o+='<a class="lk" href="'+esc(lf)+'" target="_blank" rel="noopener">Last.fm</a>';
 if(r[6])o+='<a class="lk" href="https://musicbrainz.org/recording/'+esc(r[6])+'" target="_blank" rel="noopener">MusicBrainz</a>';
 if(r[7])o+='<a class="lk" href="'+esc(r[7])+'" target="_blank" rel="noopener">'+esc(host(r[7])||L.colListen)+'</a>';return o}
hp.draw=function(rows){$('hbody').innerHTML=rows.length?rows.map(function(r){return '<tr><td class="d">'+esc(dfs.format(new Date(r[0]*1000)))+'</td><td>'+esc(r[2])+'</td><td>'+(r[9]?'<span class="heart" aria-hidden="true">\u2665</span> ':'')+esc(r[1])+'</td><td class="hide-s">'+esc(r[3])+'</td><td class="n d hide-s">'+(r[5]?mmss(r[5]):'')+'</td><td class="s hide-s">'+SRC[r[4]]+(r[10]?'<br><small>'+esc(r[10])+'</small>':'')+'</td><td class="links">'+links(r)+'</td></tr>'}).join(''):'<tr><td colspan="7" class="empty">'+esc(L.noMatch)+'</td></tr>'};
var ysel=$('hy');ysel.innerHTML='<option value="">'+esc(L.allYears)+'</option>'+ys.slice().reverse().map(function(y){return '<option>'+y+'</option>'}).join('');
var ssel=$('hs');ssel.innerHTML='<option value="">'+esc(L.sources)+': '+esc(L.all)+'</option>'+(src[0]?'<option value="0">Last.fm</option>':'')+(src[1]?'<option value="1">ListenBrainz</option>':'')+(src[2]?'<option value="2">Spotify</option>':'');
if((src[0]?1:0)+(src[1]?1:0)+(src[2]?1:0)<2)ssel.hidden=true;
function hfilter(){var q=$('hq').value.trim().toLowerCase(),y=ysel.value,s=ssel.value;
 hp.set((q||y||s)?R.filter(function(r){if(y&&new Date(r[0]*1000).getFullYear()!=y)return false;if(s!==''&&r[4]!=s)return false;return !q||(r[1]+'\\u0001'+r[2]+'\\u0001'+r[3]).toLowerCase().indexOf(q)>=0}):R)}
var ht;$('hq').addEventListener('input',function(){clearTimeout(ht);ht=setTimeout(hfilter,200)});ysel.addEventListener('change',hfilter);ssel.addEventListener('change',hfilter);
hfilter();
})();`;

  async function report(r, L) {
    const fonts = await siteFonts();
    const list = r.list;
    const who = Object.entries(r.users).map(([k, u]) => ({ lfm: 'Last.fm', lb: 'ListenBrainz', sp: 'Spotify' }[k] || k) + (u ? ': ' + u : '')).join(', ');
    const period = list.length ? L.periodText(list[0].ts, list[list.length - 1].ts) : '';
    // Newest first, compact rows: [ts, track, artist, album, source (0 Last.fm, 1 ListenBrainz, 2 Spotify)]
    const rows = [];
    // then the details: [5] length in s, [6] MusicBrainz recording, [7] where to listen, [8] Last.fm page
    // (given by Last.fm; the report makes it from the names otherwise), [9] loved, [10] player
    for (let i = list.length - 1; i >= 0; i--) {
      const s = list[i];
      rows.push([s.ts, s.track, s.artist, s.album, s.src === 'lb' ? 1 : s.src === 'sp' ? 2 : 0, s.dur || 0, s.mb || '', s.play || '', s.lfm || '', s.loved ? 1 : 0, s.client || '']);
    }
    const keep = ['total', 'artists', 'tracks', 'albums', 'activeDays', 'perDay', 'first', 'last', 'length', 'bestDay', 'page', 'colArtist',
      'colTrack', 'colAlbum', 'colPlays', 'firstListen', 'noMatch', 'allYears', 'sources', 'all', 'listenTime', 'lovedCount', 'colListen'];
    const labels = {};
    keep.forEach((k) => { labels[k] = L[k]; });
    // Pictures (when asked): small JPEGs inside the file, so it works offline
    const img = {};
    if (r.images) r.images.forEach((v, k) => { img[k] = v.data; });
    const data = JSON.stringify({
      lang: L.lang, labels, rows, img,
      // the services that find the pictures of the other rows when the file is opened (needs internet)
      srcs: r.images ? r.imgSources || [] : [], artistOrder: window.BkImages ? window.BkImages.ARTIST_ORDER : [],
      duration: list.length ? L.duration(list[0].ts, list[list.length - 1].ts) : '',
    }).replace(/</g, '\\u003c');

    return '<!DOCTYPE html><html lang="' + h(L.lang) + '"' + (L.rtl ? ' dir="rtl"' : '') + '><head><meta charset="utf-8">' +
      '<meta name="viewport" content="width=device-width, initial-scale=1">' +
      '<title>LastStats | ' + h(L.reportTitle) + '</title>' +
      '<style>' + fonts + ':root{' + tokens() + '}' + REPORT_CSS + '</style></head><body><main>' +
      '<header><div class="logo">LastStats</div><h1>' + h(L.reportTitle) + '</h1>' +
      '<p class="sub">' + h(who) + '</p><p class="sub">' + h(period) + '</p></header>' +
      '<nav class="tabs"><button class="on" data-v="v-over">' + h(L.overview) + '</button><button data-v="v-rank">' + h(L.topsTitle) +
      '</button><button data-v="v-hist">' + h(L.history) + '</button></nav>' +
      '<section class="view on" id="v-over"><div class="ones" id="ones" hidden></div><div class="stats" id="stats"></div>' +
        '<h2>' + h(L.byYear) + '</h2><div class="card rows" id="years"></div>' +
        '<h2>' + h(L.byMonth) + '</h2><div class="card"><div class="heat" id="heat"></div></div>' +
        '<div class="grid2"><div><h2>' + h(L.byHour) + '</h2><div class="card"><div class="cols" id="hours"></div></div></div>' +
        '<div><h2>' + h(L.byWeekday) + '</h2><div class="card"><div class="cols" id="wd"></div></div></div></div>' +
      '</section>' +
      '<section class="view" id="v-rank"><h2>' + h(L.topsTitle) + '</h2><div class="card" id="rank">' +
        '<div class="tools"><div class="seg" id="rkind"><button class="on" data-k="a">' + h(L.sheetArtists) + '</button><button data-k="t">' +
        h(L.sheetTracks) + '</button><button data-k="b">' + h(L.sheetAlbums) + '</button></div>' +
        '<input id="rq" type="search" placeholder="' + h(L.search) + '"></div>' +
        '<div class="wrap"><table><thead id="rhead"></thead><tbody id="rbody"></tbody></table></div>' +
        '<div class="pager"><button id="rprev" type="button" aria-label="-"><svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path d="M15.4 7.4 14 6l-6 6 6 6 1.4-1.4L10.8 12z" fill="currentColor"/></svg></button><span id="rinfo"></span><button id="rnext" type="button" aria-label="+"><svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path d="M8.6 16.6 10 18l6-6-6-6-1.4 1.4 4.6 4.6z" fill="currentColor"/></svg></button></div>' +
      '</div></section>' +
      '<section class="view" id="v-hist"><h2>' + h(L.history) + '</h2><div class="card" id="hist">' +
        '<div class="tools"><input id="hq" type="search" placeholder="' + h(L.search) + '"><select id="hy"></select><select id="hs"></select></div>' +
        '<div class="wrap"><table><thead><tr><th>' + h(L.colDate) + '</th><th>' + h(L.colArtist) + '</th><th>' + h(L.colTrack) +
        '</th><th class="hide-s">' + h(L.colAlbum) + '</th><th class="n hide-s">' + h(L.colLength) + '</th><th class="hide-s">' + h(L.colSource) +
        '</th><th>' + h(L.colLinks) + '</th></tr></thead><tbody id="hbody"></tbody></table></div>' +
        '<div class="pager"><button id="hprev" type="button" aria-label="-"><svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path d="M15.4 7.4 14 6l-6 6 6 6 1.4-1.4L10.8 12z" fill="currentColor"/></svg></button><span id="hinfo"></span><button id="hnext" type="button" aria-label="+"><svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path d="M8.6 16.6 10 18l6-6-6-6-1.4 1.4 4.6 4.6z" fill="currentColor"/></svg></button></div>' +
      '</div></section>' +
      '<footer>' + h(L.madeWith) + ' <a href="https://sanobld.github.io/LastStats/">LastStats</a>, ' + h(new Intl.DateTimeFormat(L.lang, { dateStyle: 'long' }).format(new Date())) + '</footer>' +
      '</main><script type="application/json" id="data">' + data + '</script>' +
      (r.images && window.BkImages ? '<script>window.__core=(' + window.BkImages.coreSource + ')();</script>' : '') +
      '<script>' + REPORT_JS + '</script></body></html>';
  }

  window.BkExport = { xlsx, report, tops };
})();
