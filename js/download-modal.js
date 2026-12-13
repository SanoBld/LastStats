// Download modal: OS -> architecture -> format. It fetches the latest GitHub
// release and jumps straight to the exact file the visitor picked. Reads the
// repo from the trigger button's data-repo attribute so it stays reusable.
//
// The file names below MUST match what .github/workflows/build-*.yml produce
// (and what the release notes / the in-app updater look for). The names of the
// releases made before the Kotlin rewrite (up to v4.5.2) stay as fallbacks.
// A choice whose file is not in the latest release is not offered.
(function () {
  const trigger = document.getElementById('download-trigger');
  if (!trigger) return;

  const repo = trigger.getAttribute('data-repo') || 'SanoBld/LastStats-App';
  const releasesUrl = `https://github.com/${repo}/releases`;

  // File formats: label is language-neutral, subKey is translated (i18n.js).
  const FORMATS = {
    exe:      { label: '.exe',                              subKey: 'dlFmtExe',      icon: 'window' },
    zip:      { label: '.zip',                              subKey: 'dlFmtZip',      icon: 'folder' },
    dmg:      { label: '.dmg',                              subKey: 'dlFmtDmg',      icon: 'laptop_mac' },
    deb:      { label: '.deb (Debian, Ubuntu, Mint)',       subKey: 'dlFmtDeb',      icon: 'archive' },
    rpm:      { label: '.rpm (Fedora, openSUSE, RHEL)',     subKey: 'dlFmtRpm',      icon: 'archive' },
    appimage: { label: '.AppImage',                         subKey: 'dlFmtAppImage', icon: 'apps' },
    script:   { label: 'install-linux.sh',                  subKey: 'dlFmtScript',   icon: 'terminal' },
    apk:      { label: '.apk',                              subKey: null,            icon: 'android' },
    ipa:      { label: '.ipa',                              subKey: 'dlFmtIpa',      icon: 'phone_iphone' },
  };

  // A file = { fmt, name, fallbacks? }. "fallbacks" are older file names, used
  // only when the latest release predates the current naming.
  const f = (fmt, name, fallbacks) => ({ fmt, name, fallbacks: fallbacks || [] });

  // Linux packages: same set for x64 and arm64.
  const linuxFiles = (arch) => {
    const sfx = arch === 'x64' ? '' : '-arm64';
    return [
      f('appimage', `LastStats${sfx}.AppImage`, [`LastStats-${arch === 'x64' ? 'x86_64' : 'aarch64'}.AppImage`, `LastStats-linux-${arch}.AppImage`]),
      f('deb', `laststats-linux${sfx}.deb`, [`LastStats-linux-${arch}.deb`]),
      f('rpm', `laststats-linux${sfx}.rpm`, [`LastStats-linux-${arch}.rpm`]),
      f('zip', `laststats-linux${sfx}.zip`),
      f('script', 'install-linux.sh'),
    ];
  };

  const macFiles = (suffix) => [
    f('dmg', suffix ? `LastStats-macos-${suffix}.dmg` : 'LastStats-macos.dmg', ['LastStats-macos.dmg']),
    f('zip', suffix ? `laststats-macos-${suffix}.zip` : 'laststats-macos.zip', ['laststats-macos.zip']),
  ];

  const PLATFORMS = [
    {
      id: 'windows', label: 'Windows',
      icon: '<svg width="18" height="18" viewBox="0 0 512 512"><path fill="#2f78d4" d="M96 96H416V247H265V96H247V247H96v18H247V416h18V265H416V416H96"/></svg>',
      archs: [
        { id: 'x64', label: '64 bits (x64)', subKey: 'dlArchPc',
          files: [f('exe', 'LastStats-Setup.exe', ['LastStats-Setup-x64.exe']), f('zip', 'laststats-windows.zip')] },
        { id: 'arm64', label: 'ARM64', subKey: 'dlArchWinArm',
          files: [f('exe', 'LastStats-Setup-arm64.exe'), f('zip', 'laststats-windows-arm64.zip')] },
      ],
    },
    {
      id: 'linux', label: 'Linux',
      icon: '<svg width="18" height="18" viewBox="0 0 512 512" fill="#333"><g transform="matrix(2 0 0 2 256 256)"><path d="M-32-25c-3 7-24 29-22 51 8 92 36 30 78 53 0 0 75-42 15-110-17-24-2-43-13-59s-30-17-44-2 6 37-14 67"/><path d="M42 21s9-18-8-31c16 17 6 32 6 32h-3C36-13 27 6 14-56 29-73 0-88 0-60h-9c1-24-20-12-8 5-1 37-23 52-23 78-7-18 6-32 6-32s-18 15-7 37 31 17 17 27c22 15 56 5 55-27 1-8 22-5 24-3s-3-4-13-4m-56-78c-7-2-5-11-2-11s8 7 2 11m19 1c-5-7-1-14 4-13s5 13-4 13" fill="#eee"/><g fill="#fc2" stroke="#333" stroke-width="1"><path d="M-41 31l21 30c11 7 5 35-25 21-17-5-31-4-33-13s4-10 3-14c-4-22 14-11 19-22s5-16 15-2M71 45c-4-6 0-17-14-16-6 12-23 24-24 0-10 0-3 24-7 35-9 27 17 29 28 16l26-18c2-3 5-6-9-17m-92-92c-3-6 11-14 16-14s12 4 19 6 4 9 2 10S3-35-5-35s-10-8-16-12"/><path d="M-21-48c8 6 17 11 35-3"/></g><path d="M-10-54c-2 0 1-2 2-1m7 1c1-1-1-2-3-1"/></g></svg>',
      archs: [
        { id: 'x64', label: '64 bits (x64)', subKey: 'dlArchPc', files: linuxFiles('x64') },
        { id: 'arm64', label: 'ARM64', subKey: 'dlArchLinuxArm', files: linuxFiles('arm64') },
      ],
    },
    {
      id: 'android', label: 'Android',
      icon: '<svg width="18" height="18" viewBox="0 0 512 512"><path d="M433 320a184 184 0 011 8H74a181 181 0 011-10 180 180 0 0118-54 180 180 0 0113-21 182 182 0 0120-23 182 182 0 0132-26l-11-19-18-32a17 17 0 01-2-13 16 16 0 018-10 16 16 0 017-2 17 17 0 0116 8 10000 10000 0 008 13l11 18 11 19 1 2 6-2a180 180 0 0158-10h2c22 0 44 4 64 11l2 1 1-2 11-19 11-18 8-13a17 17 0 0110-8 17 17 0 016 0 17 17 0 017 2 16 16 0 016 6 17 17 0 012 14l-1 3a9000 9000 0 01-8 13l-11 18-11 19a181 181 0 0132 25 181 181 0 0120 23 182 182 0 0113 21 180 180 0 0118 54v2Z" fill="#34a853"/><path d="M350 276c7-5 8-16 2-25s-17-12-24-7-8 16-2 25 17 12 24 7m-163-7c6-9 5-20-2-25s-18-1-24 7c-6 9-5 20 2 25s18 1 24-7" fill="#202124"/></svg>',
      // APKs are built per-ABI (processor architecture) to keep file size
      // down, so the choice matters. "universal" bundles every ABI.
      archsNoteKey: 'dlAndroidNote',
      archs: [
        { id: 'arm64', label: 'ARM64 (arm64-v8a)', subKey: 'dlArchArm64',
          files: [f('apk', 'app-arm64-v8a-release.apk')] },
        { id: 'armv7', label: 'ARM32 (armeabi-v7a)', subKey: 'dlArchArmv7',
          files: [f('apk', 'app-armeabi-v7a-release.apk')] },
        { id: 'x86_64', label: 'x86_64', subKey: 'dlArchX86',
          files: [f('apk', 'app-x86_64-release.apk')] },
        { id: 'universal', label: 'Universelle / Universal', subKey: 'dlArchUniversal',
          files: [f('apk', 'app-universal-release.apk')] },
      ],
    },
    {
      id: 'macos', label: 'macOS',
      icon: '<svg width="18" height="18" viewBox="0 0 512 512" fill="currentColor"><path d="M183 245c33 0 53 24 53 64s-21 64-53 64-52-25-52-64 20-64 52-64ZM339 395c62 2 86-66 36-89-21-9-50-8-64-22-33-34 58-61 65-12h23c-4-76-151-54-113 20 6 11 20 20 39 24 121 25-2 102-25 30H276c2 30 27 47 63 49ZM271 190a18 18 0 0012-9v9h10V153c0-22-33-22-41-8a14 14 0 00-2 7h10c3-11 23-10 22 2v4l-14 1c-30 1-26 38 3 31ZM183 395c48 0 77-34 77-86s-30-85-77-85-76 32-76 85 29 86 76 86ZM160 190h10V157l2-5c5.085-8.23 17.553-6.36 20 3v35h11V157c0-16 22-16 22-1v34h11V153c0-21-28-22-35-7-4-14-26-13-31-1v-9H160Zm146-38c-12 41 41 53 47 20H343c-5 18-28 9-28-6 0-27 25-26 28-11h10c-4-26-40-24-47-3Zm-24 18c-5 30-52-4 0-4v4Z"/></svg>',
      archs: [
        { id: 'arm64', label: 'Apple Silicon (M1+)', subKey: 'dlArchAppleSilicon', files: macFiles('arm64') },
        { id: 'x64', label: 'Intel', subKey: 'dlArchIntel', files: macFiles('x64') },
        { id: 'universal', label: 'Universelle / Universal', subKey: 'dlArchMacUniversal', files: macFiles('') },
      ],
    },
    {
      id: 'ios', label: 'iOS',
      icon: '<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701"/></svg>',
      archs: null,
      noteKey: 'dlIosNote',            // shown once the download starts
      files: [f('ipa', 'LastStats.ipa', ['LastStats-ios.ipa'])],
    },
  ];

  // Icons the site's Material Symbols subset lacks, drawn from the official Material paths.
  const SVG = {
    back: '<svg viewBox="0 0 24 24" width="24" height="24" aria-hidden="true"><path fill="currentColor" d="M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z"/></svg>',
    close: '<svg viewBox="0 0 24 24" width="24" height="24" aria-hidden="true"><path fill="currentColor" d="M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/></svg>',
    next: '<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path fill="currentColor" d="M10 6 8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z"/></svg>',
    chip: '<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path fill="currentColor" d="M15 9H9v6h6V9zm-2 4h-2v-2h2v2zm8-2V9h-2V7c0-1.1-.9-2-2-2h-2V3h-2v2h-2V3H9v2H7c-1.1 0-2 .9-2 2v2H3v2h2v2H3v2h2v2c0 1.1.9 2 2 2h2v2h2v-2h2v2h2v-2h2c1.1 0 2-.9 2-2v-2h2v-2h-2v-2h2zm-4 6H7V7h10v10z"/></svg>',
  };
  const ms = (name) => `<span class="ms" aria-hidden="true">${name}</span>`;
  const reduced = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  let modal = null;
  let latestRelease = null;
  let fetchPromise = null;
  let goBack = null;          // what the back button does on this step (null on the first one)
  let lastFocus = null;

  function fetchLatestRelease() {
    if (fetchPromise) return fetchPromise;
    // shared loader: static copy first, GitHub API only as a fallback
    fetchPromise = (window.ghData ? ghData.get() : Promise.reject(new Error('no loader')))
      .then((d) => {
        const rel = d.releases.find((r) => !r.prerelease && !r.draft);
        if (!rel) throw new Error('no release');
        latestRelease = rel;
        return rel;
      });
    fetchPromise.catch(() => { fetchPromise = null; }); // a later try can succeed
    return fetchPromise;
  }

  function t(key, fallback) {
    const v = window.i18n && i18n.t(key);
    return v && v !== key ? v : fallback;
  }
  // The back texts used to start with an arrow: the button now draws its own
  const plain = (s) => String(s).replace(/^\s*[←<]\s*/, '');

  // exact (case-insensitive) file name lookup, trying the fallbacks in order
  function findAsset(assets, file) {
    for (const name of [file.name, ...file.fallbacks]) {
      const hit = assets.find((a) => a.name.toLowerCase() === name.toLowerCase());
      if (hit) return hit;
    }
    return null;
  }

  // Is this file in the latest release? Unknown while the release is loading: then it is offered.
  const has = (file) => !latestRelease || !!findAsset(latestRelease.assets || [], file);
  const filesOf = (platform, arch) => (arch ? arch.files : platform.files).filter(has);
  const archsOf = (platform) => platform.archs.filter((a) => a.files.some(has));

  // ---------- the file recommended for the visitor's device ----------
  // The system and the processor come from the browser (User-Agent Client Hints when there are,
  // the user agent and the graphics chip otherwise). The format is the one that suits most people:
  // the installer on Windows and macOS, the AppImage on Linux (it runs on every distribution).
  const REC_FMT = { windows: 'exe', macos: 'dmg', linux: 'appimage', android: 'apk', ios: 'ipa' };
  function macArchFromGpu() {
    try {
      const gl = document.createElement('canvas').getContext('webgl');
      const ext = gl && gl.getExtension('WEBGL_debug_renderer_info');
      const r = ext ? String(gl.getParameter(ext.UNMASKED_RENDERER_WEBGL)) : '';
      if (/Intel|AMD|Radeon|NVIDIA/i.test(r)) return 'x64';
    } catch (e) {}
    return 'arm64'; // every Mac sold since 2020
  }
  let devicePromise = null;
  function detectDevice() {
    if (devicePromise) return devicePromise;
    devicePromise = (async () => {
      const ua = navigator.userAgent || '';
      const uad = navigator.userAgentData;
      const plat = (uad && uad.platform) || navigator.platform || '';
      let os = null;
      if (/iPhone|iPad|iPod/.test(ua) || (/Mac/.test(plat) && navigator.maxTouchPoints > 1)) os = 'ios';
      else if (/Android/i.test(ua)) os = 'android';
      else if (/Win/i.test(plat) || /Windows/.test(ua)) os = 'windows';
      else if (/Mac/i.test(plat) || /Mac OS X/.test(ua)) os = 'macos';
      else if (/Linux|X11/i.test(plat + ' ' + ua)) os = 'linux';
      if (!os) return null;
      let cpu = '', bits = '';
      try {
        if (uad && uad.getHighEntropyValues) {
          const h = await uad.getHighEntropyValues(['architecture', 'bitness']);
          cpu = h.architecture || ''; bits = h.bitness || '';
        }
      } catch (e) {}
      let arch = null;
      if (os === 'windows') arch = cpu === 'arm' ? 'arm64' : 'x64';
      else if (os === 'linux') arch = cpu === 'arm' || /aarch64|arm64/i.test(ua) ? 'arm64' : 'x64';
      else if (os === 'macos') arch = cpu === 'x86' ? 'x64' : cpu === 'arm' ? 'arm64' : macArchFromGpu();
      else if (os === 'android') arch = /x86_64|x86/i.test(ua) ? 'x86_64' : bits === '32' || /armv7|armv8l/i.test(ua) ? 'armv7' : 'arm64';
      return { os, arch };
    })().catch(() => null);
    return devicePromise;
  }
  // { platform, arch, file } for this device, or null (unknown device, or no such file)
  function recommendation(dev) {
    if (!dev) return null;
    const platform = PLATFORMS.find((p) => p.id === dev.os);
    if (!platform) return null;
    const arch = platform.archs ? platform.archs.find((a) => a.id === dev.arch) : null;
    if (platform.archs && !arch) return null;
    const files = filesOf(platform, arch);
    const file = files.find((x) => x.fmt === REC_FMT[dev.os]) || files[0];
    return file ? { platform, arch, file } : null;
  }
  let rec = null; // the current recommendation, to mark it in the lists
  const recBadge = () => `<span class="dl-rec-badge">${t('dlRecommended', 'Recommandé')}</span>`;

  // Material 3 dialog: a basic dialog on large screens, a bottom sheet on phones.
  function buildModal() {
    const box = document.createElement('div');
    box.className = 'dl-modal';
    box.id = 'dl-modal';
    box.setAttribute('aria-hidden', 'true');
    box.innerHTML = `
      <div class="dl-modal-box" role="dialog" aria-modal="true" aria-labelledby="dl-modal-title">
        <div class="dl-grab" aria-hidden="true"><span></span></div>
        <div class="dl-head">
          <button type="button" class="dl-icon-btn dl-head-back md-ripple" id="dl-modal-back" tabindex="-1">${SVG.back}</button>
          <button type="button" class="dl-icon-btn dl-modal-close md-ripple" id="dl-modal-close">${SVG.close}</button>
        </div>
        <div class="dl-viewport"><div id="dl-modal-content"></div></div>
      </div>`;
    document.body.appendChild(box);
    box.querySelector('#dl-modal-close').addEventListener('click', closeModal);
    box.querySelector('#dl-modal-back').addEventListener('click', () => { if (goBack) goBack(); });
    box.addEventListener('click', (e) => { if (e.target === box) closeModal(); });
    document.addEventListener('keydown', (e) => {
      if (!box.classList.contains('is-open')) return;
      if (e.key === 'Escape') closeModal();
      if (e.key === 'Tab') trapFocus(e);
    });
    dragToClose(box.querySelector('.dl-modal-box'));
    return box;
  }

  // Keyboard focus stays inside the dialog while it is open
  function trapFocus(e) {
    const items = [...modal.querySelectorAll('button:not([disabled])')].filter((b) => b.offsetParent && b.tabIndex !== -1);
    if (!items.length) return;
    const first = items[0], last = items[items.length - 1];
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
  }

  // Bottom sheet: pull it down by its top to close it
  function dragToClose(sheet) {
    let y0 = null, dy = 0;
    const zone = (e) => e.target.closest('.dl-grab, .dl-head') && !e.target.closest('button');
    sheet.addEventListener('pointerdown', (e) => {
      if (!window.matchMedia('(max-width: 600px)').matches || !zone(e)) return;
      y0 = e.clientY; dy = 0;
      sheet.setPointerCapture(e.pointerId);
      sheet.classList.add('is-dragging');
    });
    sheet.addEventListener('pointermove', (e) => {
      if (y0 === null) return;
      dy = Math.max(0, e.clientY - y0);
      sheet.style.transform = `translateY(${dy}px)`;
    });
    const end = () => {
      if (y0 === null) return;
      y0 = null;
      sheet.classList.remove('is-dragging');
      sheet.style.transform = '';
      if (dy > Math.min(140, sheet.offsetHeight * 0.3)) closeModal();
    };
    sheet.addEventListener('pointerup', end);
    sheet.addEventListener('pointercancel', end);
  }

  function openModal() {
    if (!modal) modal = buildModal();
    lastFocus = document.activeElement;
    renderPlatformStep();
    // force a reflow so the CSS transition also runs on the very first open
    void modal.offsetWidth;
    modal.classList.add('is-open');
    modal.removeAttribute('aria-hidden');
    document.documentElement.classList.add('dl-lock');
    setTimeout(() => { const b = modal.querySelector('.dl-option'); if (b) b.focus({ preventScroll: true }); }, 60);
    fetchLatestRelease().catch(() => {}); // warm the cache while the user picks
  }

  function closeModal() {
    if (!modal || !modal.classList.contains('is-open')) return;
    modal.classList.remove('is-open');
    modal.setAttribute('aria-hidden', 'true');
    document.documentElement.classList.remove('dl-lock');
    if (lastFocus && lastFocus.focus) lastFocus.focus({ preventScroll: true });
  }

  // The back button grows in from step 2, and says where it goes
  function setBack(fn, label) {
    goBack = fn;
    const b = modal.querySelector('#dl-modal-back');
    b.classList.toggle('is-shown', !!fn);
    b.tabIndex = fn ? 0 : -1;
    b.setAttribute('aria-hidden', fn ? 'false' : 'true');
    const text = plain(label || t('dlBack', 'Retour'));
    b.setAttribute('aria-label', text);
    b.title = text;
  }

  // Material shared axis: forward slides left, back slides right, and the dialog
  // grows or shrinks to the new step instead of jumping.
  function go(renderFn, dir) {
    const vp = modal.querySelector('.dl-viewport');
    const content = modal.querySelector('#dl-modal-content');
    if (reduced()) { renderFn(); return; }
    const from = vp.offsetHeight;
    vp.style.height = from + 'px';
    content.className = dir < 0 ? 'is-out-back' : 'is-out';
    setTimeout(() => {
      renderFn();
      content.className = dir < 0 ? 'is-in-back' : 'is-in';
      const to = content.offsetHeight;
      vp.style.height = to + 'px';
      const done = () => { vp.style.height = ''; };
      if (from === to) done(); else vp.addEventListener('transitionend', done, { once: true });
      setTimeout(() => { content.className = ''; const b = content.querySelector('.dl-option'); if (b) b.focus({ preventScroll: true }); }, 320);
    }, 110);
  }

  function hero(iconHtml, title, sub) {
    return `<div class="dl-hero">${iconHtml}</div>
      <h3 class="dl-modal-title" id="dl-modal-title">${title}</h3>
      ${sub ? `<p class="dl-modal-sub">${sub}</p>` : ''}`;
  }

  // One list item: leading icon, one or two lines, a chevron
  function optionButton(lead, label, sub, onClick) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'dl-option md-ripple';
    btn.innerHTML = `<span class="dl-lead">${lead}</span>
      <span class="dl-option-text"><strong>${label}</strong>${sub ? `<small>${sub}</small>` : ''}</span>
      <span class="dl-trail">${SVG.next}</span>`;
    btn.addEventListener('click', onClick);
    return btn;
  }

  // Step 1: operating system
  function renderPlatformStep() {
    const content = modal.querySelector('#dl-modal-content');
    content.innerHTML = hero(ms('download'), t('dlTitle', 'Télécharger LastStats'), t('dlChooseOs', "Choisissez votre système d'exploitation."))
      + '<div id="dl-rec-slot"></div>'
      + '<div class="dl-options" id="dl-platform-list"></div>';
    const list = content.querySelector('#dl-platform-list');
    // The file for this device, on top; the full choice stays below it
    const slot = content.querySelector('#dl-rec-slot');
    Promise.all([detectDevice(), fetchLatestRelease().catch(() => null)]).then(([dev]) => {
      rec = recommendation(dev);
      if (!rec || !slot.isConnected) return;
      const fmt = FORMATS[rec.file.fmt];
      const what = [rec.platform.label, rec.arch && rec.arch.label, fmt.label].filter(Boolean).join(', ');
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'dl-rec md-ripple';
      btn.innerHTML = `<span class="dl-lead">${rec.platform.icon}</span>
        <span class="dl-option-text"><small>${t('dlRecFor', 'Recommandé pour cet appareil')}</small><strong>${what}</strong></span>
        <span class="dl-trail">${ms('download')}</span>`;
      const r = rec;
      btn.addEventListener('click', () => go(() => resolveDownload(r.platform, r.arch, r.file, true), 1));
      slot.appendChild(btn);
      const other = document.createElement('p');
      other.className = 'dl-section';
      other.textContent = t('dlOtherOs', 'Autres systèmes et fichiers');
      slot.appendChild(other);
    });
    PLATFORMS.forEach((platform) => {
      list.appendChild(optionButton(platform.icon, platform.label, '', () => {
        if (platform.archs) go(() => renderArchStep(platform), 1);
        else go(() => chooseFile(platform, null), 1);
      }));
    });
    setBack(null);
  }

  // Step 2: processor architecture
  function renderArchStep(platform) {
    const content = modal.querySelector('#dl-modal-content');
    const note = platform.archsNoteKey ? t(platform.archsNoteKey, '') : '';
    content.innerHTML = hero(platform.icon, platform.label, t('dlChooseArch', 'Quel type de processeur ?'))
      + '<div class="dl-options" id="dl-arch-list"></div>'
      + (note ? `<p class="dl-note">${note}</p>` : '');
    const list = content.querySelector('#dl-arch-list');
    archsOf(platform).forEach((arch) => {
      const sub = arch.subKey ? t(arch.subKey, '') : '';
      const mark = rec && rec.platform === platform && rec.arch === arch ? ' ' + recBadge() : '';
      list.appendChild(optionButton(SVG.chip, arch.label + mark, sub, () => go(() => chooseFile(platform, arch), 1)));
    });
    setBack(() => go(renderPlatformStep, -1), t('dlBackOs', 'Changer de système'));
  }

  // Only one file for this choice -> download it; several -> ask the format.
  function chooseFile(platform, arch) {
    const files = filesOf(platform, arch);
    if (files.length === 1) resolveDownload(platform, arch, files[0]);
    else renderFormatStep(platform, arch, files);
  }

  // Step 3: file format (installer, portable, .deb, .rpm, ...)
  function renderFormatStep(platform, arch, files) {
    const content = modal.querySelector('#dl-modal-content');
    content.innerHTML = hero(platform.icon, arch ? `${platform.label} <span class="dl-tag">${arch.label}</span>` : platform.label, t('dlChooseFormat', 'Quel format ?'))
      + '<div class="dl-options" id="dl-format-list"></div>';
    const list = content.querySelector('#dl-format-list');
    // the recommended format first, with its badge
    const recFile = files.find((x) => x.fmt === REC_FMT[platform.id]);
    const sorted = recFile ? [recFile, ...files.filter((x) => x !== recFile)] : files;
    sorted.forEach((file) => {
      const fmt = FORMATS[file.fmt];
      const sub = fmt.subKey ? t(fmt.subKey, '') : '';
      list.appendChild(optionButton(ms(fmt.icon), fmt.label + (file === recFile ? ' ' + recBadge() : ''), sub, () => go(() => resolveDownload(platform, arch, file), 1)));
    });
    setBack(() => go(() => (arch ? renderArchStep(platform) : renderPlatformStep()), -1));
  }

  // Last step: looking for the file, then its name and version, or what went wrong
  function renderStatus(state, title, lines, back) {
    const content = modal.querySelector('#dl-modal-content');
    const icon = state === 'busy' ? '<span class="dl-spinner" aria-hidden="true"></span>' : ms(state === 'error' ? 'error' : 'download_done');
    content.innerHTML = `<div class="dl-hero${state === 'error' ? ' is-error' : ''}">${icon}</div>
      <h3 class="dl-modal-title" id="dl-modal-title">${title}</h3>
      <div class="dl-status${state === 'error' ? ' is-error' : ''}" role="status">${lines}</div>`;
    setBack(back, t('dlBackRetry', 'Retour'));
  }

  function resolveDownload(platform, arch, file, fromRec) {
    // Back goes to the step just before: the format list, the processor list or the systems
    // (straight back to the systems when the file came from the recommendation)
    const files = filesOf(platform, arch);
    const back = () => go(() => (fromRec ? renderPlatformStep() : files.length > 1 ? renderFormatStep(platform, arch, files) : arch ? renderArchStep(platform) : renderPlatformStep()), -1);
    renderStatus('busy', t('dlDownloadTitle', 'Téléchargement'), `<p>${t('dlSearching', 'Recherche de la dernière version…')}</p>`, back);
    fetchLatestRelease()
      .then((release) => {
        const asset = findAsset(release.assets || [], file);
        if (!asset) {
          renderStatus('error', t('dlDownloadTitle', 'Téléchargement'), `<p>${t('dlNoAsset', 'Aucun fichier correspondant trouvé pour cette plateforme. Ouverture de la page des releases…')}</p>`, back);
          setTimeout(() => window.open(releasesUrl, '_blank', 'noopener'), 1200);
          return;
        }
        const note = platform.noteKey ? t(platform.noteKey, '') : '';
        renderStatus('done', t('dlDownloadTitle', 'Téléchargement'),
          `<p class="dl-file">${asset.name}</p>${release.tag_name ? `<span class="dl-tag">${release.tag_name}</span>` : ''}${note ? `<p class="dl-note">${note}</p>` : ''}`, back);
        window.location.href = asset.browser_download_url;
        // keep the dialog open when there is an instruction to read (iOS)
        if (!note) setTimeout(closeModal, 1400);
      })
      .catch(() => {
        renderStatus('error', t('dlDownloadTitle', 'Téléchargement'), `<p>${t('dlFetchError', 'Impossible de récupérer la dernière version. Ouverture de la page des releases…')}</p>`, back);
        setTimeout(() => window.open(releasesUrl, '_blank', 'noopener'), 1200);
      });
  }

  trigger.addEventListener('click', openModal);

  // if the language changes while the modal is open, just refresh the
  // current step's text instead of tracking exactly which step we're on
  if (window.i18n) {
    i18n.onChange(() => {
      if (modal && modal.classList.contains('is-open')) renderPlatformStep();
    });
  }
})();
