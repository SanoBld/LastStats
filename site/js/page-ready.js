// Last script of every page. Runs what waits for the page (onPage). Coming from another page of the site, what is on screen is shown at once,
// without its entrance, then the page is released (see js/page-transition.js).
(function (d) {
  'use strict';
  const root = d.documentElement;
  if (window.onPage) window.onPage.flush();
  if (root.classList.contains('from-site')) {
    d.querySelectorAll('.reveal, .reveal-fade, .reveal-x').forEach((e) => {
      if (e.getBoundingClientRect().top >= innerHeight) return;
      e.style.transition = 'none';
      e.classList.add('in-view');
      setTimeout(() => { e.style.transition = ''; }, 100);
    });
  }
  root.classList.remove('page-wait');
})(document);
