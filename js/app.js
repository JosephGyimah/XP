/* Expense tracker app. Sections: helpers, config, state, data wiring, views, sheet, events, boot. */
{
  /* ---------- helpers ---------- */
  const $ = s => document.querySelector(s);
  const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const pad = n => String(n).padStart(2, '0');
  const ymd = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
  const today = () => ymd(new Date());
  const ymOf = s => s.slice(0, 7);
  const parseDay = s => { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d); };
  const shiftYM = (ym, n) => { const [y, m] = ym.split('-').map(Number); const d = new Date(y, m - 1 + n, 1); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}`; };
  const daysIn = ym => { const [y, m] = ym.split('-').map(Number); return new Date(y, m, 0).getDate(); };
  const monthName = (ym, o = { month: 'long', year: 'numeric' }) => { const [y, m] = ym.split('-').map(Number); return new Date(y, m - 1, 1).toLocaleDateString(undefined, o); };
  const dayLabel = (s, o = { weekday: 'short', day: 'numeric', month: 'short' }) => parseDay(s).toLocaleDateString(undefined, o);
  const newId = p => p + Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
  const isDay = s => typeof s === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(s);
  const round2 = n => Math.round(n * 100) / 100;

  /* ---------- config ---------- */
  const CURRENCIES = [
    ['GHS', 'GH₵', 'Ghana cedi'], ['NGN', '₦', 'Nigerian naira'], ['XOF', 'CFA', 'West African CFA franc'],
    ['KES', 'KSh', 'Kenyan shilling'], ['ZAR', 'R', 'South African rand'], ['USD', '$', 'US dollar'],
    ['EUR', '€', 'Euro'], ['GBP', '£', 'British pound'], ['CAD', 'CA$', 'Canadian dollar'], ['INR', '₹', 'Indian rupee']
  ];
  const PALETTE = ['#ff4f00', '#2f6fed', '#0a9b6c', '#c2388f', '#d99a00', '#7a4fe0', '#00a3b8', '#e0533d', '#6b8a1f', '#8a5a3c', '#5a6578', '#e07cb0'];
  const DEFAULT_CATS = [
    ['food', 'Food', 'expense'], ['transport', 'Transport', 'expense'], ['data', 'Data & airtime', 'expense'],
    ['rent', 'Rent & bills', 'expense'], ['school', 'School', 'expense'], ['shopping', 'Shopping', 'expense'],
    ['health', 'Health', 'expense'], ['fun', 'Fun & games', 'expense'], ['other', 'Other', 'expense'],
    ['allowance', 'Allowance', 'income'], ['work', 'Work & gigs', 'income'], ['gifts', 'Gifts', 'income'], ['otherin', 'Other income', 'income']
  ].map(([id, name, kind], i) => ({ id, name, kind, color: PALETTE[i % PALETTE.length] }));
  const VIEWS = ['overview', 'activity', 'reports', 'budgets', 'settings'];
  const defaults = () => ({ currency: 'GHS', cats: DEFAULT_CATS.map(c => ({ ...c })), v: 1, dial: { home: false, budgets: false }, cards: { home: false, budgets: false } });

  /* ---------- state ---------- */
  const S = {
    settings: defaults(), budgets: {}, tx: [], ym: ymOf(today()), route: 'overview', near: false,
    f: { q: '', type: 'all' }, find: false, allBuds: false, recent: [], ready: { s: false, b: false, m: false },
    store: null, local: null, readOnly: false
  };

  const cur = () => CURRENCIES.find(c => c[0] === S.settings.currency) || CURRENCIES[0];
  const money = (n, digits = 2) => cur()[1] + ' ' + Math.abs(n).toLocaleString(undefined, { minimumFractionDigits: digits, maximumFractionDigits: digits });
  const whole = n => money(n, 0);
  const signed = n => (n < 0 ? '−' : '') + money(n);
  const catById = id => S.settings.cats.find(c => c.id === id) || { id, name: 'Uncategorised', kind: 'expense', color: '#8a8f97' };
  const catsOf = kind => S.settings.cats.filter(c => c.kind === kind);

  const pages = o => ({ home: !!(o && o.home), budgets: !!(o && o.budgets) });
  const normSettings = s => {
    if (!s || typeof s !== 'object') return defaults();
    const cats = Array.isArray(s.cats)
      ? s.cats.filter(c => c && typeof c.id === 'string' && /^[\w-]{1,40}$/.test(c.id) && typeof c.name === 'string').map(c => ({
          id: c.id, name: c.name.slice(0, 30), kind: c.kind === 'income' ? 'income' : 'expense',
          color: typeof c.color === 'string' && /^#[0-9a-f]{6}$/i.test(c.color) ? c.color : '#8a8f97'
        }))
      : defaults().cats;
    const b = s.balance, ok = b && typeof b.amount === 'number' && isFinite(b.amount) && isDay(b.day);
    return {
      currency: CURRENCIES.some(c => c[0] === s.currency) ? s.currency : 'GHS', cats: cats.length ? cats : defaults().cats, v: 1,
      // How Home and Budgets look: the budget as a dial, the categories as cards.
      dial: pages(s.dial), cards: pages(s.cards),
      ...(ok ? { balance: { amount: round2(b.amount), day: b.day, at: Number(b.at) || 0 } } : {})
    };
  };
  const normTx = t => {
    if (!t || typeof t !== 'object') return null;
    const amount = Number(t.amount);
    if (!isFinite(amount) || amount <= 0 || !isDay(t.date)) return null;
    return {
      id: String(t.id), type: t.type === 'income' ? 'income' : 'expense', amount: round2(amount),
      cat: typeof t.cat === 'string' ? t.cat : 'other', date: t.date, month: ymOf(t.date),
      note: typeof t.note === 'string' ? t.note.slice(0, 80) : '', created: Number(t.created) || 0, updated: Number(t.updated) || 0
    };
  };

  /* ---------- notes and toasts ---------- */
  let noteKind = '';
  const note = (msg, kind = 'info') => { document.querySelectorAll('.note').forEach(n => { n.textContent = msg; n.hidden = !msg; }); noteKind = msg ? kind : ''; };
  let toastT;
  const toast = (msg, label, fn) => {
    clearTimeout(toastT);
    $('#toastMsg').textContent = msg;
    const b = $('#toastBtn');
    b.hidden = !label; b.textContent = label || ''; b.onclick = () => { $('#toast').hidden = true; fn && fn(); };
    $('#toast').hidden = false;
    toastT = setTimeout(() => { $('#toast').hidden = true; }, 6000);
  };
  const failed = e => {
    const code = e && e.code;
    if (code === 'invalid_argument') { S.readOnly = true; note('You can look at this tracker, but your changes can’t be saved here.', 'ro'); renderAll(); }
    else if (code === 'quota_exceeded') toast('Storage is full, so that change wasn’t saved.');
    else if (code === 'local_full') toast('This device’s storage is full, so that change wasn’t saved.');
    else toast('That change didn’t save. Check your connection and try again.');
  };
  const write = p => Promise.resolve(p).catch(failed);

  /* ---------- data wiring ---------- */
  let unsub = [], unsubMonth = null, loadTimer = null;
  const settled = meta => {
    if (!meta || meta.fromCache === false) { clearTimeout(loadTimer); if (noteKind === 'stale') note(''); }
  };
  const onIssue = e => {
    clearTimeout(loadTimer);
    if (noteKind !== 'ro') note('Your saved data can’t be reached right now. Try opening the app again later.', 'stale');
    console.warn('db', e && e.code);
  };
  const attach = store => {
    unsub.forEach(f => f()); unsubMonth && unsubMonth();
    R.unsub && R.unsub(); R.unsub = null; R.key = '';
    B.unsub && B.unsub(); Object.assign(B, { tx: [], ready: false, from: '', unsub: null });
    S.store = store; S.ready = { s: false, b: false, m: false };
    clearTimeout(loadTimer);
    if (store.kind === 'cloud') loadTimer = setTimeout(() => note('Your saved data hasn’t loaded yet, so what you see may be out of date.', 'stale'), 10000);
    unsub = [
      store.onSettings((s, meta) => { S.settings = normSettings(s); S.ready.s = true; settled(meta); renderAll(); }),
      store.onBudgets((b, meta) => { S.budgets = b || {}; S.ready.b = true; settled(meta); renderAll(); })
    ];
    subMonth();
  };
  const subMonth = () => {
    if (!S.store) { renderAll(); return; }
    syncRange();
    unsubMonth && unsubMonth();
    S.ready.m = false; S.tx = []; renderAll();
    const ym = S.ym;
    unsubMonth = S.store.onMonth(ym, (list, meta) => {
      if (ym !== S.ym) return;
      S.tx = list.map(normTx).filter(Boolean);
      if (S.tx.length) S.recent = S.tx.map(t => t.cat);
      S.ready.m = true; settled(meta); renderAll();
    });
  };

  /* ---------- derived numbers ---------- */
  const totals = () => {
    const n = daysIn(S.ym);
    const T = { spent: 0, income: 0, byCat: {}, byDay: new Array(n).fill(0), days: n };
    for (const t of S.tx) {
      if (t.type === 'expense') {
        T.spent += t.amount; T.byCat[t.cat] = (T.byCat[t.cat] || 0) + t.amount;
        T.byDay[Number(t.date.slice(8)) - 1] += t.amount;
      } else T.income += t.amount;
    }
    T.budget = catsOf('expense').reduce((a, c) => a + (S.budgets[c.id] || 0), 0);
    const nowYM = ymOf(today());
    T.elapsed = S.ym < nowYM ? n : S.ym > nowYM ? 0 : new Date().getDate();
    T.current = S.ym === nowYM;
    return T;
  };

  /* ---------- views ---------- */
  // One line per entry. The icon says which category it's in.
  const txRow = t => {
    const c = catById(t.cat);
    return `<button type="button" class="tx" data-id="${esc(t.id)}">${ET.tile(c)}<b>${esc(t.note || c.name)}</b>` +
      `<span class="tamt ${t.type}">${t.type === 'income' ? '+' : ''}${esc(money(t.amount))}</span></button>`;
  };
  const sortTx = list => [...list].sort((a, b) => b.date.localeCompare(a.date) || b.created - a.created);

  // The year only when it isn't this one.
  const monthTitle = ym => monthName(ym, ym.slice(0, 4) === today().slice(0, 4) ? { month: 'long' } : { month: 'long', year: 'numeric' });
  const dayTitle = d => d === today() ? 'Today' : d === ymd(new Date(Date.now() - 864e5)) ? 'Yesterday' : dayLabel(d);
  const bar = (part, full, color, over) => `<div class="cbar"><i style="width:${Math.min(100, (part / full) * 100)}%;background:${over ? 'var(--acc)' : color}"></i></div>`;

  // The dial, another way to see the budget on Home and Budgets: 21 bars in a half circle, filled as the money goes.
  const turned = deg => `transform-origin:100px 100px;transform:rotate(${deg}deg)`;
  const fade = (i, bars, over) => (over ? 1 : 1 - (.62 * i) / Math.max(bars - 1, 8));
  const leftText = (left, over) => { // short enough for the space inside the arc
    const v = Math.abs(left);
    return (v < 1e4 ? money(v) : v < 1e6 ? whole(v) : cur()[1] + ' ' + v.toLocaleString(undefined, { notation: 'compact', maximumFractionDigits: 1 })) + (over ? ' over' : ' left');
  };
  const drawDial = (box, spent, budget, ready) => {
    const D = ready ? ET.used(spent, budget) : ET.used(0, 0);
    if (!box.firstChild) {
      box.setAttribute('role', 'img');
      box.innerHTML = '<svg viewBox="0 0 200 106" aria-hidden="true"><path class="arc" d="M39 104V100a61 61 0 0 1 122 0V104"/>' +
        Array.from({ length: ET.DIAL }, (_, i) => `<path class="tick" style="${turned((i * 180) / (ET.DIAL - 1))};--i:${i}" d="M28 97.1a2.9 2.9 0 0 1 0 5.8L7 104.2a4.2 4.2 0 0 1 0-8.4z"/>`).join('') +
        '<path class="hand" d="M33.4 100l4.4-3.1v6.2z"/></svg><p><b></b><span></span></p>';
    }
    box.classList.toggle('full', D.over);
    box.querySelectorAll('.tick').forEach((t, i) => {
      t.classList.toggle('on', i < D.bars);
      t.style.opacity = i < D.bars ? fade(i, D.bars, D.over) : 1;
    });
    box.querySelector('.hand').style.transform = `rotate(${D.turn * 180}deg)`;
    const line = leftText(D.left, D.over);
    box.querySelector('b').textContent = ready ? D.text : '—'; box.querySelector('b').classList.toggle('wide', D.text.length > 4);
    box.querySelector('span').textContent = ready ? line : '\u00a0';
    box.setAttribute('aria-label', ready ? `${D.text} of the budget used, ${line}` : 'Loading');
  };
  // The same for one category, for the square cards: 11 bars in the category's colour. Grey until it has a budget.
  const MINI = 11;
  const miniDial = (c, spent, budget) => {
    const D = ET.used(spent, budget, MINI), known = S.settings.cats.some(x => x.id === c.id);
    return `<span class="dial mini${D.over ? ' full' : ''}" style="--c:${c.color}"><svg viewBox="0 0 200 108" aria-hidden="true">` +
      Array.from({ length: MINI }, (_, i) => `<path class="tick${i < D.bars ? ' on' : ''}" style="${turned((i * 180) / (MINI - 1))}${i < D.bars ? `;opacity:${fade(i, D.bars, D.over).toFixed(2)}` : ''}" d="M34 95a5 5 0 0 1 0 10L8 107a7 7 0 0 1 0-14z"/>`).join('') +
      `</svg><b class="${budget ? 'n' + D.text.length : 'none'}">${budget ? esc(D.text) : known ? 'Set' : '–'}</b></span>` +
      `<span class="name">${esc(c.name)}</span><small class="${D.over ? 'over' : ''}">${budget ? esc(Math.abs(D.left) < 1e6 ? whole(D.left) + (D.over ? ' over' : ' left') : leftText(D.left, D.over)) : spent ? esc(whole(spent)) + ' spent' : 'No budget'}</small>`;
  };
  // The small buttons show the view you'd switch to.
  const FLIP = { dial: [['dial', 'Show the dial'], ['bar', 'Show the amount']], cards: [['cards', 'Show as cards'], ['list', 'Show as a list']] };
  const flipBtn = (what, page, on) => {
    const b = $(`.flip[data-${what}=${page}]`), [icon, label] = FLIP[what][on ? 1 : 0];
    if (b.dataset.to === icon) return;
    b.dataset.to = icon; b.innerHTML = ET.icon(icon); b.setAttribute('aria-label', label);
  };

  // Home: how much is gone, how much is left, and the three biggest categories.
  const renderOverview = () => {
    const T = totals();
    const left = T.budget - T.spent;
    const dial = S.settings.dial.home && T.budget > 0;
    flipBtn('dial', 'home', dial); $('.flip[data-dial=home]').hidden = !T.budget;
    $('#ovSum').hidden = dial; $('#ovDial').hidden = !dial;
    $('#ovSpent').textContent = dial ? (S.ready.m ? money(T.spent) : '—') : '';
    if (dial) drawDial($('#ovDial'), T.spent, T.budget, S.ready.m);
    $('#spentBig').textContent = S.ready.m ? money(T.spent) : '—';
    $('#scale').hidden = !T.budget;
    const fill = $('#scale .fill');
    fill.style.width = T.budget ? Math.min(100, (T.spent / T.budget) * 100) + '%' : 0;
    fill.classList.toggle('over', left < 0);
    $('#left').hidden = !T.budget || !S.ready.m;
    $('#left').textContent = left >= 0 ? money(left) + ' left' : money(left) + ' over budget';
    $('#left').classList.toggle('over', left < 0);
    const top = Object.entries(T.byCat).sort((a, b) => b[1] - a[1]).slice(0, 3);
    $('#budHint').textContent = T.budget || top.length ? '' : 'Set one';
    const cards = S.settings.cards.home && top.length > 0;
    flipBtn('cards', 'home', cards); $('.flip[data-cards=home]').hidden = !top.length;
    $('#ovCats').classList.toggle('open', cards);
    $('#cats').className = cards ? 'cells three' : '';
    $('#cats').innerHTML = top.map(([id, s]) => {
      const c = catById(id), b = S.budgets[id] || 0, over = b > 0 && s > b;
      if (cards) return `<span class="cell glass">${miniDial(c, s, b)}</span>`;
      return `<div class="crow">${ET.tile(c)}<div><p class="ctop"><b>${esc(c.name)}</b><span class="${over ? 'over' : ''}">${esc(whole(s))}</span></p>${bar(s, b || top[0][1], c.color, over)}</div></div>`;
    }).join('');
  };

  const renderActivity = () => {
    $('#tools').hidden = !S.find;
    document.querySelectorAll('#typeSeg button').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.t === S.f.type)));
    const q = S.f.q.trim().toLowerCase();
    const list = sortTx(S.tx).filter(t => (S.f.type === 'all' || t.type === S.f.type) &&
      (!q || t.note.toLowerCase().includes(q) || catById(t.cat).name.toLowerCase().includes(q)));
    const groups = [];
    list.forEach(t => { const g = groups[groups.length - 1]; if (g && g.d === t.date) g.items.push(t); else groups.push({ d: t.date, items: [t] }); });
    $('#list').innerHTML = groups.length ? groups.map(g => {
      const out = g.items.reduce((a, t) => a + (t.type === 'expense' ? t.amount : 0), 0);
      return `<div class="glass box"><p class="dayHead"><span>${esc(dayTitle(g.d))}</span><span>${out && g.items.length > 1 ? esc(money(out)) : ''}</span></p>` + g.items.map(txRow).join('') + '</div>';
    }).join('') : (S.ready.m ? `<p class="empty">${S.tx.length ? 'Nothing matches.' : 'Nothing here yet. Tap + to add an entry.'}</p>` : '');
  };

  // Budgets: what is left in each category. Tap one to change its limit. Untouched categories wait behind "Show more".
  const renderBudgets = () => {
    const T = totals();
    const left = T.budget - T.spent;
    $('#budTop').hidden = !T.budget;
    const days = T.days - T.elapsed + 1;
    const dial = S.settings.dial.budgets;
    flipBtn('dial', 'budgets', dial);
    $('#budOf').innerHTML = dial ? `Budget<b>${esc(whole(T.budget))}</b>` : `${left >= 0 ? 'Left of' : 'Over'} ${esc(whole(T.budget))}${left < 0 ? ' by' : ''}`;
    $('#budBig').hidden = dial; $('#budBig').textContent = money(left); $('#budBig').classList.toggle('over', left < 0);
    $('#budDial').hidden = !dial;
    if (dial) drawDial($('#budDial'), T.spent, T.budget, S.ready.m);
    $('#budDay').hidden = !(T.current && left > 0);
    $('#budDay').textContent = `${money(left / days)} a day until the month ends`;
    const box = $('#budList');
    const cats = catsOf('expense');
    const used = cats.filter(c => S.budgets[c.id] || T.byCat[c.id]).sort((a, b) => (T.byCat[b.id] || 0) - (T.byCat[a.id] || 0));
    const rest = cats.filter(c => !used.includes(c));
    const shown = S.allBuds || !used.length ? used.concat(rest) : used;
    const cards = S.settings.cards.budgets;
    flipBtn('cards', 'budgets', cards);
    $('#budCats').classList.toggle('open', cards);
    box.className = cards ? 'cells' : '';
    box.innerHTML = shown.map(c => {
      const b = S.budgets[c.id] || 0, s = T.byCat[c.id] || 0, over = b > 0 && s > b;
      if (cards) return `<button type="button" class="cell glass" data-c="${esc(c.id)}"${S.readOnly ? ' disabled' : ''}>${miniDial(c, s, b)}</button>`;
      return `<button type="button" class="crow" data-c="${esc(c.id)}"${S.readOnly ? ' disabled' : ''}>${ET.tile(c)}<span><span class="ctop"><b>${esc(c.name)}</b>` +
        `<span class="${over ? 'over' : ''}">${b ? esc(whole(b - s)) + (over ? ' over' : ' left') : ''}<small${b ? ' class="of"' : ''}>${b ? `${over ? '' : ' of'} ${b.toLocaleString(undefined, { maximumFractionDigits: 0 })}` : s ? esc(whole(s)) + ' spent' : 'Set'}</small></span></span>${b ? bar(s, b, c.color, over) : ''}</span></button>`;
    }).join('');
    $('#budMore').hidden = shown.length === cats.length;
    $('#budMore').textContent = `Show ${rest.length} more`;
  };
  const renderSettings = () => {
    const curSel = $('#cur');
    if (!curSel.options.length) curSel.innerHTML = CURRENCIES.map(c => `<option value="${c[0]}">${esc(c[1])} ${esc(c[2])}</option>`).join('');
    curSel.value = S.settings.currency;
    curSel.disabled = S.readOnly;
    const box = $('#catEdit');
    const sig = S.settings.cats.map(c => c.id + c.color + c.kind).join('|');
    if (box.dataset.sig !== sig) {
      box.dataset.sig = sig;
      box.innerHTML = S.settings.cats.map(c => `<div class="crowEdit" data-c="${esc(c.id)}">` +
        `<button type="button" class="sw" aria-label="Change colour of ${esc(c.name)}"><i style="background:${c.color}"></i></button>` +
        `<input maxlength="30" aria-label="Category name" autocomplete="off"><small>${c.kind === 'income' ? 'In' : 'Out'}</small>` +
        `<button type="button" class="rm" aria-label="Remove ${esc(c.name)}">×</button></div>`).join('');
    }
    box.querySelectorAll('.crowEdit').forEach(row => {
      const inp = row.querySelector('input');
      if (inp !== document.activeElement) inp.value = catById(row.dataset.c).name;
      row.querySelectorAll('input,button').forEach(el => { el.disabled = S.readOnly; });
    });
    const where = S.store && S.store.kind === 'cloud'
      ? 'Your entries are saved to your Claude account, so they’re there on any device where you open this app.'
      : 'Your entries are saved in this browser only for now.';
    $('#storeInfo').textContent = where;
  };

  const TABS = ['overview', 'activity', 'budgets', 'reports'];
  // The title is the page's one choice: the month, or how many months.
  const renderNav = () => {
    const tab = TABS.includes(S.route), ranged = R.view === 'months', now = ymOf(today());
    $('#pages').classList.toggle('off', !tab); $('#p-settings').hidden = tab; $('.dock').hidden = !tab;
    $('#p-reports .month').hidden = ranged; $('#rPick').hidden = !ranged;
    $('#find').innerHTML = ET.icon(S.find ? 'close' : 'search');
    $('#find').setAttribute('aria-expanded', String(S.find)); $('#find').setAttribute('aria-label', S.find ? 'Close search' : 'Search');
    const months = [...new Set([...Array.from({ length: 24 }, (_, i) => shiftYM(now, -i)), S.ym])].sort().reverse(), sig = months.join();
    document.querySelectorAll('.month').forEach(box => {
      const sel = box.querySelector('select');
      if (sel.dataset.sig !== sig) { sel.dataset.sig = sig; sel.innerHTML = months.map(m => `<option value="${m}">${esc(monthTitle(m))}</option>`).join(''); }
      sel.value = S.ym; box.querySelector('span').textContent = monthTitle(S.ym);
    });
    $('#range').value = String(R.n);
    $('#rPick span').textContent = S.ym === now ? `Last ${R.n} months` : `${R.n} months to ${mShort(S.ym)}`;
    $('#fab').hidden = S.readOnly;
  };

  // The page you're on is drawn at once, its neighbours right after, so they're ready when you swipe.
  const DRAW = { overview: () => renderOverview(), activity: () => renderActivity(), budgets: () => renderBudgets(), reports: () => S.near && renderReports(), settings: () => renderSettings() };
  let late = 0;
  const drawRest = () => { clearTimeout(late); late = 0; TABS.forEach(v => { if (v !== S.route) DRAW[v](); }); };
  const renderAll = () => {
    renderNav();
    DRAW[S.route]();
    clearTimeout(late); late = setTimeout(drawRest, 60);
    if (!$('#sheet').hidden) renderChips();
  };


  /* ---------- reports: four charts, one at a time ---------- */
  const R = { view: 'months', n: 6, tx: [], ready: false, key: '', unsub: null, focus: null, cat: null, day: null, allCats: false, more: false };
  const rangeMonths = () => Array.from({ length: R.n }, (_, i) => shiftYM(S.ym, i - R.n + 1));
  // Subscribe only when Reports is open or next in line, and its range really changes.
  const syncRange = () => {
    if (!S.store || !S.near) return;
    const ms = rangeMonths();
    const key = S.store.kind + ms[0] + ms[ms.length - 1];
    if (key === R.key) return;
    R.unsub && R.unsub();
    R.key = key; R.ready = false; R.tx = []; R.focus = R.cat = R.day = null; R.allCats = false;
    R.unsub = S.store.onRange(ms[0], ms[ms.length - 1], (list, meta) => {
      if (R.key !== key) return;
      R.tx = list.map(normTx).filter(Boolean); R.ready = true; settled(meta);
      if (S.near) renderReports();
    });
  };
  // Account balance: what is left overall, whatever month or chart is showing. Needs every entry since it was set, or all of them.
  const B = { tx: [], ready: false, from: '', unsub: null };
  const syncBalance = () => {
    if (!S.store || !S.ready.s) return;
    const from = S.settings.balance ? ymOf(S.settings.balance.day) : '0000-00';
    if (B.unsub && from >= B.from) return; // already have those months
    B.unsub && B.unsub();
    B.from = from; B.ready = false;
    B.unsub = S.store.onRange(from, '9999-12', (list, meta) => {
      if (B.from !== from) return;
      B.tx = list.map(normTx).filter(Boolean); B.ready = true; settled(meta);
      if (S.near) renderBalance();
    });
  };
  const balanceNow = () => ET.balance(B.tx, S.settings.balance, today());
  const renderBalance = () => {
    syncBalance();
    const v = balanceNow();
    $('#balNow').textContent = B.ready ? signed(v) : '—';
    $('#balNow').classList.toggle('over', B.ready && v < 0);
    $('#balHint').hidden = !B.ready || !!S.settings.balance || S.readOnly;
    $('#rBal').disabled = !B.ready || S.readOnly;
  };
  const aggregate = ms => {
    const m = Object.fromEntries(ms.map(k => [k, { ym: k, spent: 0, income: 0, byCat: {} }]));
    for (const t of R.tx) {
      const a = m[t.month]; if (!a) continue;
      if (t.type === 'expense') { a.spent += t.amount; a.byCat[t.cat] = (a.byCat[t.cat] || 0) + t.amount; } else a.income += t.amount;
    }
    return ms.map(k => m[k]);
  };
  const mShort = ym => monthName(ym, { month: 'short' });
  const mLong = ym => monthName(ym, { month: 'long' });
  const pctTxt = (a, b) => Math.round(Math.abs((a - b) / b) * 100) + '%';

  const fig = (l, v, c = '', key = '') => `<p><span class="lbl">${key ? `<i class="key ${key}"></i>` : ''}${esc(l)}</span><b class="${c}">${esc(v)}</b></p>`;
  const vsText = (a, b, than) => b > 0 ? `${pctTxt(a, b)} ${a > b ? 'more' : 'less'} than ${than}` : '';

  // Every chart fills the same card: a line of text, one big figure, one line under it, the chart, and at most two small figures.
  const card = ({ label, big, line = '', tone = '', chart, pair = '' }) => {
    $('#rLbl').textContent = label;
    $('#rBig').textContent = R.ready ? big : '\u2014';
    $('#rBig').classList.toggle('long', big.length > 14);
    $('#rVs').textContent = R.ready && line ? line : '\u00a0';
    $('#rVs').className = 'vs ' + tone;
    $('#rChart').innerHTML = chart;
    $('#rPair').innerHTML = pair; $('#rPair').hidden = !pair;
  };

  const renderReports = () => {
    renderBalance();
    document.querySelectorAll('#rSeg button').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.v === R.view)));
    const months = R.view === 'months';
    $('#rMore').hidden = !months || !R.more; $('#rToggle').hidden = !months;
    if (months) return renderMonths();
    const none = R.ready && !R.tx.some(t => t.type === 'expense' && t.month === S.ym);
    if (none && !(R.view === 'pace' && ET.pace(R.tx, S.ym, today()).hasPrev)) {
      return card({ label: 'Spent in ' + monthTitle(S.ym), big: money(0), chart: '<p class="empty">Add money out and the chart fills in.</p>' });
    }
    ({ cats: renderCats, days: renderDays, pace: renderPace })[R.view]();
  };

  // Months: am I spending more or less than before? Tap a bar and the figures follow it.
  const renderMonths = () => {
    const ms = rangeMonths(), A = aggregate(ms);
    if (!ms.includes(R.focus)) R.focus = ms[ms.length - 1];
    const fi = ms.indexOf(R.focus), F = A[fi], P = fi > 0 ? A[fi - 1] : null, net = F.income - F.spent;
    const top = Math.max(1, ...A.map(a => a.spent)), cols = `grid-template-columns:repeat(${A.length},minmax(0,1fr))`;
    card({
      label: 'Spent in ' + monthTitle(F.ym), big: money(F.spent),
      line: P ? vsText(F.spent, P.spent, (F.ym === ymOf(today()) ? 'all of ' : '') + mShort(P.ym)) : '', tone: P && F.spent > P.spent ? 'over' : 'good',
      chart: `<div class="plot some" style="${cols}">` +
        A.map((a, i) => `<button type="button" class="mcol${i === fi ? ' sel' : ''}" data-i="${i}" aria-label="${esc(`${monthName(a.ym)}: spent ${money(a.spent)}`)}"><i style="height:${(a.spent / top) * 100}%"></i></button>`).join('') +
        `</div><div class="mlab" style="${cols}">` + A.map((a, i) => `<span class="${i === fi ? 'sel' : ''}">${A.length > 6 && i % 2 === 0 && i !== fi ? '' : esc(mShort(a.ym))}</span>`).join('') + '</div>',
      pair: fig('Money in', money(F.income)) + fig(net >= 0 ? 'Saved' : 'Overspent', money(net), net >= 0 ? 'good' : 'over')
    });
    $('#rToggle').textContent = R.more ? 'Show less' : 'Show more';
    $('#rToggle').setAttribute('aria-expanded', String(!!R.more));
    if (R.more) renderDetails(ms, A, F, P);
  };

  // Categories: where does the money go? One tube, split by share, and its key as a list. Tap a part or a row.
  const FEW_PARTS = 5;
  const pctOf = (v, all) => { const p = (v / all) * 100; return p > 0 && p < 1 ? '<1%' : Math.round(p) + '%'; };
  const inkOn = hex => { const l = [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16) / 255).map(c => (c <= .04045 ? c / 12.92 : ((c + .055) / 1.055) ** 2.4)); return 1.05 / (l[0] * .2126 + l[1] * .7152 + l[2] * .0722 + .05) >= 3 ? '#fff' : '#101114'; };
  const renderCats = () => {
    const D = ET.split(R.tx, S.ym, id => S.settings.cats.some(c => c.id === id));
    if (!D.parts.length) return card({ label: '\u00a0', big: '', chart: '' });
    const few = D.parts.length > FEW_PARTS + 1 ? D.parts.slice(0, FEW_PARTS) : D.parts, rest = D.parts.slice(few.length);
    const picked = D.parts.find(p => p.id === R.cat), F = picked || D.parts[0], shown = R.allCats ? D.parts : few;
    const seg = p => {
      const c = catById(p.id), on = picked && picked.id === p.id;
      return `<button type="button" data-cat="${esc(p.id)}" class="${on ? 'sel' : ''}" style="flex-grow:${p.v / D.total};--c:${c.color};color:${inkOn(c.color)}" aria-label="${esc(`${c.name}: ${money(p.v)}, ${pctOf(p.v, D.total)}`)}">${p.v / D.total >= .11 ? ET.mark(c) : ''}</button>`;
    };
    const restV = rest.reduce((a, p) => a + p.v, 0);
    card({
      label: picked ? `Spent on ${catById(F.id).name}` : `Most went to ${catById(F.id).name}`, big: money(F.v), line: `${pctOf(F.v, D.total)} of ${monthTitle(S.ym)}`, tone: 'plain',
      chart: `<div class="split${picked ? ' some' : ''}">${few.map(seg).join('')}` +
        (rest.length ? `<button type="button" data-rest class="${rest.includes(picked) ? 'sel' : ''}" style="flex-grow:${restV / D.total};--c:#8a8f97" aria-label="${esc(`${rest.length} more: ${money(restV)}, ${pctOf(restV, D.total)}`)}"></button>` : '') + '</div>' +
        `<div class="parts">${shown.map(p => {
          const c = catById(p.id);
          return `<button type="button" class="part" data-cat="${esc(p.id)}" aria-pressed="${!!picked && picked.id === p.id}">${ET.tile(c)}<b>${esc(c.name)}</b><span>${esc(p.v < 10 ? money(p.v) : p.v < 1e6 ? whole(p.v) : cur()[1] + ' ' + p.v.toLocaleString(undefined, { notation: 'compact', maximumFractionDigits: 1 }))}</span><small>${pctOf(p.v, D.total)}</small></button>`;
        }).join('')}</div>` + (rest.length && !R.allCats ? `<button type="button" class="quiet" data-rest>Show ${rest.length} more</button>` : '')
    });
  };

  // Days: when do I spend? A calendar where a stronger colour means more money out. Tap a day.
  const renderDays = () => {
    const D = ET.days(R.tx, S.ym, today()), f = R.day || D.best || 1, day = d => `${S.ym}-${pad(d)}`;
    const cats = {}; R.tx.forEach(t => { if (t.type === 'expense' && t.date === day(f)) cats[t.cat] = (cats[t.cat] || 0) + t.amount; });
    const most = Object.entries(cats).sort((a, b) => b[1] - a[1]);
    const lead = (parseDay(day(1)).getDay() + 6) % 7, wk = i => new Date(2024, 0, 1 + i).toLocaleDateString(undefined, { weekday: 'narrow' });
    card({
      label: (R.day ? '' : 'Biggest day: ') + dayTitle(day(f)), big: money(D.v[f - 1]),
      line: most.length ? (most.length > 1 ? 'Mostly ' : '') + catById(most[0][0]).name : 'Nothing spent', tone: 'plain',
      chart: `<div class="cal">${[0, 1, 2, 3, 4, 5, 6].map(i => `<span>${esc(wk(i))}</span>`).join('')}${'<i></i>'.repeat(lead)}` +
        D.v.map((v, i) => `<button type="button" data-day="${i + 1}" data-l="${ET.level(v, D.top)}" class="${day(i + 1) === today() ? 'now ' : ''}${i + 1 > D.end || i + 1 < D.from ? 'later' : ''}" aria-pressed="${f === i + 1}" aria-label="${esc(`${dayLabel(day(i + 1), { day: 'numeric', month: 'long' })}: ${money(v)}`)}">${i + 1}</button>`).join('') +
        '</div><p class="scale" aria-hidden="true">Less <i data-l="0"></i><i data-l="1"></i><i data-l="2"></i><i data-l="3"></i><i data-l="4"></i> More</p>',
      pair: fig('No-spend days', `${D.none} of ${D.counted}`) + fig('Average day', money(D.average))
    });
  };

  // Pace: am I on track? The running total against the month before and the budget. Tap or drag to look at another day.
  const renderPace = () => {
    const D = ET.pace(R.tx, S.ym, today()), d = Math.min(R.day || D.end, D.end), v = D.now[d], was = D.prevAt(d);
    const budget = catsOf('expense').reduce((a, c) => a + (S.budgets[c.id] || 0), 0);
    const top = Math.max(1, D.now[D.end], D.hasPrev ? D.prev[D.prev.length - 1] : 0, budget) * 1.05;
    const X = i => (i / D.days) * 100, Y = n => 100 - (n / top) * 100, path = (a, n) => a.slice(0, n + 1).map((n2, i) => `${i ? 'L' : 'M'}${X(i).toFixed(2)} ${Y(n2).toFixed(2)}`).join('');
    const now = path(D.now, D.end), diff = v - was, then = dayLabel(`${D.prevMonth}-${pad(Math.min(d, D.prev.length - 1))}`, { day: 'numeric', month: 'short' });
    const label = `${dayLabel(`${S.ym}-${pad(d)}`, { day: 'numeric', month: 'long' })}`;
    card({
      label: `Spent by ${label}`, big: money(v),
      line: !D.hasPrev ? '' : Math.round(diff) ? `${whole(diff)} ${diff > 0 ? 'more' : 'less'} than by ${then}` : `Same as by ${then}`, tone: diff > 0 && Math.round(diff) ? 'over' : 'good',
      chart: `<div class="pace" role="slider" tabindex="0" aria-label="Day" aria-valuemin="1" aria-valuemax="${D.end}" aria-valuenow="${d}" aria-valuetext="${esc(`${label}: ${money(v)}`)}"><svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">` +
        `<path class="wash" d="${now}L${X(D.end).toFixed(2)} 100L0 100Z"/>` + (budget ? `<path class="lim" d="M0 ${Y(budget).toFixed(2)}H100"/>` : '') +
        (D.hasPrev ? `<path class="was" d="${path(D.prev, Math.min(D.days, D.prev.length - 1))}"/>` : '') + `<path class="is" d="${now}"/></svg>` +
        (R.day ? `<i class="hair" style="left:${X(d)}%"></i>` : '') + (D.hasPrev ? `<i class="dot was" style="left:${X(d)}%;top:${Y(was)}%"></i>` : '') + `<i class="dot" style="left:${X(d)}%;top:${Y(v)}%"></i></div>` +
        `<div class="axis">${[1, 10, 20, D.days].map(i => `<span style="left:${X(i)}%">${i}</span>`).join('')}</div>`,
      pair: (D.hasPrev ? fig('By ' + then, money(was), '', 'was') : '') + (budget ? fig('Budget', money(budget), '', 'lim') : '')
    });
  };

  // Everything behind "Show more".
  const renderDetails = (ms, A, F, P) => {
    const first = A.findIndex(a => a.spent || a.income), act = first < 0 ? [] : A.slice(first);

    // The whole period in four figures
    $('#rTotals').hidden = !act.length;
    if (act.length) {
      const inn = act.reduce((x, a) => x + a.income, 0), out = act.reduce((x, a) => x + a.spent, 0), net = inn - out;
      const by = [...act].filter(a => a.spent).sort((a, b) => b.spent - a.spent), named = a => a ? `${mShort(a.ym)}, ${whole(a.spent)}` : '—';
      $('#rTotals').innerHTML = `<h2>Over ${act.length} ${act.length === 1 ? 'month' : 'months'}</h2><div class="pair">` + fig('Average spent', whole(out / act.length)) +
        fig(net >= 0 ? 'Saved' : 'Overspent', whole(net) + (inn ? ` (${Math.round(Math.abs(net) / inn * 100)}%)` : ''), net >= 0 ? 'good' : 'over') +
        fig('Highest', named(by[0])) + fig('Lowest', named(by[by.length - 1])) + '</div>';
    }

    // What went up or down in each category, biggest change first
    $('#rChgTitle').textContent = P ? `${mShort(F.ym)} compared with ${mShort(P.ym)}` : 'Compared with the month before';
    const ids = [...new Set([...Object.keys(F.byCat), ...(P ? Object.keys(P.byCat) : [])])];
    const chg = P ? ids.map(id => ({ c: catById(id), d: (F.byCat[id] || 0) - (P.byCat[id] || 0) })).sort((x, y) => Math.abs(y.d) - Math.abs(x.d)) : [];
    $('#rChange').innerHTML = chg.length ? chg.map(({ c, d }) =>
      `<div class="crow">${ET.tile(c)}<p class="ctop"><b>${esc(c.name)}</b><span class="${d > 0 ? 'over' : 'good'}">${Math.round(d) ? (d > 0 ? '+' : '−') + esc(whole(d)) : 'same'}</span></p></div>`).join('')
      : `<p class="empty">${R.ready ? 'Nothing to compare yet.' : 'Loading…'}</p>`;

    // Each month against the budgets set now
    const budget = catsOf('expense').reduce((x, c) => x + (S.budgets[c.id] || 0), 0);
    $('#rBudget').innerHTML = !budget || !act.length ? `<p class="empty">${budget ? 'No months to check yet.' : 'Set a budget first.'}</p>` : act.map(a => {
      const p = a.spent / budget;
      return `<div class="brec"><span>${esc(mShort(a.ym))}</span>${bar(a.spent, budget, 'var(--bar)', p > 1)}<b class="${p > 1 ? 'over' : ''}">${Math.round(p * 100)}%</b></div>`;
    }).join('');

    $('#rTable').innerHTML = '<table><thead><tr><th></th><th>In</th><th>Out</th><th>Saved</th></tr></thead><tbody>' + [...A].reverse().map(a => {
      const sv = a.income - a.spent, n = v => (v < 0 ? '−' : '') + Math.abs(v).toLocaleString(undefined, { maximumFractionDigits: 0 });
      return `<tr><td>${esc(monthName(a.ym, { month: 'short', year: 'numeric' }))}</td><td>${esc(n(a.income))}</td><td>${esc(n(a.spent))}</td><td class="${sv < 0 ? 'over' : ''}">${esc(n(sv))}</td></tr>`;
    }).join('') + '</tbody></table>';
  };

  const reportCsv = () => {
    const ms = rangeMonths(), A = aggregate(ms);
    const cats = S.settings.cats.filter(c => c.kind === 'expense');
    const extra = [...new Set(A.flatMap(a => Object.keys(a.byCat)))].filter(id => !cats.some(c => c.id === id)).map(catById);
    const all = cats.concat(extra);
    const rows = [['month', 'income', 'spent', 'saved', ...all.map(c => 'spent: ' + c.name)]]
      .concat(A.map(a => [a.ym, a.income.toFixed(2), a.spent.toFixed(2), (a.income - a.spent).toFixed(2), ...all.map(c => (a.byCat[c.id] || 0).toFixed(2))]));
    return rows.map(r => r.map(csvCell).join(',')).join('\n');
  };

  /* ---------- add / edit sheet ---------- */
  const sh = { edit: null, kind: 'expense', cat: null, all: false };
  const FEW = 5; // categories shown before "More"
  const renderChips = () => {
    const cats = catsOf(sh.kind);
    if (!cats.some(c => c.id === sh.cat)) sh.cat = cats[0] ? cats[0].id : null;
    // The ones used most lately come first; the rest wait behind "More".
    const uses = {}; S.recent.forEach(id => { uses[id] = (uses[id] || 0) + 1; });
    const few = [...cats].sort((a, b) => (uses[b.id] || 0) - (uses[a.id] || 0)).slice(0, FEW);
    const shown = sh.all || cats.length <= FEW + 1 ? cats : cats.filter(c => few.includes(c) || c.id === sh.cat);
    $('#fCats').innerHTML = shown.map(c => `<button type="button" data-c="${esc(c.id)}" aria-pressed="${c.id === sh.cat}">${ET.tile(c, true)}${esc(c.name)}</button>`).join('') + (shown.length < cats.length ? '<button type="button" data-more>More</button>' : '');
    document.querySelectorAll('#kindSeg button').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.k === sh.kind)));
    $('#curSym').textContent = cur()[1];
  };
  const openSheet = t => {
    sh.edit = t || null; sh.kind = t ? t.type : 'expense'; sh.cat = t ? t.cat : null; sh.all = false;
    $('#sheetTitle').textContent = t ? 'Edit entry' : 'New entry';
    $('#fAmt').value = t ? String(t.amount) : '';
    $('#fDate').value = t ? t.date : (S.ym === ymOf(today()) ? today() : S.ym + '-01');
    $('#fNote').value = t ? t.note : '';
    $('#fDel').hidden = !t;
    $('#fErr').textContent = '';
    $('#txForm').hidden = false; $('#budForm').hidden = true; $('#toast').hidden = true;
    $('#sheet').hidden = false;
    renderChips();
    setTimeout(() => $('#fAmt').focus(), 30);
  };
  const closeSheet = () => { $('#sheet').hidden = true; sh.edit = null; $('#fab').focus(); };

  const saveSheet = () => {
    const err = m => { $('#fErr').textContent = m; };
    if (!S.store) return err('Still loading your data. Try again in a moment.');
    const amount = round2(Number(String($('#fAmt').value).replace(/[,\s]/g, '')));
    if (!isFinite(amount) || amount <= 0) return err('Enter an amount above zero.');
    if (amount >= 1e10) return err('That amount is too large.');
    const date = $('#fDate').value;
    if (!isDay(date)) return err('Pick a date.');
    if (!sh.cat) return err('Pick a category.');
    const now = Date.now();
    const t = {
      id: sh.edit ? sh.edit.id : newId('t'), type: sh.kind, amount, cat: sh.cat, date, month: ymOf(date),
      note: $('#fNote').value.trim().slice(0, 80), created: sh.edit ? sh.edit.created || now : now, updated: now
    };
    // Money out comes off its category's budget, so a category without one gets it first. An old entry that stays put doesn't ask.
    const moved = !sh.edit || sh.edit.type !== t.type || sh.edit.cat !== t.cat;
    if (t.type === 'expense' && moved && !S.budgets[t.cat]) {
      if (!S.ready.b) return err('Still loading your budgets. Try again in a moment.');
      return openBudget(t.cat, t);
    }
    finishEntry(t);
  };

  const finishEntry = t => {
    const wasEdit = !!sh.edit;
    write(S.store.saveTx(t));
    closeSheet();
    const away = t.month !== S.ym, place = away ? ` in ${monthName(t.month)}` : '', b = t.type === 'expense' ? S.budgets[t.cat] || 0 : 0;
    const say = msg => away ? toast(msg, 'Show', () => { S.ym = t.month; subMonth(); }) : toast(msg);
    if (!b) return say(away ? 'Saved' + place : wasEdit ? 'Entry updated' : 'Entry saved');
    monthList(t.month).then(list => {
      if (!list) return say('Saved' + place);
      const left = round2(b - spentIn(list, t.cat, t.id) - t.amount), name = catById(t.cat).name;
      say(left >= 0 ? `${money(left)} left for ${name}${place}` : `${money(left)} over your ${name} budget${place}`);
    });
  };

  /* ---------- one category's budget: opened from Budgets, or on the way to saving an entry ---------- */
  const spentIn = (list, cat, exceptId) => list.reduce((a, t) => a + (t.type === 'expense' && t.cat === cat && t.id !== exceptId ? t.amount : 0), 0);
  // Every entry of one month, or null if it can't be read in time.
  const monthList = ym => ym === S.ym && S.ready.m ? Promise.resolve(S.tx) : new Promise(done => {
    let off = null;
    const end = list => { done(list && list.map(normTx).filter(Boolean)); setTimeout(() => off && off()); };
    off = S.store.onMonth(ym, (list, meta) => { if (!meta || meta.fromCache === false) end(list); });
    setTimeout(() => end(null), 4000);
  });
  const bf = { cat: null, entry: null, spent: 0, balance: false };
  const typedBudget = () => { const v = round2(Number($('#budAmt').value.replace(/[,\s]/g, ''))); return isFinite(v) && v > 0 && v < 1e10 ? v : 0; };
  const renderBudLeft = () => {
    if (bf.balance) return;
    const v = typedBudget(), e = bf.entry, left = round2(v - bf.spent - (e ? e.amount : 0));
    $('#budLeft').textContent = e && !v ? `Set a budget first. This ${money(e.amount)} comes off it.`
      : v && (e || bf.spent) ? `${money(left)} ${left >= 0 ? 'left' : 'over'}${e ? ' after this entry' : ''}` : '';
    $('#budLeft').classList.toggle('over', !!v && left < 0);
  };
  const openBudget = (cat, entry) => {
    const b = S.budgets[cat] || 0;
    Object.assign(bf, { cat, entry: entry || null, spent: 0, balance: false });
    $('#txForm').hidden = true; $('#budForm').hidden = false; $('#sheet').hidden = false; $('#toast').hidden = true;
    $('#budBack').hidden = !entry; $('#budClose').hidden = !!entry; $('#budDel').hidden = !!entry || !b;
    $('#budTitle').textContent = catById(cat).name + ' budget'; $('#budSym').textContent = cur()[1];
    $('#budLbl').textContent = 'Each month'; $('#budAmt').setAttribute('aria-label', 'Each month');
    $('#budAmt').value = b || ''; $('#budErr').textContent = '';
    renderBudLeft();
    monthList(entry ? entry.month : S.ym).then(list => {
      if (!list || bf.cat !== cat || bf.entry !== (entry || null)) return;
      bf.spent = spentIn(list, cat, entry && entry.id); renderBudLeft();
    });
    setTimeout(() => { $('#budAmt').focus(); $('#budAmt').select(); }, 30);
  };
  // The same sheet asks for the account balance, opened from Reports.
  const openBalance = () => {
    const set = S.settings.balance, v = balanceNow();
    Object.assign(bf, { cat: null, entry: null, spent: 0, balance: true });
    $('#txForm').hidden = true; $('#budForm').hidden = false; $('#sheet').hidden = false; $('#toast').hidden = true;
    $('#budBack').hidden = true; $('#budClose').hidden = false; $('#budDel').hidden = !set;
    $('#budTitle').textContent = 'Account balance'; $('#budSym').textContent = cur()[1];
    $('#budLbl').textContent = 'What you have now'; $('#budAmt').setAttribute('aria-label', 'What you have now');
    $('#budAmt').value = set && v >= 0 ? v : ''; $('#budErr').textContent = '';
    $('#budLeft').textContent = 'Cash, MoMo and bank together. New entries change it from here.';
    $('#budLeft').classList.remove('over');
    setTimeout(() => { $('#budAmt').focus(); $('#budAmt').select(); }, 30);
  };
  const saveBalance = balance => {
    const { balance: was, ...rest } = S.settings;
    saveSettings(balance ? { ...rest, balance } : rest);
    return was;
  };
  const saveBalanceForm = () => {
    const s = $('#budAmt').value.replace(/[,\s]/g, ''), v = round2(Number(s));
    if (!s || !isFinite(v) || v < 0 || v >= 1e10) { $('#budErr').textContent = 'Enter an amount.'; return; }
    saveBalance({ amount: v, day: today(), at: Date.now() });
    closeSheet();
  };
  const removeBalance = () => { const was = saveBalance(null); toast('Balance removed', 'Undo', () => saveBalance(was)); };
  // Back from a budget that an entry was waiting for: the entry is still there, as typed. Nothing was saved.
  const backToEntry = () => { $('#budForm').hidden = true; $('#txForm').hidden = false; $('#fAmt').focus(); };
  const leaveSheet = () => { if (!$('#budForm').hidden && bf.entry) backToEntry(); else closeSheet(); };
  const setBudget = (cat, v) => {
    S.budgets = { ...S.budgets }; if (v > 0) S.budgets[cat] = v; else delete S.budgets[cat];
    write(S.store.saveBudget(cat, v)); renderAll();
  };
  const removeBudget = cat => {
    const was = S.budgets[cat];
    setBudget(cat, 0);
    toast(`${catById(cat).name} budget removed`, 'Undo', () => setBudget(cat, was));
  };
  const saveBudgetForm = () => {
    if (bf.balance) return saveBalanceForm();
    const v = typedBudget();
    if (!v) { $('#budErr').textContent = 'Enter an amount above zero.'; return; }
    setBudget(bf.cat, v);
    if (bf.entry) finishEntry(bf.entry); else closeSheet();
  };

  /* ---------- press and hold a row ---------- */
  const deleteEntry = t => {
    write(S.store.deleteTx(t));
    toast('Entry deleted', 'Undo', () => write(S.store.saveTx(t)));
  };
  const closeMenu = () => { $('#menu').hidden = true; };
  const openMenu = row => {
    if (!$('#menu').hidden || !$('#sheet').hidden) return;
    const t = row.dataset.id && S.tx.find(x => x.id === row.dataset.id), cat = row.dataset.c;
    if (!t && !(cat && S.budgets[cat])) return;
    const items = t ? [['edit', 'Edit', () => openSheet(t)], ['del', 'Delete', () => deleteEntry(t)]]
      : [['edit', 'Edit budget', () => openBudget(cat)], ['del', 'Remove budget', () => removeBudget(cat)]];
    const pop = $('#menu .pop'), r = row.getBoundingClientRect();
    pop.innerHTML = items.map(([i, l]) => `<button type="button" role="menuitem"${i === 'del' ? ' class="over"' : ''}>${ET.icon(i)}${l}</button>`).join('');
    pop.querySelectorAll('button').forEach((b, i) => { b.onclick = () => { closeMenu(); items[i][2](); }; });
    $('#menu').hidden = false;
    pop.style.left = Math.min(r.left + 54, innerWidth - pop.offsetWidth - 12) + 'px';
    pop.style.top = (r.bottom + pop.offsetHeight + 8 > innerHeight ? Math.max(8, r.top - pop.offsetHeight) : r.bottom) + 'px';
    pop.querySelector('button').focus({ preventScroll: true });
    if (navigator.vibrate) navigator.vibrate(12);
  };

  const deleteFromSheet = () => {
    const t = sh.edit;
    if (!t) return;
    closeSheet();
    deleteEntry(t);
  };

  /* ---------- settings actions ---------- */
  const saveSettings = next => {
    if (!S.store || !S.ready.s) return toast('Still loading your settings. Try again in a moment.');
    S.settings = next; renderAll();
    write(S.store.saveSettings(next));
  };

  const csvCell = v => { const s = String(v ?? ''); return /[",\n]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s; };
  const buildCsv = list => ['date,type,category,amount,currency,note']
    .concat(sortTx(list.map(normTx).filter(Boolean)).reverse().map(t => [t.date, t.type, catById(t.cat).name, t.amount.toFixed(2), S.settings.currency, t.note].map(csvCell).join(',')))
    .join('\n');

  const checkMigrate = async () => {
    const box = $('#migrate');
    if (!S.local || !S.store || S.store.kind !== 'cloud') { box.hidden = true; return; }
    const items = (await S.local.allTx()).map(normTx).filter(Boolean);
    if (!items.length) { box.hidden = true; return; }
    box.hidden = false;
    box.innerHTML = `<p>${items.length} ${items.length === 1 ? 'entry is' : 'entries are'} saved only in this browser. Move ${items.length === 1 ? 'it' : 'them'} to your account so ${items.length === 1 ? 'it shows' : 'they show'} on every device.</p><button type="button" class="primary" id="doMigrate">Move to my account</button>`;
    $('#doMigrate').onclick = async () => {
      $('#doMigrate').disabled = true;
      try {
        for (const t of items) await S.store.saveTx(t);
        await S.local.clearTx();
        box.hidden = true;
        toast(`Moved ${items.length} ${items.length === 1 ? 'entry' : 'entries'} to your account`);
      } catch (e) { $('#doMigrate').disabled = false; failed(e); }
    };
    if (S.route !== 'settings') note(`${items.length} older ${items.length === 1 ? 'entry is' : 'entries are'} saved only in this browser. Open Settings to move ${items.length === 1 ? 'it' : 'them'} to your account.`, 'migrate');
  };

  /* ---------- events ---------- */
  // Reports reads up to a year of entries, so it waits until it's at most one swipe away.
  const nearReports = () => { if (S.near) return; S.near = true; syncRange(); renderReports(); };
  const show = r => {
    if (late) drawRest();
    S.route = r;
    if (r === 'budgets' || r === 'reports') nearReports(); else S.near = false;
    closeMenu();
    if (r === 'settings') { if (noteKind === 'migrate') note(''); renderSettings(); }
    renderNav();
  };
  // One tab bar entry lights up as the pill reaches it. The pill's front edge runs ahead and its back edge catches up, like a drop.
  let lit = -1, open = false, tidyT = 0, fingers = 0, touched = 0;
  const onMove = at => {
    const i = Math.floor(at), t = at - i, near = Math.round(at), nav = $('#nav');
    nav.style.setProperty('--from', (i + t ** 1.7).toFixed(4)); nav.style.setProperty('--to', (i + 2 - (1 - t) ** 1.7).toFixed(4));
    if (near !== lit) { lit = near; nav.querySelectorAll('a').forEach((a, j) => a.setAttribute('aria-current', j === near ? 'page' : 'false')); }
    if (at > 1.1) nearReports();
    if (!open && t > .01 && t < .99) { open = true; closeMenu(); if (late) drawRest(); TABS.forEach(v => { $('#p-' + v).inert = false; }); }
    clearTimeout(tidyT); tidyT = setTimeout(tidy, 180);
  };
  const onPage = i => {
    if (S.route === TABS[i] || S.route === 'settings') return;
    show(TABS[i]);
    try { location.replace('#' + TABS[i]); } catch (e) { /* the address is only for reloads */ }
  };
  // Once nothing moves and no finger is down (either could lose the next swipe): only the section on screen can be reached
  // with the keyboard or a screen reader, and the arrow keys scroll it.
  const tidy = () => {
    // The time limit is for Pace: it's redrawn under the finger, and then nobody hears the finger lift.
    if (fingers && Date.now() - touched < 3000) { tidyT = setTimeout(tidy, 180); return; }
    if (S.route === 'settings') return;
    const page = $('#p-' + S.route), there = document.activeElement;
    open = false;
    TABS.forEach(v => { $('#p-' + v).inert = v !== S.route; });
    if (there === document.body || (there.closest('.page') && !page.contains(there))) { there.blur(); page.focus({ preventScroll: true }); }
  };
  ['touchstart', 'touchend', 'touchcancel'].forEach(t => $('#pages').addEventListener(t, e => { fingers = e.touches.length; touched = Date.now(); }, { passive: true }));
  const swipe = ET.Pages({ strip: $('#pages'), bar: $('#nav'), onMove, onPage });
  const route = first => {
    const h = location.hash.slice(1), r = VIEWS.includes(h) ? h : 'overview', was = S.route;
    if (r === was && first !== true) return;
    show(r);
    if (TABS.includes(r)) swipe.go(TABS.indexOf(r), first === true || was === 'settings');
  };
  window.addEventListener('hashchange', route);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) renderAll(); }); // "Today" may have moved on
  document.querySelectorAll('.month select').forEach(sel => { sel.onchange = e => { S.ym = e.target.value; subMonth(); }; });
  $('#find').onclick = () => { S.find = !S.find; S.f = { q: '', type: 'all' }; $('#q').value = ''; renderAll(); if (S.find) $('#q').focus(); };
  $('#fab').onclick = () => openSheet(null);
  document.addEventListener('click', e => {
    const row = e.target.closest('.tx');
    if (row) { const t = S.tx.find(x => x.id === row.dataset.id); if (t && !S.readOnly) openSheet(t); }
  });

  // Press and hold (or right-click) a row for its options. The tap that ends a hold doesn't count as a tap.
  const holdRow = e => S.readOnly ? null : e.target.closest('.tx,#budList [data-c]');
  let holdT = 0, held = false, from = [0, 0];
  const stopHold = () => clearTimeout(holdT);
  document.addEventListener('pointerdown', e => {
    held = false; stopHold();
    const row = e.button === 0 && holdRow(e);
    if (!row) return;
    from = [e.clientX, e.clientY];
    holdT = setTimeout(() => { held = true; openMenu(row); }, 450);
  });
  document.addEventListener('pointermove', e => { if (Math.hypot(e.clientX - from[0], e.clientY - from[1]) > 8) stopHold(); });
  ['pointerup', 'pointercancel', 'scroll'].forEach(n => document.addEventListener(n, stopHold, true));
  document.addEventListener('click', e => { if (held) { held = false; e.preventDefault(); e.stopPropagation(); } }, true);
  document.addEventListener('contextmenu', e => {
    const row = holdRow(e);
    if (row) { e.preventDefault(); stopHold(); openMenu(row); } else if (e.target.closest('#menu')) e.preventDefault();
  });
  $('#menu').addEventListener('click', e => { if (e.target.id === 'menu') closeMenu(); });

  $('#closeSheet').onclick = closeSheet; $('#budClose').onclick = closeSheet; $('#budBack').onclick = backToEntry;
  $('#sheet').addEventListener('click', e => { if (e.target.id === 'sheet') leaveSheet(); });
  document.addEventListener('keydown', e => {
    if (e.key !== 'Escape') return;
    if (!$('#menu').hidden) closeMenu(); else if (!$('#sheet').hidden) leaveSheet();
  });
  $('#budForm').addEventListener('submit', e => { e.preventDefault(); saveBudgetForm(); });
  $('#budAmt').addEventListener('input', () => { $('#budErr').textContent = ''; renderBudLeft(); });
  $('#budDel').onclick = () => { closeSheet(); if (bf.balance) removeBalance(); else removeBudget(bf.cat); };
  $('#kindSeg').onclick = e => { const b = e.target.closest('button'); if (b) { sh.kind = b.dataset.k; sh.all = false; renderChips(); } };
  $('#fCats').onclick = e => { const b = e.target.closest('button'); if (b) { if (b.dataset.more !== undefined) sh.all = true; else sh.cat = b.dataset.c; renderChips(); } };
  $('#txForm').addEventListener('submit', e => { e.preventDefault(); saveSheet(); });
  $('#fDel').onclick = deleteFromSheet;

  $('#range').onchange = e => { R.n = Number(e.target.value); R.focus = null; syncRange(); renderAll(); };
  $('#rSeg').onclick = e => {
    const b = e.target.closest('button'); if (!b) return;
    R.view = b.dataset.v; R.cat = R.day = null; R.allCats = false; renderAll();
  };
  $('#rChart').onclick = e => {
    const b = e.target.closest('button'); if (!b) return;
    const again = b.matches('.sel,[aria-pressed=true]'), { i, cat, day, rest } = b.dataset;
    if (i) R.focus = rangeMonths()[i];
    else if (cat !== undefined) R.cat = R.cat === cat ? null : cat;
    else if (day) R.day = R.day && again ? null : Number(day);
    else if (rest !== undefined) R.allCats = true;
    renderReports();
    // The chart was drawn again, so put the keyboard back where it was.
    const same = [...document.querySelectorAll('#rChart button')].find(x => x.dataset.i === i && x.dataset.cat === cat && x.dataset.day === day && x.matches('.part') === b.matches('.part'));
    if (same) same.focus({ preventScroll: true });
  };
  // Pace: the finger, mouse or arrow keys pick the day.
  const paceDay = (box, d) => {
    const end = Number(box.getAttribute('aria-valuemax')); d = Math.max(1, Math.min(end, d));
    if (d === Number(box.getAttribute('aria-valuenow')) && R.day) return;
    R.day = d; const had = box === document.activeElement; renderReports();
    if (had) $('#rChart .pace').focus({ preventScroll: true });
  };
  const paceMove = e => {
    const box = e.target.closest('.pace') || (dragging && $('#rChart .pace')); if (!box) return;
    const r = box.getBoundingClientRect(), [y, m] = S.ym.split('-').map(Number);
    paceDay(box, Math.round(((e.clientX - r.left) / r.width) * new Date(y, m, 0).getDate()));
  };
  let dragging = false;
  $('#rChart').addEventListener('pointerdown', e => { dragging = !!e.target.closest('.pace'); if (dragging) paceMove(e); });
  document.addEventListener('pointermove', e => { if (R.view === 'pace' && S.route === 'reports' && (dragging || (e.pointerType === 'mouse' && e.target.closest && e.target.closest('.pace')))) paceMove(e); });
  ['pointerup', 'pointercancel'].forEach(n => document.addEventListener(n, () => { dragging = false; }));
  $('#rChart').addEventListener('keydown', e => {
    const box = e.target.closest('.pace'), at = box && Number(box.getAttribute('aria-valuenow'));
    const to = { ArrowLeft: at - 1, ArrowDown: at - 1, ArrowRight: at + 1, ArrowUp: at + 1, Home: 1, End: 99 }[e.key];
    if (box && to !== undefined) { e.preventDefault(); paceDay(box, to); }
  });
  $('#rBal').onclick = openBalance;
  $('#rToggle').onclick = () => { R.more = !R.more; renderReports(); };
  $('#rDl').onclick = () => {
    const out = $('#rDlNote');
    const ms = rangeMonths();
    const csv = reportCsv();
    const name = `expense-report-${ms[0]}-to-${ms[ms.length - 1]}.csv`;
    const copyInstead = () => {
      navigator.clipboard.writeText(csv).then(() => { out.textContent = 'Copied the report. Paste it into a spreadsheet.'; })
        .catch(() => { out.textContent = 'Downloads aren’t available here. Use Settings, Your data instead.'; });
    };
    out.textContent = '';
    if (!dl) { copyInstead(); return; }
    dl.save({ filename: name, data: csv }).then(() => { out.textContent = 'Saved ' + name; })
      .catch(err => {
        const c = err && err.code;
        if (c === 'declined') out.textContent = '';
        else if (c === 'rate_limited') out.textContent = 'A save is already waiting for you. Try again in a moment.';
        else if (c === 'host_unavailable') out.textContent = 'This app can’t save files here. Open it in a browser to download, or use Settings, Your data.';
        else copyInstead();
      });
  };
  $('#q').addEventListener('input', e => { S.f.q = e.target.value; renderActivity(); });
  $('#typeSeg').onclick = e => { const b = e.target.closest('button'); if (b) { S.f.type = b.dataset.t; renderActivity(); } };

  $('#budList').onclick = e => { const row = e.target.closest('[data-c]'); if (row && S.store) openBudget(row.dataset.c); };
  document.querySelectorAll('.flip').forEach(b => {
    b.onclick = () => {
      const what = b.dataset.dial ? 'dial' : 'cards', page = b.dataset[what], next = { ...S.settings, [what]: { ...S.settings[what], [page]: !S.settings[what][page] } };
      // The dial fills up from empty when you switch to it.
      const box = $(page === 'home' ? '#ovDial' : '#budDial');
      if (what === 'dial' && next.dial[page]) { box.hidden = false; drawDial(box, 0, 1, true); box.getBoundingClientRect(); }
      if (S.readOnly) { S.settings = next; renderAll(); } else saveSettings(next);
    };
  });
  $('#budMore').onclick = () => { S.allBuds = true; renderBudgets(); };

  $('#cur').onchange = e => saveSettings({ ...S.settings, currency: e.target.value });
  $('#catEdit').addEventListener('change', e => {
    const row = e.target.closest('.crowEdit');
    if (!row || e.target.tagName !== 'INPUT') return;
    const name = e.target.value.trim().slice(0, 30);
    if (!name) { e.target.value = catById(row.dataset.c).name; return; }
    saveSettings({ ...S.settings, cats: S.settings.cats.map(c => c.id === row.dataset.c ? { ...c, name } : c) });
  });
  $('#catEdit').addEventListener('click', e => {
    const row = e.target.closest('.crowEdit');
    const b = e.target.closest('button');
    if (!row || !b) return;
    const id = row.dataset.c;
    if (b.classList.contains('sw')) {
      const c = catById(id);
      const next = PALETTE[(PALETTE.indexOf(c.color) + 1) % PALETTE.length];
      saveSettings({ ...S.settings, cats: S.settings.cats.map(x => x.id === id ? { ...x, color: next } : x) });
    } else if (b.classList.contains('rm')) {
      const c = catById(id);
      if (catsOf(c.kind).length <= 1) return toast('Keep at least one category of each type.');
      if (!b.classList.contains('sure')) { b.classList.add('sure'); b.textContent = 'Remove?'; setTimeout(() => { b.classList.remove('sure'); b.textContent = '×'; }, 4000); return; }
      saveSettings({ ...S.settings, cats: S.settings.cats.filter(x => x.id !== id) });
      toast(`Removed ${c.name}`, 'Undo', () => {
        if (!S.settings.cats.some(x => x.id === id)) saveSettings({ ...S.settings, cats: [...S.settings.cats, c] });
      });
    }
  });
  $('#addCat').addEventListener('submit', e => {
    e.preventDefault();
    const name = $('#newCat').value.trim().slice(0, 30);
    if (!name) return;
    if (S.settings.cats.some(c => c.name.toLowerCase() === name.toLowerCase() && c.kind === $('#newKind').value)) return toast('You already have that category.');
    const color = PALETTE[S.settings.cats.length % PALETTE.length];
    saveSettings({ ...S.settings, cats: [...S.settings.cats, { id: newId('c'), name, kind: $('#newKind').value, color }] });
    $('#newCat').value = '';
  });
  $('#copyCsv').onclick = async () => {
    const out = $('#copyNote'), box = $('#csvBox');
    out.textContent = 'Preparing…';
    try {
      const csv = buildCsv(await S.store.allTx());
      box.value = csv;
      try { await navigator.clipboard.writeText(csv); out.textContent = 'Copied. Paste it into a spreadsheet.'; box.hidden = true; }
      catch (err) { box.hidden = false; box.select(); out.textContent = 'Copy the text below and paste it into a spreadsheet.'; }
    } catch (err) { out.textContent = 'Couldn’t read your entries just now. Try again.'; }
  };

  /* ---------- boot ---------- */
  let dl = null;
  const boot = async () => {
    S.local = ET.LocalStore();
    const C = window.claude;
    if (C && typeof C.use === 'function') C.use('downloads').then(d => { dl = d || null; }).catch(() => {});
    if (!C || typeof C.use !== 'function') { attach(S.local); return; }
    const both = Promise.all([C.use('db'), C.use('user')]).catch(() => [null, null]);
    let res = await Promise.race([both, new Promise(r => setTimeout(() => r(undefined), 8000))]);
    if (res === undefined) {
      attach(S.local);
      note('Couldn’t reach your account yet, so new entries are saved in this browser for now.');
      res = await both;
    }
    const [db, user] = res || [];
    let id = null;
    if (user && typeof user.id === 'function') { try { id = await user.id(); } catch (e) { id = null; } }
    if (db && id) {
      if (noteKind === 'info') note('');
      attach(ET.DbStore(db, id, onIssue));
      checkMigrate();
    } else if (S.store !== S.local) {
      attach(S.local);
      note('Sign in to keep your entries on every device. For now they’re saved in this browser.');
    }
  };

  route(true);
  boot();
}
