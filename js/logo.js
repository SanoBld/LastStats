// The animated logo of the home page: the three loops made for the app's logo (equaliser, bounce, orbit),
// drawn live as four SVG pills, so they take the accent colour and weigh nothing.
// One loop plays, the logo rests, the next one follows. A tap or the pointer plays the next one at once.
(function () {
  'use strict';
  const logo = document.querySelector('.logo-live');
  if (!logo) return;
  const pills = [...logo.querySelectorAll('rect')];
  if (pills.length !== 4 || matchMedia('(prefers-reduced-motion: reduce)').matches) return;

  const TAU = Math.PI * 2, BEAT = 5 / 3, REST = 3200;
  const LOOPS = [['bounce', 2.4], ['equaliser', 2.4], ['orbit', 3.2]];
  const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
  const lerp = (a, b, k) => a + (b - a) * k;
  const seg = (t, a, b) => clamp((t - a) / (b - a));
  const out = (x) => 1 - Math.pow(1 - clamp(x), 3);
  const inOut = (x) => { x = clamp(x); return x < .5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2; };
  const ring = (t, f, d) => (t <= 0 ? 0 : Math.exp(-d * t) * Math.sin(TAU * f * t));

  // the logo at rest, around its centre: three bars and the dot
  const rest = () => [
    { x: -33.8, y: -16.7, w: 25.3, h: 54.4 }, { x: -.3, y: -16.9, w: 24.6, h: 100.9 },
    { x: 33.3, y: -16.6, w: 25.3, h: 41.8 }, { x: 0, y: 54.2, w: 25.2, h: 25.2 },
  ].map((p) => Object.assign(p, { sx: 1, sy: 1 }));

  const draw = {
    equaliser(p, t, T) {
      const k = Math.pow(Math.sin(Math.PI * t / T), .5), a = Math.sin(TAU * t * BEAT), b = Math.sin(TAU * t * 2 * BEAT);
      [.55 * a + .25 * b, -.34 * a - .14 * b, -.37 * a + .45 * b].forEach((e, i) => { p[i].h = Math.max(p[i].w, p[i].h * (1 + e * k)); });
      p[3].sx = p[3].sy = 1 + .16 * Math.abs(a) * k;
    },
    // the dot crouches, jumps into the tall bar, the bars react, it falls back
    bounce(p, t) {
      const dot = p[3], w = dot.w, gap = dot.y - dot.h / 2 - (p[1].y + p[1].h / 2), hit = .42, down = .8;
      let y = 0, sx = 1, sy = 1;
      if (t < .26) { const k = Math.sin(Math.PI * .5 * out(t / .26)); sy = 1 - .26 * k; sx = 1 + .2 * k; y = w * .13 * k; }
      else if (t < hit) { const k = (t - .26) / (hit - .26); sy = lerp(.74, 1.16, out(k)); sx = lerp(1.2, .9, out(k)); y = lerp(w * .13, w * .02 - gap, k); }
      else if (t < down) { const k = (t - hit) / (down - hit), q = Math.min(1, k / .25); y = lerp(w * .02 - gap, 0, k * k); sy = lerp(.8, 1.1, q); sx = lerp(1.14, .94, q); }
      else { const u = t - down, b = Math.cos(TAU * 2.6 * u) * Math.exp(-5.2 * u); sy = 1 - .26 * b; sx = 1 + .2 * b; y = w * .13 * b; }
      Object.assign(dot, { y: dot.y + y, sx, sy });
      const u = t - hit, end = 1 - inOut(seg(t, 1.9, 2.35));
      const a = ring(u, 2.5, 4.2) * end, b = ring(u - .07, 2.3, 3.4) * end, c = ring(u - .12, 2.6, 3.4) * end;
      p[1].y -= 14 * a; p[1].h *= 1 - .2 * a; p[1].w *= 1 + .1 * a;
      p[0].y -= 16 * b; p[0].h *= 1 + .42 * b; p[2].y -= 16 * c; p[2].h *= 1 + .5 * c;
    },
    // the bars shrink to dots, turn like a loader, then grow back
    orbit(p, t) {
      const k = inOut(seg(t, .35, .95)) - inOut(seg(t, 2, 2.55)), turn = TAU * 2 * inOut(seg(t, .35, 2.55));
      [Math.PI, -Math.PI / 2, 0, Math.PI / 2].forEach((an, i) => {
        p[i].x = lerp(p[i].x, Math.cos(an + turn) * 36, k); p[i].y = lerp(p[i].y, Math.sin(an + turn) * 36, k);
        p[i].h = lerp(p[i].h, p[i].w, clamp(k * 1.15));
      });
      const u = t - 2.45, end = 1 - inOut(seg(t, 2.95, 3.2));
      for (let i = 0; i < 3; i++) p[i].h *= 1 + .22 * ring(u - i * .05, 2.4, 5) * end;
    },
  };

  function paint(p) {
    p.forEach((q, i) => {
      const w = q.w * q.sx, h = q.h * q.sy, el = pills[i];
      el.setAttribute('x', (q.x - w / 2).toFixed(2)); el.setAttribute('y', (q.y - h / 2).toFixed(2));
      el.setAttribute('width', w.toFixed(2)); el.setAttribute('height', h.toFixed(2)); el.setAttribute('rx', (Math.min(w, h) / 2).toFixed(2));
    });
  }

  let next = 0, frame = 0, timer = 0, visible = true;
  function play() {
    if (frame) return;
    clearTimeout(timer);
    const [name, T] = LOOPS[next++ % LOOPS.length];
    let t0 = 0;
    frame = requestAnimationFrame(function step(now) {
      t0 = t0 || now;
      const t = (now - t0) / 1000, p = rest();
      if (t < T) draw[name](p, t, T);
      paint(p);
      frame = t < T ? requestAnimationFrame(step) : 0;
      if (!frame) wait(REST);
    });
  }
  function wait(ms) {
    clearTimeout(timer);
    timer = setTimeout(() => { if (visible && !document.hidden) play(); else wait(REST); }, ms);
  }
  logo.addEventListener('click', play);
  logo.addEventListener('pointerenter', play);
  if ('IntersectionObserver' in window) new IntersectionObserver((es) => { visible = es[0].isIntersecting; }).observe(logo);
  wait(1200);
})();
