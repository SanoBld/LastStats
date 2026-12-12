// File builders of the scrobble backup page (backup.html): Excel workbook and HTML / PDF report.
// No library: the .xlsx is a small zip written by hand, the report is one self-contained HTML file.
// Every scrobble is {ts (unix s), track, artist, album, src ('lfm' | 'lb')}, sorted by time.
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

  // One sheet. A cell is a string, a number, or {d: excel date number}. Style 1 = bold header, 2 = date.
  function sheet(header, rows, widths) {
    const out = [];
    out.push('<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
      '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">' +
      '<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>' +
      '<cols>' + widths.map((w, i) => '<col min="' + (i + 1) + '" max="' + (i + 1) + '" width="' + w + '" customWidth="1"/>').join('') + '</cols><sheetData>');
    const cell = (v, r, c, style) => {
      const ref = col(c) + r;
      if (v && typeof v === 'object') return '<c r="' + ref + '" s="2"><v>' + v.d + '</v></c>';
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
  // Excel date in local time (what the person sees in the app).
  const excelDate = (ts) => (ts - new Date(ts * 1000).getTimezoneOffset() * 60) / 86400 + 25569;

  function xlsx(r, L) {
    const t = tops(r.list);
    const src = { lfm: 'Last.fm', lb: 'ListenBrainz' };
    const plays = r.list.slice(-MAX_ROWS).reverse()
      .map((s) => [{ d: excelDate(s.ts) }, s.artist, s.track, s.album, src[s.src] || s.src, s.ts]);
    const sheets = [
      { name: L.sheetScrobbles, xml: sheet([L.colDate, L.colArtist, L.colTrack, L.colAlbum, L.colSource, 'Timestamp'], plays, [18, 28, 36, 32, 14, 13]) },
      { name: L.sheetArtists, xml: sheet(['#', L.colArtist, L.colPlays], t.artists.slice(0, MAX_ROWS).map((e, i) => [i + 1, e.label[0], e.n]), [7, 40, 12]) },
      { name: L.sheetTracks, xml: sheet(['#', L.colTrack, L.colArtist, L.colPlays], t.tracks.slice(0, MAX_ROWS).map((e, i) => [i + 1, e.label[0], e.label[1], e.n]), [7, 40, 30, 12]) },
      { name: L.sheetAlbums, xml: sheet(['#', L.colAlbum, L.colArtist, L.colPlays], t.albums.slice(0, MAX_ROWS).map((e, i) => [i + 1, e.label[0], e.label[1], e.n]), [7, 40, 30, 12]) },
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
        '<numFmts count="1"><numFmt numFmtId="164" formatCode="yyyy-mm-dd hh:mm"/></numFmts>' +
        '<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>' +
        '<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>' +
        '<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>' +
        '<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>' +
        '<cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>' +
        '<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>' +
        '<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs>' +
        '<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>' +
        '</styleSheet>' },
    ];
    sheets.forEach((s, i) => files.push({ name: 'xl/worksheets/sheet' + (i + 1) + '.xml', data: s.xml }));
    return zip(files);
  }

  // ── HTML report (also the PDF, through the browser's "Save as PDF") ─────────────────────────
  // The report takes the colours the site has right now (palette and light / dark), so it looks the same.
  function tokens() {
    const cs = getComputedStyle(document.documentElement);
    const names = ['--md-primary', '--md-on-primary', '--md-primary-container', '--md-on-primary-container',
      '--md-secondary-container', '--md-on-secondary-container', '--md-background', '--md-on-background',
      '--md-on-surface-variant', '--md-outline-variant', '--md-surface-container-low', '--md-surface-container',
      '--md-surface-container-high'];
    return names.map((n) => n + ':' + (cs.getPropertyValue(n).trim() || 'initial') + ';').join('');
  }
  const h = (v) => String(v == null ? '' : v).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

  const REPORT_CSS = `
*{box-sizing:border-box;margin:0;padding:0}
body{background:var(--md-background);color:var(--md-on-background);font-family:'Google Sans Flex',system-ui,-apple-system,'Segoe UI',Roboto,'Noto Sans',sans-serif;line-height:1.5;padding:2.5rem 1.2rem 4rem}
main{max-width:980px;margin:0 auto}
header{text-align:center;margin-bottom:2.2rem}
.logo{display:inline-flex;align-items:center;gap:.5rem;font-weight:700;color:var(--md-primary);background:var(--md-primary-container);padding:.35rem .9rem;border-radius:999px;font-size:.85rem;margin-bottom:1rem}
h1{font-size:clamp(1.9rem,5vw,2.8rem);font-weight:600;line-height:1.15;margin-bottom:.6rem}
.sub{color:var(--md-on-surface-variant)}
h2{font-size:1.25rem;font-weight:600;margin:2.2rem 0 1rem}
.stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:.6rem}
.stat{background:var(--md-primary-container);color:var(--md-on-primary-container);border-radius:20px;padding:.9rem 1.1rem}
.stat b{display:block;font-size:1.5rem;font-variant-numeric:tabular-nums}
.stat span{font-size:.82rem;opacity:.85}
.card{background:var(--md-surface-container-low);border-radius:24px;padding:1.3rem 1.4rem}
.years{display:flex;flex-direction:column;gap:.45rem}
.yr{display:grid;grid-template-columns:3.5rem 1fr 5.5rem;align-items:center;gap:.8rem;font-size:.9rem}
.bar{height:12px;border-radius:6px;background:var(--md-secondary-container);overflow:hidden}
.bar i{display:block;height:100%;background:var(--md-primary);border-radius:6px}
.yr em{font-style:normal;text-align:right;color:var(--md-on-surface-variant);font-variant-numeric:tabular-nums}
.tops{display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:1rem}
.tops h3{font-size:1rem;font-weight:600;margin-bottom:.7rem}
ol{list-style:none;display:flex;flex-direction:column;gap:.15rem}
ol li{display:grid;grid-template-columns:1.8rem 1fr auto;gap:.5rem;align-items:baseline;font-size:.88rem;padding:.25rem 0;border-bottom:1px solid var(--md-outline-variant)}
ol li:last-child{border-bottom:none}
ol li .n{color:var(--md-on-surface-variant);font-variant-numeric:tabular-nums}
ol li .t{min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
ol li .t small{color:var(--md-on-surface-variant);font-size:.8rem}
ol li .c{font-weight:600;font-variant-numeric:tabular-nums}
.tools{display:flex;gap:.6rem;flex-wrap:wrap;align-items:center;margin-bottom:1rem}
.tools input{flex:1 1 240px;font:inherit;color:inherit;background:var(--md-surface-container-high);border:none;border-bottom:2px solid var(--md-outline-variant);border-radius:12px 12px 4px 4px;padding:.65rem .9rem}
.tools input:focus{outline:none;border-bottom-color:var(--md-primary)}
.tools button{font:inherit;font-weight:500;border:none;cursor:pointer;min-height:40px;padding:0 1.1rem;border-radius:20px;background:var(--md-secondary-container);color:var(--md-on-secondary-container)}
.tools button:disabled{opacity:.4;cursor:default}
.tools .info{color:var(--md-on-surface-variant);font-size:.85rem;font-variant-numeric:tabular-nums}
table{width:100%;border-collapse:collapse;font-size:.86rem}
th{text-align:left;font-weight:600;color:var(--md-on-surface-variant);padding:.5rem .6rem;border-bottom:2px solid var(--md-outline-variant)}
td{padding:.45rem .6rem;border-bottom:1px solid var(--md-outline-variant);vertical-align:top;overflow-wrap:anywhere}
td.d{white-space:nowrap;color:var(--md-on-surface-variant);font-variant-numeric:tabular-nums}
td.s{white-space:nowrap;font-size:.75rem;color:var(--md-on-surface-variant)}
.wrap{overflow-x:auto}
footer{text-align:center;color:var(--md-on-surface-variant);font-size:.8rem;margin-top:3rem}
footer a{color:var(--md-primary)}
@media print{
  body{background:#fff;color:#111;padding:0;font-size:10pt}
  :root{--md-background:#fff;--md-on-background:#111;--md-on-surface-variant:#555;--md-outline-variant:#ddd;--md-surface-container-low:#fff;--md-surface-container-high:#fff}
  .stat,.bar,.bar i,.logo{-webkit-print-color-adjust:exact;print-color-adjust:exact}
  .stat{background:#f3f3f3;color:#111;border:1px solid #ddd}
  .logo{background:#f3f3f3;color:#111}
  .bar{background:#eee}
  .bar i{background:color-mix(in srgb,var(--md-primary) 55%,#000)}
  .card{padding:0;border-radius:0}
  .tools{display:none}
  h2{break-after:avoid}
  .tops>div,.stats,.years{break-inside:avoid}
  tr{break-inside:avoid}
  table{font-size:8.5pt}
  td,th{padding:.2rem .35rem}
  @page{margin:14mm}
}`;

  // The page script of the report: search and pages on screen, every row when printed.
  const REPORT_JS = `
(function(){
var D=JSON.parse(document.getElementById('data').textContent),L=D.labels,rows=D.rows,PER=200,page=0,shown=rows;
var tb=document.getElementById('rows'),info=document.getElementById('info'),q=document.getElementById('q'),prev=document.getElementById('prev'),next=document.getElementById('next');
var fmt=new Intl.DateTimeFormat(D.lang,{dateStyle:'medium',timeStyle:'short'}),nf=new Intl.NumberFormat(D.lang);
var SRC={lfm:'Last.fm',lb:'ListenBrainz'};
function esc(s){return String(s==null?'':s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')}
function line(r){return '<tr><td class="d">'+fmt.format(new Date(r[0]*1000))+'</td><td>'+esc(r[2])+'</td><td>'+esc(r[1])+'</td><td>'+esc(r[3])+'</td><td class="s">'+(SRC[r[4]]||'')+'</td></tr>'}
function draw(){
  if(D.print){tb.innerHTML=shown.map(line).join('');return}
  var pages=Math.max(1,Math.ceil(shown.length/PER));if(page>=pages)page=pages-1;
  tb.innerHTML=shown.slice(page*PER,page*PER+PER).map(line).join('');
  info.textContent=L.page.replace('{p}',nf.format(page+1)).replace('{n}',nf.format(pages))+' · '+nf.format(shown.length);
  prev.disabled=page<=0;next.disabled=page>=pages-1;
}
var t;q&&q.addEventListener('input',function(){clearTimeout(t);t=setTimeout(function(){var v=q.value.trim().toLowerCase();page=0;shown=v?rows.filter(function(r){return (r[1]+'\\u0001'+r[2]+'\\u0001'+r[3]).toLowerCase().indexOf(v)>=0}):rows;draw()},200)});
prev&&prev.addEventListener('click',function(){page--;draw();scrollTo(0,document.getElementById('list').offsetTop)});
next&&next.addEventListener('click',function(){page++;draw();scrollTo(0,document.getElementById('list').offsetTop)});
draw();
if(D.print){setTimeout(function(){window.print()},400)}
})();`;

  function report(r, L, opts) {
    const print = !!(opts && opts.print);
    const nf = new Intl.NumberFormat(L.lang);
    const df = (ts) => new Intl.DateTimeFormat(L.lang, { dateStyle: 'long' }).format(new Date(ts * 1000));
    const list = r.list;
    const t = tops(list);
    const years = perYear(list);
    const maxYear = Math.max(1, ...years.map((y) => y[1]));
    const days = list.length ? Math.max(1, Math.round((list[list.length - 1].ts - list[0].ts) / 86400) + 1) : 0;
    const who = Object.entries(r.users).map(([k, u]) => (k === 'lfm' ? 'Last.fm' : 'ListenBrainz') + ' · ' + u).join(' + ');
    const period = list.length ? df(list[0].ts) + ' → ' + df(list[list.length - 1].ts) : '';

    const stat = (v, label) => '<div class="stat"><b>' + h(v) + '</b><span>' + h(label) + '</span></div>';
    const topList = (title, items, two) => '<div class="card"><h3>' + h(title) + '</h3><ol>' +
      items.slice(0, opts && opts.top || 25).map((e, i) => '<li><span class="n">' + (i + 1) + '</span><span class="t">' + h(e.label[0]) +
        (two ? ' <small>· ' + h(e.label[1]) + '</small>' : '') + '</span><span class="c">' + nf.format(e.n) + '</span></li>').join('') + '</ol></div>';

    // Newest first, compact rows: [ts, track, artist, album, src]
    const rows = [];
    for (let i = list.length - 1; i >= 0; i--) { const s = list[i]; rows.push([s.ts, s.track, s.artist, s.album, s.src]); }
    const data = JSON.stringify({ lang: L.lang, print, labels: { page: L.page }, rows }).replace(/</g, '\\u003c');

    return '<!DOCTYPE html><html lang="' + h(L.lang) + '"' + (L.rtl ? ' dir="rtl"' : '') + '><head><meta charset="utf-8">' +
      '<meta name="viewport" content="width=device-width, initial-scale=1">' +
      '<title>' + h(L.reportTitle + ' · ' + who) + '</title>' +
      '<style>:root{' + tokens() + '}' + REPORT_CSS + '</style></head><body><main>' +
      '<header><div class="logo">LastStats</div><h1>' + h(L.reportTitle) + '</h1>' +
      '<p class="sub">' + h(who) + '</p><p class="sub">' + h(period) + '</p></header>' +
      '<section class="stats">' +
        stat(nf.format(list.length), L.total) +
        stat(nf.format(t.artists.length), L.artists) +
        stat(nf.format(t.tracks.length), L.tracks) +
        stat(nf.format(t.albums.length), L.albums) +
        stat(nf.format(days ? Math.round(list.length / days) : 0), L.perDay) +
      '</section>' +
      (years.length ? '<h2>' + h(L.byYear) + '</h2><div class="card years">' + years.map(([y, n]) =>
        '<div class="yr"><span>' + y + '</span><div class="bar"><i style="width:' + (n / maxYear * 100).toFixed(1) + '%"></i></div><em>' + nf.format(n) + '</em></div>').join('') + '</div>' : '') +
      '<h2>' + h(L.topsTitle) + '</h2><section class="tops">' +
        topList(L.topArtists, t.artists, false) + topList(L.topTracks, t.tracks, true) + topList(L.topAlbums, t.albums, true) +
      '</section>' +
      '<h2 id="list">' + h(L.history) + '</h2><div class="card">' +
      (print ? '' : '<div class="tools"><input id="q" type="search" placeholder="' + h(L.search) + '"><button id="prev" type="button">‹</button><button id="next" type="button">›</button><span class="info" id="info"></span></div>') +
      '<div class="wrap"><table><thead><tr><th>' + h(L.colDate) + '</th><th>' + h(L.colArtist) + '</th><th>' + h(L.colTrack) + '</th><th>' + h(L.colAlbum) + '</th><th>' + h(L.colSource) + '</th></tr></thead><tbody id="rows"></tbody></table></div></div>' +
      '<footer>' + h(L.madeWith) + ' <a href="https://sanobld.github.io/LastStats/">LastStats</a> · ' + h(new Intl.DateTimeFormat(L.lang, { dateStyle: 'long' }).format(new Date())) + '</footer>' +
      '</main><script type="application/json" id="data">' + data + '</script><script>' + REPORT_JS + '</script></body></html>';
  }

  window.BkExport = { xlsx, report, tops };
})();
