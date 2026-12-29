// Help page, illustrated tour: the screenshots exist in French and in English.
// French readers get the French app, everyone else the English one.
(function () {
  const shots = document.querySelectorAll('img[data-shot]');
  const moved = document.querySelectorAll('.pin[data-x-en]');
  if (!shots.length) return;
  function update() {
    const fr = (window.i18n ? i18n.lang : document.documentElement.lang) === 'fr';
    shots.forEach((img) => {
      const src = `assets/img/help/${fr ? 'fr' : 'en'}/${img.dataset.shot}.webp`;
      if (img.getAttribute('src') !== src) img.setAttribute('src', src);
    });
    moved.forEach((p) => {
      if (!p.dataset.xFr) { p.dataset.xFr = p.style.getPropertyValue('--x'); p.dataset.yFr = p.style.getPropertyValue('--y'); }
      p.style.setProperty('--x', fr ? p.dataset.xFr : p.dataset.xEn);
      p.style.setProperty('--y', fr ? p.dataset.yFr : p.dataset.yEn);
    });
  }
  update();
  if (window.i18n) i18n.onChange(update);
})();
