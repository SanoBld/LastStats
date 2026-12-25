// Smooth appearing for the whole site: blocks unfold instead of popping in, and the page scrolls gently
// to what just appeared. Same curves as the app (Material 3 Expressive). Off when the system asks for
// less motion.
//  - Smooth.show(el, {scroll}), Smooth.hide(el), Smooth.toggle(el, on): for scripts
//  - any element that loses its "hidden" attribute unfolds by itself (help search, lists, statuses...)
//  - every <details> opens and closes with the same motion
(function () {
  'use strict';
  const reduced = () => matchMedia('(prefers-reduced-motion: reduce)').matches;
  const EASE_IN = 'cubic-bezier(.05,.7,.1,1)';   // emphasized decelerate: things arriving
  const EASE_OUT = 'cubic-bezier(.3,0,.8,.15)';  // emphasized accelerate: things leaving
  const busy = new WeakMap();
  const leaving = new WeakSet(); // blocks folding away, not hidden yet
  let own = false; // our own changes of "hidden" must not start a second animation

  function setHidden(el, v) { own = true; el.hidden = v; Promise.resolve().then(() => { own = false; }); }

  function unfold(el, opts) {
    const prev = busy.get(el);
    if (prev) prev.cancel();
    if (reduced() || !el.animate) { if (opts && opts.scroll) scrollTo(el); return; }
    const h = el.getBoundingClientRect().height;
    if (!h) return;
    const cs = getComputedStyle(el);
    const a = el.animate([
      { height: '0px', opacity: 0, transform: 'translateY(-8px)', paddingTop: '0px', paddingBottom: '0px', marginTop: '0px', marginBottom: '0px', overflow: 'hidden' },
      { height: h + 'px', opacity: 1, transform: 'none', paddingTop: cs.paddingTop, paddingBottom: cs.paddingBottom, marginTop: cs.marginTop, marginBottom: cs.marginBottom, overflow: 'hidden' },
    ], { duration: Math.min(600, 260 + h * 0.4), easing: EASE_IN });
    busy.set(el, a);
    a.onfinish = a.oncancel = () => busy.delete(el);
    if (opts && opts.scroll) setTimeout(() => scrollTo(el), 60);
  }

  function scrollTo(el) {
    const r = el.getBoundingClientRect();
    // Already fully visible: no need to move the page.
    if (r.top >= 70 && r.bottom <= innerHeight) return;
    el.scrollIntoView({ behavior: reduced() ? 'auto' : 'smooth', block: 'start' });
  }

  function show(el, opts) {
    if (!el) return;
    // Shown again while folding away: stop that, or it would hide the block once done.
    if (leaving.has(el)) {
      leaving.delete(el);
      busy.get(el).cancel();
      unfold(el, opts);
      return;
    }
    if (!el.hidden) { if (opts && opts.scroll) scrollTo(el); return; }
    setHidden(el, false);
    unfold(el, opts);
  }

  function hide(el) {
    if (!el || el.hidden) return;
    const prev = busy.get(el);
    if (prev) prev.cancel();
    const h = el.getBoundingClientRect().height;
    if (reduced() || !el.animate || !h) { setHidden(el, true); return; }
    const cs = getComputedStyle(el);
    const a = el.animate([
      { height: h + 'px', opacity: 1, paddingTop: cs.paddingTop, paddingBottom: cs.paddingBottom, marginTop: cs.marginTop, marginBottom: cs.marginBottom, overflow: 'hidden' },
      { height: '0px', opacity: 0, paddingTop: '0px', paddingBottom: '0px', marginTop: '0px', marginBottom: '0px', overflow: 'hidden' },
    ], { duration: Math.min(380, 180 + h * 0.25), easing: EASE_OUT });
    busy.set(el, a);
    leaving.add(el);
    a.onfinish = () => { leaving.delete(el); busy.delete(el); setHidden(el, true); };
    a.oncancel = () => { if (busy.get(el) === a) busy.delete(el); };
  }

  const toggle = (el, on, opts) => (on ? show(el, opts) : hide(el));

  // Elements shown by other scripts (el.hidden = false) unfold too.
  function watch() {
    if (!window.MutationObserver) return;
    new MutationObserver((list) => {
      if (own) return;
      for (const m of list) {
        const el = m.target;
        if (m.oldValue === null || el.hidden) continue; // it was not hidden before, or is hidden now
        if (el.closest('nav, .lightbox, .dl-modal, [data-no-smooth]')) continue;
        unfold(el);
      }
    }).observe(document.body, { subtree: true, attributes: true, attributeFilter: ['hidden'], attributeOldValue: true });
  }

  // <details>: the content unfolds and folds back instead of jumping.
  function details() {
    document.addEventListener('click', (e) => {
      // Already handled by the page's own script (the versions page animates its file lists itself):
      // a second animation on the same click would close what the first one opens.
      if (e.defaultPrevented) return;
      const sum = e.target.closest('details > summary');
      if (!sum || reduced() || sum.closest('[data-no-smooth]')) return;
      const d = sum.parentElement;
      const body = [...d.children].filter((c) => c !== sum);
      if (!body.length || !d.animate) return;
      e.preventDefault();
      if (!d.open) {
        d.open = true;
        body.forEach((c) => unfold(c));
      } else {
        const start = d.getBoundingClientRect().height;
        const end = sum.getBoundingClientRect().height;
        const a = d.animate([{ height: start + 'px', overflow: 'hidden' }, { height: end + 'px', overflow: 'hidden' }],
          { duration: Math.min(380, 180 + (start - end) * 0.25), easing: EASE_OUT });
        a.onfinish = () => { d.open = false; };
      }
    });
  }

  window.Smooth = { show, hide, toggle };
  const init = () => { watch(); details(); };
  onPage(init);
})();
