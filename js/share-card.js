// The share pictures of share.html, drawn on a canvas the same way as the app draws them.
//
// KEEP IN SYNC WITH THE APP: ui/components/ShareCard.kt (frame, blobs, rows, tiles, mark, logo),
// ui/screens/detail/DetailSheet.kt (DetailShareCard) and ui/theme/Shapes.kt (picture shapes).
// Sizes below are the app's dp; the canvas is 3 pixels per dp, so 9:16 is 1080 x 1920 like in the app.
// The app only makes 9:16: the other formats keep the same parts and move them around.
(function () {
  'use strict';

  const FORMATS = { '9:16': [360, 640], '4:5': [360, 450], '1:1': [360, 360], '16:9': [640, 360] };
  const DENSITY = 3;
  const FONT = () => "'Google Sans Flex', " + (getComputedStyle(document.documentElement).getPropertyValue('--font-intl').trim() || "'Noto Sans'") + ', system-ui, sans-serif';

  // ── Colours ─────────────────────────────────────────────────────────────────────────────────
  const rgb = (h) => [1, 3, 5].map((i) => parseInt(h.substr(i, 2), 16));
  const mix = (a, b, t) => { const x = rgb(a), y = rgb(b); return '#' + x.map((v, i) => Math.round(v + (y[i] - v) * t).toString(16).padStart(2, '0')).join(''); };
  const alpha = (h, a) => 'rgba(' + rgb(h).join(',') + ',' + a + ')';
  function colours(s) {
    return {
      bg: mix(s.surface, s['primary-container'], 0.45), // shareSolidColor
      primary: s.primary, onPrimary: s['on-primary'], primaryContainer: s['primary-container'],
      secondary: s.secondary, tertiary: s.tertiary,
      secondaryContainer: s['secondary-container'], onSecondaryContainer: s['on-secondary-container'],
      onSurface: s['on-surface'], onSurfaceVariant: s['on-surface-variant'], surfaceHigh: s['surface-container-high'],
      soft: mix(s['on-primary-container'], s.primary, 0.55), // shareSoft
      name: mix(s['on-surface'], s.primary, 0.55), // shareName
    };
  }

  // ── Shapes ──────────────────────────────────────────────────────────────────────────────────
  // Same seed, same shape as the app (shapeIndexFor)
  function shapeIndexFor(seed) {
    let h = 17;
    for (let i = 0; i < seed.length; i++) h = (Math.imul(h, 31) + seed.charCodeAt(i)) & 0x7fffffff;
    return h % 10;
  }
  const paths = new Map();
  const unit = (d) => { let p = paths.get(d); if (!p) { p = new Path2D(d); paths.set(d, p); } return p; };
  // A Material shape (drawn in a 1 x 1 box) scaled to the given square
  function shaped(d, x, y, size) {
    const p = new Path2D();
    p.addPath(unit(d), new DOMMatrix([size, 0, 0, size, x, y]));
    return p;
  }
  function rounded(x, y, w, h, r) {
    const p = new Path2D();
    r = Math.min(r, w / 2, h / 2);
    p.moveTo(x + r, y);
    p.arcTo(x + w, y, x + w, y + h, r);
    p.arcTo(x + w, y + h, x, y + h, r);
    p.arcTo(x, y + h, x, y, r);
    p.arcTo(x, y, x + w, y, r);
    p.closePath();
    return p;
  }
  /** Outline of a picture: mode "mix" (Material shape picked from the seed), "square" or "circle". */
  function pictureShape(mode, seed, x, y, size) {
    if (mode === 'square') return rounded(x, y, size, size, size * 0.14);
    const S = window.LS_SHAPES;
    return shaped(mode === 'circle' ? S.picture[1] : S.picture[shapeIndexFor(seed)], x, y, size);
  }

  // ── Text ────────────────────────────────────────────────────────────────────────────────────
  const font = (g, size, weight) => { g.font = weight + ' ' + size + 'px ' + FONT(); };
  function cut(g, text, width) {
    if (g.measureText(text).width <= width) return text;
    const chars = Array.from(text);
    while (chars.length && g.measureText(chars.join('') + '…').width > width) chars.pop();
    return chars.join('').trimEnd() + '…';
  }
  // Up to `max` lines, cut between words (between letters for a word longer than the line)
  function lines(g, text, width, max) {
    const out = [];
    let line = '';
    for (const word of text.split(/\s+/)) {
      const next = line ? line + ' ' + word : word;
      if (g.measureText(next).width <= width) { line = next; continue; }
      if (line) out.push(line);
      line = word;
      while (g.measureText(line).width > width && out.length < max - 1) {
        const chars = Array.from(line);
        let i = chars.length;
        while (i > 1 && g.measureText(chars.slice(0, i).join('')).width > width) i--;
        out.push(chars.slice(0, i).join(''));
        line = chars.slice(i).join('');
      }
    }
    if (line) out.push(line);
    if (out.length > max) out.splice(max - 1, out.length, out.slice(max - 1).join(' '));
    return out.map((l) => cut(g, l, width));
  }
  /** One line in a box of height `lh`, centred (align "center") or from the left edge. Returns lh. */
  function line(g, text, x, y, width, size, weight, color, lh, align) {
    font(g, size, weight);
    g.fillStyle = color;
    g.textAlign = align || 'center';
    g.textBaseline = 'middle';
    g.fillText(cut(g, text, width), align === 'left' ? x : align === 'right' ? x + width : x + width / 2, y + lh / 2);
    return lh;
  }
  // One line that gets smaller until it fits (ShareFitLine)
  function fitLine(g, text, x, y, width, max, weight, color, lh, align) {
    let size = max;
    for (font(g, size, weight); size > 8 && g.measureText(text).width > width; font(g, size, weight)) size -= 0.5;
    return line(g, text, x, y, width, size, weight, color, lh, align);
  }

  // ── Parts ───────────────────────────────────────────────────────────────────────────────────
  // The LastStats logo, same geometry as AppLogo
  function logo(g, x, y, size, color) {
    const u = size / 1024;
    g.fillStyle = color;
    [[349, 374, 290], [476, 299, 440], [603, 399, 240]].forEach(([bx, by, h]) => g.fill(rounded(x + bx * u, y + by * u, 72 * u, h * u, 36 * u)));
    g.beginPath();
    g.arc(x + 512 * u, y + 843 * u, 48 * u, 0, Math.PI * 2);
    g.fill();
  }
  const MARK_H = 34.5;
  // "LastStats" and the logo (ShareMark), centred in the width
  function mark(g, x, y, width, color) {
    const k = 1.15, gap = 5 * k, size = 30 * k, kept = size * 0.4;
    font(g, 11 * k, 700);
    const tw = g.measureText('LastStats').width;
    const left = x + (width - tw - gap - kept) / 2;
    line(g, 'LastStats', left, y, tw + 1, 11 * k, 700, color, size, 'left');
    logo(g, left + tw + gap - (size - kept) / 2, y, size, color);
  }

  function blob(g, lobes, x, y, size, color) {
    g.fillStyle = color;
    g.fill(shaped(window.LS_SHAPES.cookie[lobes], x, y, size));
  }

  function initials(name) {
    const words = String(name || '').replace(/[([].*?[)\]]/g, ' ').split(/[\s\-–—_./&+]+/).filter((w) => /[\p{L}\p{N}]/u.test(w));
    const first = (w) => Array.from(w.replace(/^[^\p{L}\p{N}]+/u, ''))[0] || '';
    return (words.slice(0, 2).map(first).join('') || Array.from(String(name || '♪'))[0]).toUpperCase();
  }

  /** A picture cropped to fill its shape; without one, the initials of the name. */
  function picture(g, c, img, name, x, y, size, mode) {
    const path = pictureShape(mode, name, x, y, size);
    g.save();
    g.clip(path);
    if (img) {
      const side = Math.min(img.width, img.height);
      g.drawImage(img, (img.width - side) / 2, (img.height - side) / 2, side, side, x, y, size, size);
    } else {
      g.fillStyle = c.surfaceHigh;
      g.fillRect(x, y, size, size);
      line(g, initials(name), x, y, size, size * 0.34, 700, c.primary, size);
    }
    g.restore();
  }

  // ── Frame (ShareCardFrame) ──────────────────────────────────────────────────────────────────
  function background(g, c, W, H) {
    g.fillStyle = c.bg;
    g.fillRect(0, 0, W, H);
  }
  function blobs(g, c, W, H, hasCover) {
    const sy = H / 640;
    if (!hasCover) blob(g, 8, W - 200 + 60, -60, 200, alpha(c.primary, 0.10));
    blob(g, 12, -80, H - 170 - 90 * sy, 170, alpha(c.tertiary, 0.08));
    blob(g, 6, W - 190 + 75, 250 * sy, 190, alpha(c.secondary, 0.09));
    blob(g, 10, W - 240 + 55, H - 240 + 80, 240, alpha(c.primary, 0.08));
  }
  // Picture band at the top, fading into the card colour (ShareCoverBand)
  function cover(g, c, img, W, height) {
    const off = document.createElement('canvas');
    off.width = W * DENSITY;
    off.height = height * DENSITY;
    const o = off.getContext('2d');
    const scale = Math.max(off.width / img.width, off.height / img.height);
    o.drawImage(img, (off.width - img.width * scale) / 2, (off.height - img.height * scale) / 2, img.width * scale, img.height * scale);
    o.globalCompositeOperation = 'destination-in';
    let f = o.createLinearGradient(0, 0, 0, off.height);
    f.addColorStop(0, 'rgba(0,0,0,.9)');
    f.addColorStop(1, 'rgba(0,0,0,0)');
    o.fillStyle = f;
    o.fillRect(0, 0, off.width, off.height);
    g.drawImage(off, 0, 0, W, height);
    f = g.createLinearGradient(0, 0, 0, height);
    f.addColorStop(0, 'rgba(0,0,0,.5)');
    f.addColorStop(1, 'rgba(0,0,0,0)');
    g.fillStyle = f;
    g.fillRect(0, 0, W, height);
  }

  const headerHeight = (d) => (d.kicker ? 18 : 0) + 29 + (d.period ? 16 : 0);
  function header(g, c, d, x, y, w, onCover) {
    const c1 = onCover ? 'rgba(255,255,255,.9)' : c.soft;
    if (d.kicker) y += line(g, d.kicker, x, y, w, 12, 700, c1, 16) + 2;
    y += fitLine(g, d.title, x, y, w, 24, 700, onCover ? '#ffffff' : c.onSurface, 29);
    if (d.period) y += line(g, d.period, x, y, w, 13, 600, c1, 16);
    return y;
  }
  function footerHeight(g, d, w) {
    if (!d.sources) return 8 + MARK_H;
    font(g, 9, 600);
    return 8 + lines(g, d.sources, w, 2).length * 11 + 2 + MARK_H;
  }
  function footer(g, c, d, x, y, w) {
    y += 8;
    if (d.sources) {
      font(g, 9, 600);
      for (const l of lines(g, d.sources, w, 2)) y += line(g, l, x, y, w, 9, 600, alpha(c.soft, 0.75), 11);
      y += 2;
    }
    mark(g, x, y, w, alpha(c.soft, 0.7));
  }

  // ── Detail card (DetailShareCard) ───────────────────────────────────────────────────────────
  // What is under the picture: name (or logo), second line, numbers, tags. Drawn when `draw` is
  // true; always returns its height.
  function facts(g, c, d, x, y, w, draw, compact) {
    const start = y;
    if (d.logo) {
      const ratio = d.logo.width / Math.max(1, d.logo.height);
      const max = compact ? 56 : 112;
      const h = Math.min(ratio < 1.8 ? max : max * 0.8, w / ratio);
      if (draw) logoImage(g, c, d.logo, x + (w - h * ratio) / 2, y, h * ratio, h);
      y += h;
    } else {
      font(g, 24, 700);
      for (const l of lines(g, d.name, w, compact ? 1 : 2)) {
        if (draw) line(g, l, x, y, w, 24, 700, c.primary, 27);
        y += 27;
      }
      if (d.sub) {
        if (draw) line(g, d.sub, x, y, w, 14, 600, c.soft, 18);
        y += 18;
      }
    }
    const stats = d.stats || [];
    if (stats.length) {
      y += compact ? 10 : 16;
      const gap = 8, tw = (w - gap * (stats.length - 1)) / stats.length, th = compact ? 52 : 62;
      if (draw) {
        stats.forEach(([label, value], i) => {
          const tx = x + i * (tw + gap);
          g.fillStyle = alpha(c.primaryContainer, 0.55);
          g.fill(rounded(tx, y, tw, th, 18));
          const top = y + (th - 36) / 2;
          fitLine(g, value, tx + 6, top, tw - 12, 21, 700, c.primary, 23);
          fitLine(g, label, tx + 6, top + 23, tw - 12, 10, 600, c.soft, 13);
        });
      }
      y += th;
    }
    if (d.tags && d.tags.length && !compact) {
      y += 10;
      font(g, 12, 700);
      const chips = [];
      let total = -6;
      for (const t of d.tags) {
        const cw = g.measureText(t).width + 20;
        if (total + cw + 6 > w) break;
        chips.push([t, cw]);
        total += cw + 6;
      }
      let cx = x + (w - total) / 2;
      for (const [t, cw] of chips) {
        if (draw) {
          g.fillStyle = c.secondaryContainer;
          g.fill(rounded(cx, y, cw, 23, 12));
          line(g, t, cx, y, cw, 12, 700, c.onSecondaryContainer, 23);
        }
        cx += cw + 6;
      }
      y += 23;
    }
    return y - start;
  }
  // A one colour logo takes the text colour, so it stays readable on any theme (logoTint)
  function logoImage(g, c, img, x, y, w, h) {
    const off = document.createElement('canvas');
    off.width = Math.max(1, Math.round(w * DENSITY));
    off.height = Math.max(1, Math.round(h * DENSITY));
    const o = off.getContext('2d', { willReadFrequently: true });
    o.drawImage(img, 0, 0, off.width, off.height);
    const px = o.getImageData(0, 0, off.width, off.height).data;
    let seen = 0, coloured = 0, light = 0;
    for (let i = 0; i < px.length; i += 12) {
      if (px[i + 3] < 128) continue;
      const r = px[i] / 255, gg = px[i + 1] / 255, b = px[i + 2] / 255;
      seen++;
      light += 0.2126 * r + 0.7152 * gg + 0.0722 * b;
      if (Math.max(r, gg, b) - Math.min(r, gg, b) > 0.16) coloured++;
    }
    const bg = rgb(c.bg).map((v) => v / 255);
    const s = 0.2126 * bg[0] + 0.7152 * bg[1] + 0.0722 * bg[2];
    const l = seen ? light / seen : 1;
    if (coloured < seen / 10 || (Math.max(l, s) + 0.05) / (Math.min(l, s) + 0.05) < 2.2) {
      o.globalCompositeOperation = 'source-in';
      o.fillStyle = c.onSurface;
      o.fillRect(0, 0, off.width, off.height);
    }
    g.drawImage(off, x, y, w, h);
  }

  function detailCard(g, c, d, W, H) {
    const band = d.cover && d.image;
    if (W > H) {
      background(g, c, W, H);
      if (band) cover(g, c, d.image, W, 150);
      blobs(g, c, W, H, band);
      const size = H - 56;
      picture(g, c, d.image, d.name, 24, 28, size, d.shape);
      const x = 24 + size + 20, w = W - x - 20;
      const bottom = H - 10 - footerHeight(g, d, w);
      footer(g, c, d, x, bottom, w);
      // Title and numbers together, in the middle of the room left above the mark
      const head = headerHeight(d) + 14;
      const h = facts(g, c, d, x, 0, w, false, false);
      const room = bottom - 14 - head;
      const k = Math.min(1, room / h);
      const top = 14 + Math.max(0, (room - h * k) / 2);
      header(g, c, d, x, top, w, band);
      g.save();
      g.translate(x + (w - w * k) / 2, top + head);
      g.scale(k, k);
      facts(g, c, d, 0, 0, w, true, false);
      g.restore();
      return;
    }
    background(g, c, W, H);
    const compact = H < 600;
    if (band) cover(g, c, d.image, W, compact ? 110 : 150);
    blobs(g, c, W, H, band);
    const x = 14, w = W - 28;
    const top = H < 400 ? 14 : 26;
    const y = header(g, c, d, x, top, w, band) + (band && !compact ? 22 : 12);
    const bottom = H - 10 - footerHeight(g, d, w);
    footer(g, c, d, x, bottom, w);
    const gap = compact ? 10 : 14;
    const under = facts(g, c, d, x, 0, w, false, compact);
    // The picture takes all the room the text leaves, as big as the card allows
    const size = Math.max(60, Math.min(w, bottom - y - gap - under));
    const free = bottom - y - size - gap - under;
    const py = y + Math.max(0, free / 2);
    picture(g, c, d.image, d.name, (W - size) / 2, py, size, d.shape);
    facts(g, c, d, x, py + size + gap, w, true, compact);
  }

  // ── Top list card (ShareRow lines) ──────────────────────────────────────────────────────────
  const ROW_H = 58;
  function row(g, c, d, r, i, x, y, w) {
    y += 3;
    g.fillStyle = alpha(c.primaryContainer, 0.55);
    g.fill(rounded(x, y, w, 52, 18));
    let cx = x + 8;
    line(g, String(i + 1), cx, y, 24, 18, 700, c.primary, 52);
    cx += 30;
    picture(g, c, r.image, r.name, cx, y + 6, 40, d.shape);
    cx += 50;
    font(g, 13, 700);
    const vw = r.value ? g.measureText(r.value).width : 0;
    const tw = x + w - 8 - cx - (vw ? vw + 6 : 0);
    const top = y + (52 - (r.sub ? 31 : 17)) / 2;
    line(g, r.name, cx, top, tw, 14, 700, c.name, 17, 'left');
    if (r.sub) line(g, r.sub, cx, top + 17, tw, 11.5, 400, c.soft, 14, 'left');
    if (r.value) line(g, r.value, x + w - 8 - vw, y, vw + 1, 13, 700, c.primary, 52, 'left');
  }
  // The rows, made smaller together when they are too tall (ShareFit)
  function rowsIn(g, c, d, x, y, w, room) {
    const h = d.rows.length * ROW_H;
    const k = Math.min(1, room / h);
    g.save();
    g.translate(x, y + Math.max(0, (room - h * k) / 2));
    g.scale(k, k);
    d.rows.forEach((r, i) => row(g, c, d, r, i, 0, i * ROW_H, w / k));
    g.restore();
  }
  function listCard(g, c, d, W, H) {
    const first = d.rows[0];
    const band = d.cover && first && first.image;
    background(g, c, W, H);
    if (band) cover(g, c, first.image, W, H < 600 ? 110 : 150);
    blobs(g, c, W, H, band);
    if (W > H) {
      const lw = 236;
      let y = header(g, c, d, 16, 18, lw, band) + 12;
      const bottom = H - 10 - footerHeight(g, d, lw);
      footer(g, c, d, 16, bottom, lw);
      const size = Math.min(lw, bottom - y);
      if (first) picture(g, c, first.image, first.name, 16 + (lw - size) / 2, y + (bottom - y - size) / 2, size, d.shape);
      rowsIn(g, c, d, 16 + lw + 16, 16, W - lw - 48, H - 32);
      return;
    }
    const x = 14, w = W - 28;
    const y = header(g, c, d, x, H < 400 ? 14 : 26, w, band) + (band ? 22 : 12);
    const bottom = H - 10 - footerHeight(g, d, w);
    footer(g, c, d, x, bottom, w);
    rowsIn(g, c, d, x, y, w, bottom - y);
  }

  /**
   * Draws a card into `canvas`. data: {kind: 'detail'|'list', scheme, format, kicker, title, period, sources,
   * shape, cover, and for a detail: name, sub, image, logo, stats [[label, value]], tags; for a list: rows
   * [{name, sub, value, image}]}.
   */
  function draw(canvas, data) {
    const [W, H] = FORMATS[data.format] || FORMATS['9:16'];
    canvas.width = W * DENSITY;
    canvas.height = H * DENSITY;
    const g = canvas.getContext('2d');
    g.setTransform(DENSITY, 0, 0, DENSITY, 0, 0);
    g.imageSmoothingQuality = 'high';
    g.direction = document.documentElement.dir === 'rtl' ? 'rtl' : 'ltr';
    g.clip(rounded(0, 0, W, H, 28));
    const c = colours(data.scheme);
    (data.kind === 'list' ? listCard : detailCard)(g, c, data, W, H);
  }

  window.BkShareCard = { draw, FORMATS, initials, shapeIndexFor };
})();
