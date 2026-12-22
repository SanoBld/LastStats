// Page and colour transitions, as in the app. Loaded in <head>, before the first paint.
//  - from one page of the site to another: the tabs of the app (M3FadeThroughStack). The new page slides in
//    24 px from the side of its tab while the old one fades away; the tab bar stays, its pill moves.
//    Browsers without cross-document view transitions simply open the page.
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

  // the page comes in whole: its own entrance (animations.js) would play on top of the transition
  if (previous()) root.classList.add('from-site');

  window.addEventListener('pagereveal', (e) => {
    const from = previous();
    if (!e.viewTransition || !from) return;
    const dir = place(location.href) >= place(from) ? 'vt-forward' : 'vt-back';
    root.classList.add(dir);
    const done = () => root.classList.remove(dir);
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
