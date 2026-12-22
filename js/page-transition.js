// Page and colour transitions, as in the app. Loaded in <head>, before the first paint.
//  - from one page of the site to another: the tabs of the app (M3FadeThroughStack). The new page slides in
//    24 px from the side of its tab while the old one fades away; the tab bar stays, its pill moves.
//    Browsers without cross-document view transitions open the page already complete, without an entrance.
//  - the page is shown in one go: nothing is painted until its texts, icons and scripts are in place
//    (html.page-wait, removed by js/page-ready.js at the end of <body>).
//  - onPage(fn): runs fn once the page is read but before it is painted (texts in the visitor's language, built
//    blocks), so nothing changes under the visitor's eyes. pageSettled: resolved when the transition is over;
//    videos and counters wait for it.
//  - softSwap(fn): runs fn (new colours, light / dark) and cross-fades from the old look to the new one.
(function (d) {
  'use strict';
  const root = d.documentElement;
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  const TABS = ['index', 'releases', 'news', 'help', 'backup'];

  // place of a page in the tab bar; the pages opened from the footer come after the tabs
  function place(url) {
    const name = new URL(url, location.href).pathname.split('/').pop().replace(/\.html$/, '') || 'index';
    const i = TABS.indexOf(name);
    return i < 0 ? TABS.length : i;
  }

  // page of this site we come from, null for a first visit, a reload or an unsupported browser
  function previous() {
    const act = window.navigation && window.navigation.activation;
    if (!('onpagereveal' in window) || reduced.matches || !act || !act.from || !act.from.url) return null;
    if (act.navigationType === 'reload' || new URL(act.from.url).origin !== location.origin) return null;
    return act.from.url;
  }

  // opened from a link of this site, in any browser (Firefox has no navigation.activation)
  function fromLink() {
    if (previous()) return true;
    const nav = performance.getEntriesByType('navigation')[0];
    if (nav && nav.type === 'reload') return false;
    try { return !!d.referrer && new URL(d.referrer).origin === location.origin; } catch (e) { return false; }
  }

  let queue = [];
  function flush() { const q = queue; queue = null; if (q) q.forEach((fn) => { try { fn(); } catch (e) { console.error(e); } }); }
  window.onPage = (fn) => { if (queue) queue.push(fn); else fn(); };
  window.onPage.flush = flush; // called by js/page-ready.js
  d.addEventListener('DOMContentLoaded', flush);

  let settle;
  window.pageSettled = new Promise((r) => { settle = r; });
  if (!('onpagereveal' in window)) settle(); else setTimeout(settle, 4000);

  // the page comes in whole: its own entrance (animations.js) would play on top of the transition
  if (fromLink()) {
    root.classList.add('from-site', 'page-wait');
    // Chrome, Safari: the old page stays on screen until #page-end is read
    const hold = d.createElement('link');
    hold.rel = 'expect'; hold.href = '#page-end'; hold.setAttribute('blocking', 'render');
    d.head.appendChild(hold);
    setTimeout(() => root.classList.remove('page-wait'), 2500); // never leave a page hidden
  }

  // the next page is fetched as soon as a link is pointed at or pressed
  if (HTMLScriptElement.supports && HTMLScriptElement.supports('speculationrules')) {
    const rules = d.createElement('script');
    rules.type = 'speculationrules';
    rules.textContent = JSON.stringify({ prefetch: [{ where: { href_matches: new URL('.', location.href).pathname + '*' }, eagerness: 'moderate' }] });
    d.head.appendChild(rules);
  }

  window.addEventListener('pagereveal', (e) => {
    const from = previous();
    if (!e.viewTransition || !from) { settle(); return; }
    const dir = place(location.href) >= place(from) ? 'vt-forward' : 'vt-back';
    root.classList.add(dir);
    const done = () => { root.classList.remove(dir); settle(); };
    e.viewTransition.finished.then(done, done);
  });

  let current = null;
  window.softSwap = function (fn) {
    if (!d.startViewTransition || reduced.matches || d.hidden) { fn(); return; }
    root.classList.add('vt-soft');
    const t = current = d.startViewTransition(fn);
    const done = () => { if (current === t) { current = null; root.classList.remove('vt-soft'); } };
    t.ready.catch(() => {}); // a quick second tap skips the first fade
    t.finished.then(done, done);
  };
})(document);
