// Home page: the presentation film and the "your colours, live" block.
(function () {
  'use strict';

  // The film (5 MB) is only downloaded when it is asked for; until then the page shows a picture of it.
  const film = document.getElementById('film');
  const playBtn = document.getElementById('film-play');
  if (film && playBtn) {
    playBtn.addEventListener('click', () => {
      const v = document.createElement('video');
      v.src = film.dataset.src;
      v.poster = film.querySelector('img').currentSrc;
      v.controls = true;
      v.playsInline = true;
      v.setAttribute('aria-label', playBtn.getAttribute('aria-label') || 'LastStats');
      film.appendChild(v);
      film.classList.add('is-playing');
      v.play().catch(() => {}); // refused by the browser: its own controls are there
      v.focus({ preventScroll: true });
    });
  }

  // The block repaints the whole site with the same colours and styles as the app (js/palette.js).
  const box = document.getElementById('colors-live');
  if (!box) return;
  const swatches = box.querySelector('.color-swatches');
  const styles = box.querySelector('.color-modes');
  function build() {
    const accent = window.LSAccent;
    if (!accent) return;
    accent.hues.forEach((h) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'color-sw';
      b.style.background = accent.swatch(h);
      b.setAttribute('aria-label', accent.label() + ' ' + (accent.hues.indexOf(h) + 1));
      b.addEventListener('click', () => accent.pick(h));
      swatches.appendChild(b);
    });
    accent.styles.forEach((m) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'md-ripple';
      b.setAttribute('role', 'radio');
      b.addEventListener('click', () => accent.pickStyle(m));
      styles.appendChild(b);
    });
    const sync = () => {
      const now = accent.current();
      [...swatches.children].forEach((b, i) => {
        b.classList.toggle('is-active', accent.hues[i] === now.hue);
        b.setAttribute('aria-pressed', accent.hues[i] === now.hue);
      });
      [...styles.children].forEach((b, i) => {
        const m = accent.styles[i];
        b.classList.toggle('is-active', m === now.style);
        b.setAttribute('aria-checked', m === now.style);
        b.textContent = accent.styleName(m);
      });
    };
    document.addEventListener('accentchange', sync);
    if (window.i18n) window.i18n.onChange(sync);
    sync();
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', build); else build();
})();
