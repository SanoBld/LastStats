// moves the decorative glow blob to follow the mouse, disabled on touch via CSS
(function () {
  const glow = document.getElementById('cursor-glow');
  if (!glow) return;

  // one update per frame at most, however fast the mouse sends events
  let x = 0, y = 0, queued = false;
  const paint = () => {
    queued = false;
    glow.style.transform = `translate3d(${x}px, ${y}px, 0) translate(-50%, -50%)`;
  };
  window.addEventListener('mousemove', (e) => {
    x = e.clientX; y = e.clientY;
    if (!queued) { queued = true; requestAnimationFrame(paint); }
  }, { passive: true });
})();
