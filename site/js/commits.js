// Pushes page: list of commits (grouped by day) with a ZIP download for each one.
// Data: data/commits.json (made by the deploy-site workflow, no rate limit).
// If it is missing, we ask the GitHub API once (first page only).
(function () {
  const tag = document.currentScript;
  const repo = (tag && encodeURI(tag.getAttribute('data-repo') || '')) || 'SanoBld/LastStats-App';
  const STEP = 30;

  const listEl = document.getElementById('cm-list');
  const latestEl = document.getElementById('cm-latest');
  const statusEl = document.getElementById('cm-status');
  const moreEl = document.getElementById('cm-more');
  const searchEl = document.getElementById('cm-search');
  const filterBtns = document.querySelectorAll('#cm-filter .rel-filter-btn');

  searchEl.placeholder = (window.i18n && i18n.t('releases.search')) || 'Rechercher…';
  // translation of commit messages: on by default, into the site language
  let trOn = true;
  try { trOn = localStorage.getItem('cmTr') !== '0'; } catch (e) {}
  const trBtn = document.createElement('button');
  trBtn.type = 'button';
  trBtn.className = 'rel-filter-btn cm-tr-btn md-ripple';
  searchEl.parentNode.insertBefore(trBtn, searchEl);
  function paintTrBtn() {
    trBtn.classList.toggle('is-active', trOn);
    trBtn.setAttribute('aria-pressed', trOn ? 'true' : 'false');
    const lbl = t(trOn ? 'commits.show_original' : 'commits.translate');
    trBtn.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12.87 15.07l-2.54-2.51.03-.03c1.74-1.94 2.98-4.17 3.71-6.53H17V4h-7V2H8v2H1v1.99h11.17C11.5 7.92 10.44 9.75 9 11.35 8.07 10.32 7.3 9.19 6.69 8h-2c.73 1.63 1.73 3.17 2.98 4.56l-5.09 5.02L4 19l5-5 3.11 3.11.76-2.04zM18.5 10h-2L12 22h2l1.12-3h4.75L21 22h2l-4.5-12zm-2.62 7l1.62-4.33L19.12 17h-3.24z"/></svg>';
    trBtn.title = lbl;
    trBtn.setAttribute('aria-label', lbl);
  }
  function applyTr() {
    const to = lang();
    document.querySelectorAll('#cm-list .cm-txt, #cm-latest .cm-txt').forEach((el) => {
      const orig = el.getAttribute('data-orig');
      if (!trOn || !window.i18n) { el.textContent = orig; return; }
      i18n.translate(orig, to).then((out) => {
        if (trOn && lang() === to) el.textContent = out;
      });
    });
  }
  trBtn.addEventListener('click', () => {
    trOn = !trOn;
    try { localStorage.setItem('cmTr', trOn ? '1' : '0'); } catch (e) {}
    if (window.i18n && i18n.setDynTr) i18n.setDynTr(trOn);
    paintTrBtn(); applyTr();
  });
  let commits = [];
  let filter = 'all';
  let query = '';
  let shown = STEP;

  // default texts, used when i18n/*.js is old or cached and has no "commits.*" key
  const DEF = {
    fr: { view: 'Voir', zip: 'ZIP', zip_title: 'Télécharger le code de ce push (ZIP)', translate: 'Traduire', show_original: 'Voir l\'original', copy: 'Copier le hash', copied: 'Copié', latest: 'Dernier push', empty: 'Aucun push trouvé.', error: 'Impossible de charger les pushs.', push_one: 'push', push_many: 'pushs' },
    en: { view: 'View', zip: 'ZIP', zip_title: 'Download the code of this push (ZIP)', translate: 'Translate', show_original: 'Show original', copy: 'Copy hash', copied: 'Copied', latest: 'Latest push', empty: 'No push found.', error: 'Could not load pushes.', push_one: 'push', push_many: 'pushes' },
  };
  const t = (k) => {
    const v = window.i18n ? i18n.t(k) : k;
    if (v !== k) return v;
    const d = DEF[lang()] || DEF.fr;
    return d[k.replace('commits.', '')] || v;
  };
  const lang = () => (window.i18n ? i18n.lang : 'fr');
  const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const zipUrl = (sha) => `https://github.com/${repo}/archive/${sha}.zip`;

  const ICON_ZIP = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m7 10 5 5 5-5"/><path d="M12 15V3"/></svg>';

  // last good answer is kept in this browser, used if the static copy and the API both fail
  const CKEY = 'commits:' + repo;
  const saveC = (d) => { try { localStorage.setItem(CKEY, JSON.stringify({ updated: d.updated, commits: d.commits })); } catch (e) { /* full */ } return d; };
  const cachedC = () => { try { const d = JSON.parse(localStorage.getItem(CKEY)); return d && Array.isArray(d.commits) && d.commits.length ? d : null; } catch (e) { return null; } };

  function load() {
    return fetch('data/commits.json', { cache: 'no-cache' })
      .then((r) => (r.ok ? r.json() : null))
      .catch(() => null)
      .then((d) => {
        if (d && Array.isArray(d.commits) && d.commits.length) return saveC(d);
        return fetch(`https://api.github.com/repos/${repo}/commits?per_page=100`)
          .then((r) => { if (!r.ok) throw new Error('api ' + r.status); return r.json(); })
          .then((arr) => ({
            commits: arr.map((c) => ({
              sha: c.sha, message: c.commit.message, date: c.commit.author.date,
              author: (c.author && c.author.login) || c.commit.author.name,
              avatar: c.author && c.author.avatar_url, url: c.html_url, tags: [],
            })),
          }))
          .then(saveC)
          .catch((err) => { const c = cachedC(); if (c) return c; throw err; });
      });
  }

  const kind = (c) => (/^\s*feat/i.test(c.message) ? 'feat' : /^\s*fix/i.test(c.message) ? 'fix' : 'other');

  function visible() {
    const q = query.trim().toLowerCase();
    return commits.filter((c) => {
      if (filter === 'tag' && !(c.tags && c.tags.length)) return false;
      if ((filter === 'feat' || filter === 'fix') && kind(c) !== filter) return false;
      return !q || (c.message + ' ' + c.sha + ' ' + c.author + ' ' + (c.tags || []).join(' ')).toLowerCase().includes(q);
    });
  }

  function row(c, withDate) {
    const lines = (c.message || '').split('\n');
    const d = new Date(c.date);
    const time = withDate
      ? d.toLocaleString(lang(), { dateStyle: 'medium', timeStyle: 'short' })
      : d.toLocaleTimeString(lang(), { hour: '2-digit', minute: '2-digit' });
    const tags = (c.tags || []).map((n) => `<span class="rel-badge">${esc(n)}</span>`).join(' ');
    const el = document.createElement('div');
    el.className = 'cm-row';
    el.innerHTML = `
      <div class="cm-main">
        <p class="cm-msg"><span class="cm-txt" data-orig="${esc(lines[0])}">${esc(lines[0])}</span> ${tags}</p>
        <p class="cm-meta">
          <button type="button" class="cm-sha md-ripple" title="${esc(t('commits.copy'))}">${esc(c.sha.slice(0, 7))}</button>
          <span>${c.avatar ? `<img class="cm-avatar" src="${esc(c.avatar)}&s=36" alt="" loading="lazy"> ` : ''}${esc(c.author)}</span>
          <span>${esc(time)}</span>
        </p>
      </div>
      <div class="cm-actions">
        <a class="cm-btn md-ripple" href="${esc(c.url)}" target="_blank" rel="noopener">${esc(t('commits.view'))}</a>
        <a class="cm-btn is-zip md-ripple" href="${zipUrl(c.sha)}" title="${esc(t('commits.zip_title'))}">${ICON_ZIP}<span>${esc(t('commits.zip'))}</span></a>
      </div>`;
    const sha = el.querySelector('.cm-sha');
    sha.addEventListener('click', () => {
      if (navigator.clipboard) navigator.clipboard.writeText(c.sha).catch(() => {});
      const old = sha.textContent;
      sha.textContent = t('commits.copied');
      setTimeout(() => { sha.textContent = old; }, 1200);
    });
    return el;
  }

  function renderLatest() {
    latestEl.innerHTML = '';
    if (!commits.length) return;
    const c = commits[0];
    const card = document.createElement('article');
    card.className = 'rel-card is-latest cm-latest';
    card.innerHTML = `<div class="rel-head"><span class="rel-badge">${esc(t('commits.latest'))}</span></div>`;
    card.appendChild(row(c, true));
    latestEl.appendChild(card);
    applyTr();
  }

  function render() {
    const items = visible();
    listEl.innerHTML = '';
    statusEl.hidden = items.length > 0;
    if (!items.length) { statusEl.textContent = t('commits.empty'); statusEl.classList.remove('is-error'); }

    const slice = items.slice(0, shown);
    let day = '';
    let rows = null;
    let count = null;
    let n = 0;
    slice.forEach((c) => {
      const key = c.date.slice(0, 10);
      if (key !== day) {
        if (count) count.textContent = `${n} ${t(n > 1 ? 'commits.push_many' : 'commits.push_one')}`;
        day = key; n = 0;
        const card = document.createElement('article');
        card.className = 'rel-card';
        const title = new Date(c.date).toLocaleDateString(lang(), { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' });
        card.innerHTML = `<h2 class="cm-day-title">${esc(title)}</h2><p class="cm-day-count"></p><div class="cm-rows"></div>`;
        count = card.querySelector('.cm-day-count');
        rows = card.querySelector('.cm-rows');
        listEl.appendChild(card);
      }
      rows.appendChild(row(c, false));
      n++;
    });
    if (count) count.textContent = `${n} ${t(n > 1 ? 'commits.push_many' : 'commits.push_one')}`;
    moreEl.hidden = items.length <= shown;
    applyTr();
  }

  filterBtns.forEach((b) => b.addEventListener('click', () => {
    filterBtns.forEach((x) => x.classList.toggle('is-active', x === b));
    filter = b.getAttribute('data-filter'); shown = STEP; render();
  }));
  searchEl.addEventListener('input', () => { query = searchEl.value; shown = STEP; render(); });
  moreEl.addEventListener('click', () => { shown += STEP; render(); });

  paintTrBtn();
  load().then((d) => {
    commits = d.commits;
    renderLatest();
    render();
  }).catch(() => {
    statusEl.textContent = t('commits.error');
    statusEl.classList.add('is-error');
  });

  if (window.i18n) i18n.onChange(() => { paintTrBtn(); searchEl.placeholder = t('releases.search'); if (commits.length) { renderLatest(); render(); } });
})();
