// Real PDF file of the scrobble backup page (backup.html), made in the browser and downloaded directly.
// pdf-lib writes the file, fontkit reads the fonts (both in js/vendor, loaded only when a PDF is asked).
// Text uses the site's font, Google Sans Flex. It only has the Latin alphabet: for any other character
// (Cyrillic, Greek, Arabic, Japanese, Chinese, Korean...) the matching Noto Sans piece of the site
// (css/fonts-intl.css, assets/fonts/noto) is loaded, only the pieces the history really needs.
// Fonts are subset, so the file stays small. The site's fonts are WOFF2: they are first turned back into
// plain TrueType with Google's WOFF2 decoder (js/vendor/woff2-decompress.js), because fontkit cannot
// subset accented letters (composite glyphs) read straight from a WOFF2 file.
(function () {
  'use strict';

  const VENDOR = ['js/vendor/pdf-lib.min.js', 'js/vendor/fontkit.umd.min.js'];
  const SITE_FONTS = { regular: 'assets/fonts/GoogleSansFlex-Regular.woff2', bold: 'assets/fonts/GoogleSansFlex-Bold.woff2' };

  // Hands control back to the page without a timer: timers are slowed down a lot in background tabs.
  const yieldNow = () => new Promise((res) => { const c = new MessageChannel(); c.port1.onmessage = () => res(); c.port2.postMessage(0); });

  function loadScript(src) {
    return new Promise((res, rej) => {
      if (document.querySelector('script[data-src="' + src + '"]')) return res();
      const s = document.createElement('script');
      s.src = src; s.dataset.src = src; s.onload = res; s.onerror = () => rej(new Error('load ' + src));
      document.head.appendChild(s);
    });
  }
  const rawBytes = (url) => fetch(url).then((r) => { if (!r.ok) throw new Error(url + ' ' + r.status); return r.arrayBuffer(); }).then((b) => new Uint8Array(b));

  // WOFF2 decoder (WebAssembly, built from Google's woff2 library). It reads its settings from a global
  // Module object, set before the script loads.
  let woff2Ready = null;
  function woff2() {
    if (!woff2Ready) {
      woff2Ready = new Promise((res, rej) => {
        window.Module = { onRuntimeInitialized: () => res(window.Module) };
        loadScript('js/vendor/woff2-decompress.js').catch(rej);
      });
    }
    return woff2Ready;
  }
  async function bytesOf(url) {
    const b = await rawBytes(url);
    if (b[0] !== 0x77 || b[1] !== 0x4F || b[2] !== 0x46 || b[3] !== 0x32) return b; // not 'wOF2'
    const ttf = (await woff2()).decompress(b);
    if (!ttf) throw new Error('woff2 ' + url);
    return new Uint8Array(ttf);
  }

  // ── Fallback fonts from Google Fonts ──────────────────────────────────────────────────────
  // Which Noto family a character needs. Han characters follow the page language.
  function familyFor(cp, lang) {
    if ((cp >= 0x0600 && cp <= 0x06FF) || (cp >= 0x0750 && cp <= 0x077F) || (cp >= 0xFB50 && cp <= 0xFDFF) || (cp >= 0xFE70 && cp <= 0xFEFF)) return 'Noto Sans Arabic';
    if (cp >= 0x0590 && cp <= 0x05FF) return 'Noto Sans Hebrew';
    if (cp >= 0x0E00 && cp <= 0x0E7F) return 'Noto Sans Thai';
    if ((cp >= 0x1100 && cp <= 0x11FF) || (cp >= 0x3130 && cp <= 0x318F) || (cp >= 0xAC00 && cp <= 0xD7AF)) return 'Noto Sans KR';
    if (cp >= 0x3040 && cp <= 0x30FF) return 'Noto Sans JP';
    if ((cp >= 0x2E80 && cp <= 0x9FFF) || (cp >= 0xF900 && cp <= 0xFAFF) || (cp >= 0xFF00 && cp <= 0xFFEF) || (cp >= 0x20000 && cp <= 0x2FA1F)) {
      return lang === 'zh' ? 'Noto Sans SC' : lang === 'ko' ? 'Noto Sans KR' : 'Noto Sans JP';
    }
    return 'Noto Sans';
  }
  // Second choice when the first family has no glyph (a rare Han character, a symbol...).
  const BACKUPS = ['Noto Sans', 'Noto Sans JP', 'Noto Sans SC', 'Noto Sans TC', 'Noto Sans KR', 'Noto Sans Arabic', 'Noto Sans Hebrew', 'Noto Sans Thai'];
  const INTL_CSS = 'css/fonts-intl.css';

  // @font-face blocks of the site's font stylesheet: family, weight, file and unicode-range of each piece.
  function parseCss(css) {
    const out = [];
    const re = /@font-face\s*{([^}]*)}/g;
    let m;
    while ((m = re.exec(css))) {
      const b = m[1];
      const fam = /font-family:\s*'([^']+)'/.exec(b);
      const weight = /font-weight:\s*(\d+)/.exec(b);
      if (weight && weight[1] !== '400') continue; // the regular weight is enough for the list
      const url = /url\(([^)]+)\)/.exec(b);
      const range = /unicode-range:\s*([^;]+);/.exec(b);
      if (!fam || !url) continue;
      const ranges = (range ? range[1] : 'U+0-10FFFF').split(',').map((p) => {
        const [a, z] = p.trim().replace(/^U\+/i, '').split('-');
        return [parseInt(a, 16), parseInt(z || a, 16)];
      });
      // urls in the stylesheet are relative to css/
      out.push({ family: fam[1], url: new URL(url[1].replace(/['"]/g, ''), new URL(INTL_CSS, location.href)).href, ranges });
    }
    return out;
  }

  // ── Colours ───────────────────────────────────────────────────────────────────────────────
  function rgbOf(css) {
    css = (css || '').trim();
    let m = /^#([0-9a-f]{6})$/i.exec(css);
    if (m) { const n = parseInt(m[1], 16); return [(n >> 16) & 255, (n >> 8) & 255, n & 255]; }
    m = /^#([0-9a-f]{3})$/i.exec(css);
    if (m) return m[1].split('').map((c) => parseInt(c + c, 16));
    m = /rgba?\(\s*([\d.]+)[ ,]+([\d.]+)[ ,]+([\d.]+)/i.exec(css);
    if (m) return [+m[1], +m[2], +m[3]];
    return [16, 97, 125];
  }
  // A colour that reads well on white paper: too light accents (dark theme) are darkened.
  function paperAccent(rgb) {
    const lum = (0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]) / 255;
    const k = lum > 0.55 ? 0.55 / lum : 1;
    return rgb.map((v) => Math.round(v * k));
  }
  const mix = (a, b, t) => a.map((v, i) => Math.round(v * (1 - t) + b[i] * t));

  // ── Builder ───────────────────────────────────────────────────────────────────────────────
  async function build(r, L, onProgress) {
    const progress = (f) => { if (onProgress) onProgress(Math.max(0, Math.min(1, f))); };
    progress(0);
    for (const src of VENDOR) await loadScript(src);
    const { PDFDocument, rgb } = window.PDFLib;
    const fontkit = window.fontkit;

    // Every text that goes in the file, to know which characters are needed.
    const T = tops(r.list);
    const texts = [];
    for (const v of Object.values(L)) if (typeof v === 'string') texts.push(v);
    for (const v of Object.values(r.users)) texts.push(v);
    // Texts made by functions (the period line): their words count too
    if (r.list.length) texts.push(L.periodText(r.list[0].ts, r.list[r.list.length - 1].ts));
    for (const s of r.list) texts.push(s.track, s.artist, s.album);
    const used = new Set();
    for (const t of texts) for (const ch of String(t || '')) used.add(ch.codePointAt(0));

    const [regBytes, boldBytes] = await Promise.all([bytesOf(SITE_FONTS.regular), bytesOf(SITE_FONTS.bold)]);
    const baseFk = fontkit.create(regBytes);
    const missing = [...used].filter((cp) => cp > 32 && !baseFk.hasGlyphForCodePoint(cp));
    progress(0.04);

    // Pieces of Noto fonts for the characters Google Sans Flex lacks.
    const pieces = [];        // {bytes, fk, family}
    const pieceOf = new Map(); // code point -> piece index
    if (missing.length) {
      let faces = [];
      try { faces = parseCss(await fetch(INTL_CSS).then((x) => x.text())); } catch (e) { faces = []; }
      const loaded = new Map(); // url -> piece index
      const order = (cp) => { const first = familyFor(cp, L.lang); return [first].concat(BACKUPS.filter((f) => f !== first)); };
      const covering = (cp, fam) => faces.filter((f) => f.family === fam && f.ranges.some(([a, z]) => cp >= a && cp <= z));
      for (const cp of missing) {
        let done = false;
        for (const fam of order(cp)) {
          for (const face of covering(cp, fam)) {
            if (!loaded.has(face.url)) {
              try {
                const b = await bytesOf(face.url);
                pieces.push({ bytes: b, fk: fontkit.create(b), family: fam });
                loaded.set(face.url, pieces.length - 1);
              } catch (e) { loaded.set(face.url, -1); }
            }
            const i = loaded.get(face.url);
            if (i >= 0 && pieces[i].fk.hasGlyphForCodePoint(cp)) { pieceOf.set(cp, i); done = true; break; }
          }
          if (done) break;
        }
      }
    }
    progress(0.1);

    const doc = await PDFDocument.create();
    doc.registerFontkit(fontkit);
    doc.setTitle(L.reportTitle);
    doc.setCreator('LastStats');
    doc.setProducer('LastStats');
    const fReg = await doc.embedFont(regBytes, { subset: true });
    const fBold = await doc.embedFont(boldBytes, { subset: true });
    const pFonts = [];
    for (const p of pieces) pFonts.push(await doc.embedFont(p.bytes, { subset: true }));

    // Text runs: each character goes to the font that has it. Spaces and punctuation stay in the run
    // around them, so a right-to-left phrase (Arabic, Hebrew) stays one run and keeps its word order.
    const NEUTRAL = /[\s\d.,:;!?'"()\[\]\-_/&+%#@*]/;
    function runs(text, bold) {
      const base = bold ? fBold : fReg;
      const out = [];
      let cur = null;
      for (const ch of String(text || '')) {
        const cp = ch.codePointAt(0);
        let font;
        if (cp < 32) continue;
        if (baseFk.hasGlyphForCodePoint(cp)) {
          font = base;
          // Only when that font really has the character: a Japanese piece has no digits, for example
          if (cur && cur.font !== base && NEUTRAL.test(ch) && cur.fk && cur.fk.hasGlyphForCodePoint(cp)) { cur.text += ch; continue; }
        } else if (pieceOf.has(cp)) font = pFonts[pieceOf.get(cp)];
        else continue; // no font in the world has it here (an emoji): left out
        if (cur && cur.font === font) cur.text += ch;
        else { cur = { font, text: ch, fk: font === base ? null : pieces[pieceOf.get(cp)].fk }; out.push(cur); }
      }
      return out;
    }
    // Widths are summed per character (cached): much faster than measuring every cell.
    const widthCache = new Map();
    function charW(font, ch) {
      const k = font.name + '\u0001' + ch;
      let w = widthCache.get(k);
      if (w === undefined) { try { w = font.widthOfTextAtSize(ch, 1); } catch (e) { w = 0.5; } widthCache.set(k, w); }
      return w;
    }
    function widthOf(text, size, bold) {
      let w = 0;
      for (const run of runs(text, bold)) for (const ch of run.text) w += charW(run.font, ch);
      return w * size;
    }
    // Lines that fit in maxW: breaks between words, or inside a word when it is too long (Chinese, Japanese).
    function wrap(text, size, bold, maxW) {
      text = String(text || '').replace(/\s+/g, ' ').trim();
      if (!text) return [''];
      if (widthOf(text, size, bold) <= maxW) return [text];
      const lines = [];
      let line = '';
      const tokens = text.match(/\S+\s*/g) || [text];
      for (const tok of tokens) {
        if (widthOf(line + tok, size, bold) <= maxW) { line += tok; continue; }
        if (line) { lines.push(line.trim()); line = ''; }
        if (widthOf(tok, size, bold) <= maxW) { line = tok; continue; }
        for (const ch of tok) {
          if (widthOf(line + ch, size, bold) > maxW && line) { lines.push(line); line = ''; }
          line += ch;
        }
      }
      if (line.trim()) lines.push(line.trim());
      return lines;
    }
    function text(page, str, x, y, size, opts) {
      opts = opts || {};
      const color = rgb(...(opts.color || INK).map((v) => v / 255));
      let cx = x;
      if (opts.align === 'right') cx = x - widthOf(str, size, opts.bold);
      if (opts.align === 'center') cx = x - widthOf(str, size, opts.bold) / 2;
      for (const run of runs(str, opts.bold)) {
        try { page.drawText(run.text, { x: cx, y, size, font: run.font, color }); } catch (e) { /* a glyph the font refuses */ }
        let w = 0;
        for (const ch of run.text) w += charW(run.font, ch);
        cx += w * size;
      }
    }

    // ── Layout (A4, points) ──
    const W = 595.28, H = 841.89, M = 40;
    const INK = [27, 27, 31], MUTED = [95, 99, 104], LINE = [226, 228, 230];
    const ACCENT = paperAccent(rgbOf(getComputedStyle(document.documentElement).getPropertyValue('--md-primary')));
    const TINT = mix(ACCENT, [255, 255, 255], 0.88);
    const c = (a) => rgb(...a.map((v) => v / 255));
    const nf = new Intl.NumberFormat(L.lang);
    const df = (ts, o) => new Intl.DateTimeFormat(L.lang, o).format(new Date(ts * 1000));
    const roundRect = (page, x, y, w, h, rr, color) => {
      const p = 'M' + rr + ',0 H' + (w - rr) + ' Q' + w + ',0 ' + w + ',' + rr + ' V' + (h - rr) + ' Q' + w + ',' + h + ' ' + (w - rr) + ',' + h +
        ' H' + rr + ' Q0,' + h + ' 0,' + (h - rr) + ' V' + rr + ' Q0,0 ' + rr + ',0 Z';
      page.drawSvgPath(p, { x, y: y + h, color: c(color) }); // svg y goes down from (x, y + h)
    };

    let page = doc.addPage([W, H]);
    let y = H - M;
    const newPage = () => { page = doc.addPage([W, H]); y = H - M; };
    const need = (h) => { if (y - h < M + 20) newPage(); };

    // Header
    const list = r.list;
    const who = Object.entries(r.users).map(([k, u]) => ({ lfm: 'Last.fm', lb: 'ListenBrainz', sp: 'Spotify' }[k] || k) + (u ? ': ' + u : '')).join(', ');
    const pillW = widthOf('LastStats', 9, true) + 20;
    roundRect(page, W / 2 - pillW / 2, y - 18, pillW, 18, 9, TINT);
    text(page, 'LastStats', W / 2, y - 12.5, 9, { bold: true, color: ACCENT, align: 'center' });
    y -= 50;
    for (const l of wrap(L.reportTitle, 26, true, W - 2 * M)) { text(page, l, W / 2, y, 26, { bold: true, align: 'center' }); y -= 30; }
    text(page, who, W / 2, y, 10, { color: MUTED, align: 'center' }); y -= 14;
    if (list.length) text(page, L.periodText(list[0].ts, list[list.length - 1].ts), W / 2, y, 10, { color: MUTED, align: 'center' });
    y -= 28;

    // Stat tiles
    const days = list.length ? Math.max(1, Math.round((list[list.length - 1].ts - list[0].ts) / 86400) + 1) : 0;
    const stats = [[nf.format(list.length), L.total], [nf.format(T.artists.length), L.artists], [nf.format(T.tracks.length), L.tracks],
      [nf.format(T.albums.length), L.albums], [nf.format(days ? Math.round(list.length / days) : 0), L.perDay]];
    const gap = 6, tw = (W - 2 * M - gap * (stats.length - 1)) / stats.length, th = 46;
    stats.forEach(([v, lab], i) => {
      const x = M + i * (tw + gap);
      roundRect(page, x, y - th, tw, th, 12, TINT);
      text(page, v, x + 10, y - 20, 15, { bold: true, color: ACCENT });
      const ls = wrap(lab, 7.5, false, tw - 16);
      text(page, ls[0], x + 10, y - 34, 7.5, { color: MUTED });
    });
    y -= th + 26;

    // Years
    const years = new Map();
    for (const s of list) { const yy = new Date(s.ts * 1000).getFullYear(); years.set(yy, (years.get(yy) || 0) + 1); }
    if (years.size) {
      need(30 + years.size * 14);
      text(page, L.byYear, M, y, 13, { bold: true }); y -= 18;
      const maxY = Math.max(...years.values());
      for (const [yy, n] of [...years.entries()].sort((a, b) => a[0] - b[0])) {
        need(14);
        text(page, String(yy), M, y - 7, 8.5, { color: MUTED });
        const bx = M + 40, bw = W - 2 * M - 40 - 60;
        roundRect(page, bx, y - 9, bw, 6, 3, mix(ACCENT, [255, 255, 255], 0.82));
        roundRect(page, bx, y - 9, Math.max(6, bw * n / maxY), 6, 3, ACCENT);
        text(page, nf.format(n), W - M, y - 8.5, 8.5, { color: MUTED, align: 'right' });
        y -= 14;
      }
      y -= 14;
    }

    // Rankings: three lists side by side
    const colW = (W - 2 * M - 2 * 14) / 3;
    const topN = 25;
    // Pictures, when asked: a small square before each name (JPEGs made by BkImages)
    const pics = r.images && r.images.size ? r.images : null;
    const PIC = 15;
    const picCache = new Map();
    const picOf = async (kind, e) => {
      if (!pics) return null;
      const k = window.BkImages.keyOf(kind, e.label);
      if (!picCache.has(k)) {
        const p = pics.get(k);
        let img = null;
        if (p) { try { img = await doc.embedJpg(p.bytes); } catch (err) { img = null; } }
        picCache.set(k, img);
      }
      return picCache.get(k);
    };
    const rowMin = pics ? PIC + 3 : 13;
    need(40 + rowMin * topN); // the three lists stay on one page
    text(page, L.topsTitle, M, y, 13, { bold: true }); y -= 20;
    const blocks = [[L.topArtists, T.artists, false, 'artists'], [L.topTracks, T.tracks, true, 'tracks'], [L.topAlbums, T.albums, true, 'albums']];
    let top = y;
    let lowest = y;
    for (let bi = 0; bi < blocks.length; bi++) {
      const [title, items, two, kind] = blocks[bi];
      const x = M + bi * (colW + 14);
      let yy = top;
      text(page, wrap(title, 9.5, true, colW)[0], x, yy, 9.5, { bold: true }); yy -= 14;
      const shown = items.slice(0, topN);
      for (let i = 0; i < shown.length; i++) {
        const e = shown[i];
        const name = two ? e.label[0] + ', ' + e.label[1] : e.label[0];
        const countW = widthOf(nf.format(e.n), 8, true);
        const indent = 16 + (pics ? PIC + 5 : 0);
        const lines = wrap(name, 8, false, colW - indent - countW - 6).slice(0, 2);
        text(page, String(i + 1), x, yy, 8, { color: MUTED });
        if (pics) {
          const img = await picOf(kind, e);
          const py = yy - PIC + 10;
          if (img) page.drawImage(img, { x: x + 16, y: py, width: PIC, height: PIC });
          else roundRect(page, x + 16, py, PIC, PIC, 3, LINE);
        }
        lines.forEach((l, li) => text(page, l, x + indent, yy - li * 9.5, 8));
        text(page, nf.format(e.n), x + colW, yy, 8, { bold: true, align: 'right' });
        yy -= Math.max(lines.length * 9.5 + 3.5, rowMin);
      }
      lowest = Math.min(lowest, yy);
    }
    y = lowest - 18;
    progress(0.15);

    // Full history: one row per scrobble, newest first, text wrapped so nothing is cut.
    const cols = [
      { key: 'date', label: L.colDate, w: 86 },
      { key: 'artist', label: L.colArtist, w: 108 },
      { key: 'track', label: L.colTrack, w: 132 },
      { key: 'album', label: L.colAlbum, w: 98 },
      { key: 'dur', label: L.colLength, w: 34 },
      { key: 'src', label: L.colSource, w: W - 2 * M - 86 - 108 - 132 - 98 - 34 },
    ];
    const FS = 7.5, LH = 9.2, PAD = 3.2;
    const header = () => {
      let x = M;
      for (const col of cols) { text(page, col.label, x, y - 9, 7.5, { bold: true, color: MUTED }); x += col.w; }
      y -= 13;
      page.drawLine({ start: { x: M, y }, end: { x: W - M, y }, thickness: 1, color: c(LINE) });
      y -= 2;
    };
    need(60);
    text(page, L.history, M, y, 13, { bold: true }); y -= 14;
    header();
    const SRC = { lfm: 'Last.fm', lb: 'ListenBrainz', sp: 'Spotify' };
    const dateOpts = { dateStyle: 'medium', timeStyle: 'short' };
    const total = list.length;
    for (let i = total - 1, done = 0; i >= 0; i--, done++) {
      const s = list[i];
      const cells = {
        date: df(s.ts, dateOpts), artist: s.artist, track: s.track, album: s.album,
        dur: s.dur ? Math.floor(s.dur / 60) + ':' + String(s.dur % 60).padStart(2, '0') : '', src: SRC[s.src] || '',
      };
      const lines = cols.map((col) => wrap(cells[col.key], col.key === 'src' ? 6.5 : FS, false, col.w - 6));
      const h = Math.max(...lines.map((l) => l.length)) * LH + PAD * 2;
      if (y - h < M + 20) { newPage(); header(); }
      let x = M;
      cols.forEach((col, ci) => {
        lines[ci].forEach((l, li) => text(page, l, x, y - PAD - 6.6 - li * LH, col.key === 'src' ? 6.5 : FS, { color: col.key === 'date' || col.key === 'src' || col.key === 'dur' ? MUTED : INK }));
        x += col.w;
      });
      y -= h;
      page.drawLine({ start: { x: M, y }, end: { x: W - M, y }, thickness: 0.5, color: c(LINE) });
      if (done % 250 === 0) { progress(0.15 + 0.75 * done / Math.max(1, total)); await yieldNow(); }
    }

    // Footer on every page: page numbers and date.
    const pages = doc.getPages();
    const made = L.madeWith + ' LastStats, ' + new Intl.DateTimeFormat(L.lang, { dateStyle: 'long' }).format(new Date());
    pages.forEach((p, i) => {
      text(p, made, M, 22, 7, { color: MUTED });
      text(p, L.page.replace('{p}', nf.format(i + 1)).replace('{n}', nf.format(pages.length)), W - M, 22, 7, { color: MUTED, align: 'right' });
    });
    progress(0.92);
    await yieldNow();
    // objectsPerTick: pdf-lib otherwise waits on a timer every 50 objects, and browsers slow chained
    // timers down to one a minute in a background tab, so the file would take ages there.
    const out = await doc.save({ useObjectStreams: true, objectsPerTick: Infinity });
    progress(1);
    return new Blob([out], { type: 'application/pdf' });
  }

  const tops = (list) => window.BkExport.tops(list);
  window.BkPdf = { build };
})();
