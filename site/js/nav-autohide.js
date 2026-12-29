// The bar always stays. Once the page has moved, the body says so: a soft fade then goes behind the bar.
(function () {
  const update = () => document.body.classList.toggle('is-scrolled', window.scrollY > 8);
  window.addEventListener('scroll', update, { passive: true });
  update();
})();
