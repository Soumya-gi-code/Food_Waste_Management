/* AnnaDaan - front-end for the Food Donation Platform.
   Plain JavaScript: every action is a call to the Spring Boot REST API (fetch + JSON, session cookie for login). */
(() => {
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];

  const state = { user: null, tab: 'stats', available: [], myPending: new Set() };

  // ---------------------------------------------------------------- helpers
  async function api(path, { method = 'GET', body } = {}) {
    const res = await fetch(path, { method, headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined });
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
      let msg = (data && data.message) || res.statusText;
      if (data && data.fieldErrors) msg += ': ' + Object.values(data.fieldErrors).join(', ');
      const err = new Error(msg); err.status = res.status; throw err;
    }
    return data;
  }
  let toastTimer;
  function toast(msg, type = '', ms = 4200) {
    const t = $('#toast'); t.textContent = msg; t.className = 'toast ' + type; t.hidden = false;
    clearTimeout(toastTimer); toastTimer = setTimeout(() => (t.hidden = true), ms);
  }
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const formData = form => Object.fromEntries(new FormData(form).entries());
  const guard = fn => async (...a) => { try { await fn(...a); } catch (e) { toast(e.message, 'error'); } };
  const fmt = iso => iso ? new Date(iso).toLocaleString([], { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }) : '-';
  const pill = s => `<span class="pill ${s}">${s}</span>`;
  const minsLeft = iso => Math.round((new Date(iso) - Date.now()) / 60000);
  function timeLeft(iso) {
    const m = minsLeft(iso);
    if (m <= 0) return 'expired';
    return m < 60 ? `${m} min left` : `${Math.floor(m / 60)} h ${m % 60} min left`;
  }
  function urgency(iso) {
    const m = minsLeft(iso);
    if (m <= 0) return '<span class="badge urgent">Expired</span>';
    if (m <= 60) return `<span class="badge urgent">&#9888; ${timeLeft(iso)} - hurry</span>`;
    if (m <= 180) return `<span class="badge soon">&#9201; ${timeLeft(iso)}</span>`;
    return `<span class="badge ok">${timeLeft(iso)}</span>`;
  }

  // ---------------------------------------------------------------- tabs & session
  function showTab(name) {
    state.tab = name;
    $$('.tab').forEach(b => b.classList.toggle('active', b.dataset.tab === name));
    $$('.tabpane').forEach(p => (p.hidden = p.id !== 'tab-' + name));
    refreshTab();
  }
  $$('.tab').forEach(btn => btn.addEventListener('click', () => showTab(btn.dataset.tab)));

  function refreshTab() {
    if (state.tab === 'stats') loadStats().catch(() => {});
    if (state.tab === 'donor' && state.user?.role === 'DONOR') loadMyDonations().catch(() => {});
    if (state.tab === 'ngo' && state.user?.role === 'NGO') loadNgo().catch(() => {});
  }

  function setUser(user) {
    state.user = user;
    const u = user;
    $('#whoami').innerHTML = u
      ? `<span class="role">${u.role}</span> <strong>${esc(u.name)}</strong> <button id="logout" class="btn small">Log out</button>` : '';
    if (u) $('#logout').onclick = guard(async () => { await api('/api/auth/logout', { method: 'POST' }); setUser(null); toast('Logged out', 'ok'); });
    for (const [role, prefix] of [['DONOR', 'donor'], ['NGO', 'ngo']]) {
      $(`#${prefix}-auth`).hidden = !!u;
      $(`#${prefix}-panel`).hidden = !(u && u.role === role);
      let note = $(`#${prefix}-wrong`);
      if (u && u.role !== role) {
        if (!note) {
          note = document.createElement('div'); note.id = prefix + '-wrong'; note.className = 'card empty';
          $(`#tab-${prefix}`).prepend(note);
        }
        note.innerHTML = `You are logged in as <b>${u.role}</b>. Log out first to use the ${role === 'DONOR' ? 'donor' : 'NGO'} area.`;
      } else if (note) note.remove();
    }
    refreshTab();
    connectEvents();            // new identity -> reopen the live connection so personal notifications reach the right person
  }

  async function login(role, email, password) {
    const user = await api('/api/auth/login', { method: 'POST', body: { role, email, password } });
    toast('Welcome, ' + user.name, 'ok');
    setUser(user);
  }
  for (const [role, prefix, path] of [['DONOR', 'donor', '/api/donors'], ['NGO', 'ngo', '/api/ngos']]) {
    $(`#${prefix}-login`).addEventListener('submit', guard(async e => {
      e.preventDefault(); const f = formData(e.target); await login(role, f.email, f.password); e.target.reset();
    }));
    $(`#${prefix}-register`).addEventListener('submit', guard(async e => {
      e.preventDefault(); const f = formData(e.target);
      await api(path, { method: 'POST', body: f });
      await login(role, f.email, f.password); e.target.reset();
    }));
  }

  // ---------------------------------------------------------------- impact tab
  function countUp(el, to) {
    const from = Number(el.dataset.v || 0); el.dataset.v = to; const t0 = performance.now();
    const step = t => { const k = Math.min(1, (t - t0) / 700); el.textContent = Math.round(from + (to - from) * (1 - Math.pow(1 - k, 3))); if (k < 1) requestAnimationFrame(step); };
    requestAnimationFrame(step);
    setTimeout(() => { el.textContent = to; }, 900);          // hidden tabs pause animations: always end on the real number
  }
  async function loadStats() {
    const filter = $('#status-filter').value;
    const [s, board, list] = await Promise.all([
      api('/api/donations/statistics'), api('/api/donations/leaderboard'),
      api('/api/donations' + (filter ? '?status=' + filter : ''))]);

    countUp($('#hero-num'), s.collectedQuantity);
    $('#hero-sub').textContent = `${s.collectedDonations} donations delivered, ${s.availableDonations + s.requestedDonations} still waiting for an NGO`;
    $('#hs-donors').textContent = s.totalDonors; $('#hs-ngos').textContent = s.totalNgos; $('#hs-total').textContent = s.totalDonations;

    const tile = (n, l, c) => `<div class="tile" style="--c:${c}"><div class="n">${n}</div><div class="l">${l}</div></div>`;
    $('#stat-tiles').innerHTML = tile(s.totalQuantity, 'servings offered in total', '#1f7a4d') + tile(s.availableDonations, 'available now', '#2e9d65') +
      tile(s.requestedDonations, 'waiting for donor reply', '#e8a200') + tile(s.acceptedDonations, 'accepted, pickup pending', '#2b6cb0') +
      tile(s.collectedDonations, 'collected', '#6b4bc4') + tile(s.expiredUnclaimedDonations, 'expired unclaimed', '#d64545');

    const parts = [['Available', s.availableDonations, '#2e9d65'], ['Requested', s.requestedDonations, '#e8a200'],
      ['Accepted', s.acceptedDonations, '#2b6cb0'], ['Collected', s.collectedDonations, '#6b4bc4']];
    const total = Math.max(1, parts.reduce((a, p) => a + p[1], 0));
    $('#status-bar').innerHTML = parts.map(p => `<div title="${p[0]}: ${p[1]}" style="width:${p[1] * 100 / total}%;background:${p[2]}"></div>`).join('');
    $('#status-legend').innerHTML = parts.map(p => `<span><i style="background:${p[2]}"></i>${p[0]} <b>${p[1]}</b></span>`).join('');

    const rank = (arr, unit) => arr.length ? arr.map(e => `<li><span class="nm">${esc(e.name)}</span><b>${e.servings} ${unit}</b></li>`).join('')
      : '<li class="empty-li">Nothing collected yet - be the first!</li>';
    $('#top-donors').innerHTML = rank(board.topDonors, 'servings'); $('#top-ngos').innerHTML = rank(board.topNgos, 'servings');

    $('#all-donations').innerHTML = list.length ? `<table><thead><tr><th>#</th><th>Food</th><th>Servings</th><th>Donor</th><th>Pickup</th><th>Expires</th><th>Status</th><th>Collected by</th></tr></thead><tbody>` +
      list.map(d => `<tr><td>${d.id}</td><td>${esc(d.foodType)}</td><td>${d.quantity}</td><td>${esc(d.donorName)}</td><td>${esc(d.pickupLocation)}</td><td>${fmt(d.expiryTime)}</td><td>${pill(d.status)}</td><td>${esc(d.acceptedNgoName || '-')}</td></tr>`).join('') + '</tbody></table>'
      : '<div class="empty">No donations yet.</div>';
  }
  $('#refresh-stats').onclick = guard(loadStats);
  $('#status-filter').onchange = guard(loadStats);
  setInterval(() => { if (state.tab === 'stats' && !document.hidden) loadStats().catch(() => {}); }, 60000);   // safety net, real-time does the work

  // ---------------------------------------------------------------- donor tab
  function defaultExpiry() {
    const d = new Date(Date.now() + 4 * 3600 * 1000); d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
    return d.toISOString().slice(0, 16);
  }
  $('#donation-form [name=expiryTime]').value = defaultExpiry();
  $('#donation-form').addEventListener('submit', guard(async e => {
    e.preventDefault();
    const f = formData(e.target); f.quantity = Number(f.quantity);
    const d = await api('/api/donations', { method: 'POST', body: f });
    toast(`Donation #${d.id} posted - NGOs can see it now`, 'ok');
    e.target.reset(); $('#donation-form [name=expiryTime]').value = defaultExpiry(); loadMyDonations();
  }));

  const STEPS = ['Posted', 'Requested', 'Accepted', 'Collected'];
  const STEP_IDX = { AVAILABLE: 0, REQUESTED: 1, ACCEPTED: 2, COLLECTED: 4 };
  function tracker(status) {
    const idx = STEP_IDX[status];
    return '<div class="track">' + STEPS.map((s, i) => {
      const cls = i < idx ? 'done' : i === idx ? 'now' : '';
      return `<div class="node ${cls}"><div class="dot">${i < idx ? '&#10003;' : i + 1}</div>${s}</div>` + (i < STEPS.length - 1 ? `<div class="bar2 ${i < idx - 0 && i + 1 <= idx ? 'done' : ''}"></div>` : '');
    }).join('') + '</div>';
  }

  async function loadMyDonations() {
    const list = await api(`/api/donors/${state.user.id}/donations`);
    const box = $('#my-donations');
    if (!list.length) { box.innerHTML = '<div class="card empty">You have not posted any food yet. Use the form above - it takes 20 seconds.</div>'; return; }
    const reqs = await Promise.all(list.map(d => d.status === 'AVAILABLE' ? [] : api(`/api/donations/${d.id}/requests`)));
    box.innerHTML = list.map((d, i) => `<div class="dcard">
        <div class="dhead">
          <div><h3>#${d.id} &middot; ${esc(d.foodType)} ${pill(d.status)}</h3>
            <div class="dmeta">&#128205; ${esc(d.pickupLocation)} &middot; expires ${fmt(d.expiryTime)} ${d.status === 'COLLECTED' ? '' : urgency(d.expiryTime)}</div>
            ${d.description ? `<div class="dmeta">${esc(d.description)}</div>` : ''}</div>
          <div class="qty">${d.quantity} <small>servings</small></div>
        </div>
        ${tracker(d.status)}
        ${donorActions(d, reqs[i])}
      </div>`).join('');
    $$('button[data-act]', box).forEach(b => b.onclick = guard(() => donorAct(b.dataset)));
  }

  function donorActions(d, requests) {
    if (d.status === 'AVAILABLE') return '<div class="hint">Waiting for an NGO to ask for it.</div>';
    const rows = requests.map(r => `<div class="sub"><div><strong>${esc(r.ngoName)}</strong> ${pill(r.status)}
        <br><span class="hint">${esc(r.message || '')}${r.ngoPhone ? ' &middot; &#128222; ' + esc(r.ngoPhone) : ''}</span></div>
        ${r.status === 'PENDING' && d.status === 'REQUESTED' ? `<div class="actions">
          <button class="btn small primary" data-act="accept" data-id="${r.id}">Accept</button>
          <button class="btn small danger" data-act="reject" data-id="${r.id}">Reject</button></div>` : ''}</div>`).join('');
    const collect = d.status === 'ACCEPTED'
      ? `<div class="sub"><span>Has <strong>${esc(d.acceptedNgoName)}</strong> picked up the food?</span><button class="btn small primary" data-act="collect" data-id="${d.id}">Mark collected</button></div>` : '';
    return rows + collect;
  }
  async function donorAct({ act, id }) {
    if (act === 'accept') await api(`/api/requests/${id}/accept`, { method: 'PUT' });
    if (act === 'reject') await api(`/api/requests/${id}/reject`, { method: 'PUT' });
    if (act === 'collect') await api(`/api/donations/${id}/status`, { method: 'PUT', body: { status: 'COLLECTED' } });
    toast({ accept: 'Request accepted - other NGOs were rejected', reject: 'Request rejected', collect: 'Marked as collected - thank you!' }[act], 'ok');
    loadMyDonations();
  }
  $('#refresh-mine').onclick = guard(loadMyDonations);

  // ---------------------------------------------------------------- NGO tab
  async function loadNgo() {
    const [list, mine] = await Promise.all([api('/api/donations/available'), api(`/api/ngos/${state.user.id}/requests`)]);
    state.available = list;
    state.myPending = new Set(mine.filter(r => r.status === 'PENDING').map(r => r.donationId));
    renderAvailable();
    $('#my-requests').innerHTML = mine.length ? `<table><thead><tr><th>Food</th><th>Servings</th><th>Donor</th><th>Pickup</th><th>Requested</th><th>Status</th><th>Donor contact</th></tr></thead><tbody>` +
      mine.map(r => `<tr><td>${esc(r.foodType)}</td><td>${r.quantity}</td><td>${esc(r.donorName)}</td><td>${esc(r.pickupLocation)}</td><td>${fmt(r.requestedAt)}</td><td>${pill(r.status)}</td><td>${r.donorPhone ? '&#128222; ' + esc(r.donorPhone) : '<span class="hint">shared after acceptance</span>'}</td></tr>`).join('') + '</tbody></table>'
      : '<div class="empty">You have not requested any food yet.</div>';
  }

  function renderAvailable() {
    const q = $('#food-search').value.trim().toLowerCase();
    const list = state.available.filter(d => !q || [d.foodType, d.description, d.pickupLocation, d.donorName].join(' ').toLowerCase().includes(q));
    const box = $('#available');
    if (!list.length) { box.innerHTML = `<div class="empty">${state.available.length ? 'Nothing matches your search.' : 'No food is available right now. Check back soon.'}</div>`; return; }
    box.innerHTML = '<div class="foodcards">' + list.map(d => {
      const asked = state.myPending.has(d.id);
      return `<div class="food ${minsLeft(d.expiryTime) <= 60 ? 'urgent' : ''}">
        <div class="row between"><h3>${esc(d.foodType)}</h3>${pill(d.status)}</div>
        <div class="qty">${d.quantity} <small>servings</small></div>
        <div class="grow">${esc(d.description || '')}</div>
        <div class="meta">&#128205; ${esc(d.pickupLocation)}<br>&#127970; ${esc(d.donorName)}<br>&#9200; ${fmt(d.expiryTime)}</div>
        <div>${urgency(d.expiryTime)}</div>
        <button class="btn ${asked ? '' : 'primary'}" data-request="${d.id}" ${asked ? 'disabled' : ''}>${asked ? 'Requested - waiting for donor' : 'Request collection'}</button></div>`;
    }).join('') + '</div>';
    $$('button[data-request]', box).forEach(b => b.onclick = guard(async () => {
      const message = prompt('Optional message to the donor (e.g. when you can arrive):', 'We can pick up within 30 minutes.');
      if (message === null) return;
      await api(`/api/donations/${b.dataset.request}/request`, { method: 'POST', body: { message } });
      toast('Request sent. The donor will accept or reject it.', 'ok'); loadNgo();
    }));
  }
  $('#food-search').addEventListener('input', renderAvailable);
  $('#refresh-available').onclick = guard(loadNgo);


  // ---------------------------------------------------------------- real time
  // The server pushes small messages to every open page:
  //   "change"   -> something changed somewhere, reload what I am looking at
  //   "notify"   -> a message meant for me (e.g. "Roti Bank requested your Veg Biryani")
  //   "presence" -> how many people are online
  // Normally they arrive over one long-lived Server-Sent Events connection (/api/events).
  // Some proxies / tunnels buffer such streams, so if nothing arrives within 4 seconds the page
  // quietly switches to asking /api/events/poll every 2 seconds - same messages, same behaviour.
  let source = null, refreshTimer = null, helloTimer = null, pollTimer = null, pollSeq = -1, wasDown = false;
  const clientId = Math.random().toString(36).slice(2);

  function setLive(ok, text) { $('#live').classList.toggle('off', !ok); $('#live-text').textContent = text; }

  function handleEvent(name, data) {
    if (name === 'presence') setLive(true, `Live \u00b7 ${data.online} online`);
    if (name === 'change') {
      const el = $('#live'); el.classList.add('pulse'); setTimeout(() => el.classList.remove('pulse'), 900);
      clearTimeout(refreshTimer);                                                    // many events at once -> one refresh
      refreshTimer = setTimeout(() => { refreshTab(); flashContent(); }, 250);
    }
    if (name === 'notify') toast('\uD83D\uDD14 ' + data.message, 'live-note', 7000);
  }

  function connectEvents() {
    if (source) source.close();
    clearTimeout(helloTimer); clearInterval(pollTimer); pollSeq = -1;
    source = new EventSource('/api/events');
    helloTimer = setTimeout(startPolling, 4000);                                     // no "hello" -> a proxy is buffering the stream
    source.addEventListener('hello', () => { clearTimeout(helloTimer); setLive(true, 'Live'); if (wasDown) { wasDown = false; refreshTab(); } });
    source.onerror = () => { wasDown = true; setLive(false, 'Reconnecting...'); };
    for (const name of ['presence', 'change', 'notify']) source.addEventListener(name, e => handleEvent(name, JSON.parse(e.data)));
  }

  function startPolling() {
    if (source) { source.close(); source = null; }
    clearInterval(pollTimer);
    pollTimer = setInterval(poll, 2000); poll();
  }
  async function poll() {
    try {
      const r = await api(`/api/events/poll?after=${pollSeq}&cid=${clientId}`);
      const first = pollSeq < 0; pollSeq = r.latest;
      setLive(true, `Live \u00b7 ${r.online} online`);
      if (wasDown) { wasDown = false; refreshTab(); }
      if (!first) r.events.forEach(ev => handleEvent(ev.name, ev.data));
    } catch (e) { wasDown = true; setLive(false, 'Reconnecting...'); }
  }
  function flashContent() {
    const box = { stats: '#all-donations', donor: '#my-donations', ngo: '#available' }[state.tab];
    if (!box) return;
    const el = $(box); el.classList.remove('flash'); void el.offsetWidth; el.classList.add('flash');
  }

  // ---------------------------------------------------------------- start
  api('/api/auth/me').then(setUser).catch(() => setUser(null));
  showTab('stats');
})();
