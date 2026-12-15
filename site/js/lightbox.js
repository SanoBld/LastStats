// Click a screenshot -> see it big in a Material You media viewer.
// Click it again to zoom in around wherever you clicked, move the mouse to pan,
// click once more (or the zoom button) to zoom out. Backdrop / X / Esc close it.
// Exposes window.Lightbox.init() so pages that inject images after load
// (like the README-driven about page) can hook new <img> triggers in too.
(function () {
  const lightbox = document.getElementById('lightbox');
  if (!lightbox) return;
  const stage = document.getElementById('lightbox-stage');
  const img = document.getElementById('lightbox-img');
  const closeBtn = document.getElementById('lightbox-close');
  const zoomBtn = document.getElementById('lightbox-zoom');
  const openLink = document.getElementById('lightbox-open');
  const hint = document.getElementById('lightbox-hint');

  const ZOOM = 2.2;
  let isZoomed = false;
  let vid = null; // <video> created on first use, shared by every video trigger
  let lastFocus = null;
  const bound = new WeakSet();

  const t = (key, fallback) => (window.i18n && i18n.t(key)) || fallback;

  function setZoom(on, e) {
    isZoomed = on;
    if (on) {
      if (e) panTo(e.clientX, e.clientY);
      else img.style.transformOrigin = 'center center';
      img.classList.add('is-zoomed');
    } else {
      img.classList.remove('is-zoomed');
    }
    hint.textContent = on ? t('lightboxZoomOut', 'Cliquez pour dézoomer') : t('lightboxZoomIn', 'Cliquez pour zoomer');
    if (zoomBtn) {
      zoomBtn.setAttribute('aria-pressed', String(on));
      zoomBtn.setAttribute('aria-label', on ? t('lightboxZoomOutLabel', 'Dézoomer') : t('lightboxZoomInLabel', 'Zoomer'));
      zoomBtn.querySelector('.ms').textContent = on ? 'remove' : 'add';
    }
  }

  // the zoom origin follows the pointer, which pans the enlarged image.
  // Measured against the unscaled layout box (offsets inside the fixed overlay),
  // not the transformed rect, so the origin doesn't drift while zoomed.
  function panTo(x, y) {
    const base = lightbox.getBoundingClientRect();
    const left = base.left + img.offsetLeft, top = base.top + img.offsetTop;
    const w = img.offsetWidth || 1, h = img.offsetHeight || 1;
    const ox = Math.min(100, Math.max(0, ((x - left) / w) * 100));
    const oy = Math.min(100, Math.max(0, ((y - top) / h) * 100));
    img.style.transformOrigin = ox + '% ' + oy + '%';
  }

  function show() {
    lastFocus = document.activeElement;
    lightbox.classList.add('is-open');
    lightbox.setAttribute('aria-hidden', 'false');
    document.body.classList.add('lightbox-locked');
    if (closeBtn) closeBtn.focus({ preventScroll: true });
  }

  function open(src, alt) {
    if (vid) { vid.pause(); vid.removeAttribute('src'); vid.hidden = true; }
    img.hidden = false;
    hint.hidden = false;
    if (zoomBtn) zoomBtn.hidden = false;
    img.src = src;
    img.alt = alt || '';
    if (openLink) openLink.href = src;
    img.style.transformOrigin = 'center center';
    setZoom(false);
    show();
  }

  // videos: same viewer, no zoom, native controls, starts where the page video is
  function openVideo(src, poster, time) {
    if (!vid) {
      vid = document.createElement('video');
      vid.controls = true;
      vid.loop = true;
      vid.muted = true;
      vid.playsInline = true;
      vid.addEventListener('click', (e) => e.stopPropagation());
      stage.appendChild(vid);
    }
    img.hidden = true;
    hint.hidden = true;
    if (zoomBtn) zoomBtn.hidden = true;
    if (openLink) openLink.href = src;
    vid.hidden = false;
    vid.poster = poster || '';
    vid.src = src;
    vid.addEventListener('loadedmetadata', function seek() {
      vid.removeEventListener('loadedmetadata', seek);
      if (time && time < vid.duration) vid.currentTime = time;
      vid.play().catch(() => {});
    });
    vid.load();
    show();
  }

  function close() {
    if (!lightbox.classList.contains('is-open')) return;
    if (vid) vid.pause();
    lightbox.classList.remove('is-open');
    lightbox.setAttribute('aria-hidden', 'true');
    document.body.classList.remove('lightbox-locked');
    setZoom(false);
    if (lastFocus && lastFocus.focus) lastFocus.focus({ preventScroll: true });
  }

  function init(root) {
    const scope = root || document;
    scope.querySelectorAll('.lightbox-trigger img').forEach((el) => {
      if (bound.has(el)) return;
      bound.add(el);
      el.style.cursor = 'zoom-in';
      el.addEventListener('click', () => open(el.currentSrc || el.src, el.alt));
    });
    scope.querySelectorAll('.lightbox-trigger video').forEach((el) => {
      if (bound.has(el)) return;
      bound.add(el);
      el.style.cursor = 'zoom-in';
      el.addEventListener('click', () => openVideo(el.currentSrc || el.src, el.poster, el.currentTime));
    });
  }

  img.addEventListener('click', (e) => {
    e.stopPropagation();
    setZoom(!isZoomed, e);
  });
  // pan while zoomed (mouse, or a finger dragging on the image)
  img.addEventListener('pointermove', (e) => {
    if (!isZoomed) return;
    if (e.pointerType !== 'mouse' && !e.pressure) return;
    panTo(e.clientX, e.clientY);
  });

  if (zoomBtn) zoomBtn.addEventListener('click', (e) => { e.stopPropagation(); setZoom(!isZoomed); });
  if (openLink) openLink.addEventListener('click', (e) => e.stopPropagation());
  closeBtn.addEventListener('click', close);
  stage.addEventListener('click', (e) => { if (e.target === stage) close(); });
  lightbox.addEventListener('click', (e) => { if (e.target === lightbox) close(); });
  document.addEventListener('keydown', (e) => {
    if (!lightbox.classList.contains('is-open')) return;
    if (e.key === 'Escape') { close(); return; }
    if ((e.key === '+' || e.key === '=' || e.key === '-') && !img.hidden) {
      setZoom(e.key !== '-');
      return;
    }
    // keep Tab inside the viewer
    if (e.key === 'Tab') {
      const items = [...lightbox.querySelectorAll('button, a[href], video[controls]')]
        .filter((el) => !el.hidden && el.offsetParent !== null);
      if (!items.length) return;
      const first = items[0], last = items[items.length - 1];
      if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
      else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
    }
  });

  window.Lightbox = { init };
  init();
})();
