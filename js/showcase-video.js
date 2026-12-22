// Plays showcase videos only while visible (they are not downloaded before). Reduced motion or data saver: no autoplay, show controls.
(function () {
  const vids = Array.from(document.querySelectorAll('video.showcase-video'));
  if (!vids.length) return;
  const saver = navigator.connection && navigator.connection.saveData;
  // The page shows the first frame as a picture; the video replaces it only once a frame is really drawn
  vids.forEach((v) => v.addEventListener('playing', () => {
    const on = () => v.classList.add('is-on');
    if (v.requestVideoFrameCallback) v.requestVideoFrameCallback(on); else on();
  }, { once: true }));
  if (saver || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    vids.forEach((v) => { v.removeAttribute('autoplay'); v.pause(); v.controls = true; v.classList.add('is-on'); });
    return;
  }
  const io = new IntersectionObserver((entries) => {
    entries.forEach((e) => {
      if (e.isIntersecting) e.target.play().catch(() => {});
      else e.target.pause();
    });
  }, { threshold: 0.35 });
  window.pageSettled.then(() => vids.forEach((v) => io.observe(v)));
})();
