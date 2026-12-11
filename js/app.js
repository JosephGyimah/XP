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
  const defaults = () => ({ currency: 'GHS', cats: DEFAULT_CATS.map(c => ({ ...c })), v: 1 });

  /* ---------- state ---------- */
  const S = {
    settings: defaults(), budgets: {}, tx: [], ym: ymOf(today()), route: 'overview',
    f: { q: '', type: 'all', cat: 'all' }, ready: { s: false, b: false, m: false },
    store: null, local: null, readOnly: false
  };

  const cur = () => CURRENCIES.find(c => c[0] === S.settings.currency) || CURRENCIES[0];
  const money = (n, digits = 2) => cur()[1] + ' ' + Math.abs(n).toLocaleString(undefined, { minimumFractionDigits: digits, maximumFractionDigits: digits });
  const signed = n => (n < 0 ? '−' : '') + money(n);
  const catById = id => S.settings.cats.find(c => c.id === id) || { id, name: 'Uncategorised', kind: 'expense', color: '#8a8f97' };
  const catsOf = kind => S.settings.cats.filter(c => c.kind === kind);

  const normSettings = s => {
    if (!s || typeof s !== 'object') return defaults();
    const cats = Array.isArray(s.cats)
      ? s.cats.filter(c => c && typeof c.id === 'string' && /^[\w-]{1,40}$/.test(c.id) && typeof c.name === 'string').map(c => ({
          id: c.id, name: c.name.slice(0, 30), kind: c.kind === 'income' ? 'income' : 'expense',
          color: typeof c.color === 'string' && /^#[0-9a-f]{6}$/i.test(c.color) ? c.color : '#8a8f97'
        }))
      : defaults().cats;
    return { currency: CURRENCIES.some(c => c[0] === s.currency) ? s.currency : 'GHS', cats: cats.length ? cats : defaults().cats, v: 1 };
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
  const note = (msg, kind = 'info') => { const n = $('#note'); n.textContent = msg; n.hidden = !msg; noteKind = msg ? kind : ''; };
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
  const txRow = t => {
    const c = catById(t.cat);
    return `<button type="button" class="tx" data-id="${esc(t.id)}"><span class="dot" style="background:${c.color}"></span>` +
      `<span class="tmain"><b>${esc(t.note || c.name)}</b><small>${esc(c.name)} · ${esc(dayLabel(t.date))}</small></span>` +
      `<span class="tamt ${t.type}">${t.type === 'income' ? '+' : '−'}${esc(money(t.amount))}</span></button>`;
  };
  const sortTx = list => [...list].sort((a, b) => b.date.localeCompare(a.date) || b.created - a.created);

  const renderScale = T => {
    const el = $('#scale');
    const hasB = T.budget > 0;
    const ref = hasB ? T.budget : T.income;
    const max = Math.max(ref, T.spent, 1) * (T.spent > ref ? 1.04 : 1);
    const pct = v => Math.min(100, (v / max) * 100);
    const ticks = [0, .25, .5, .75, 1].map((f, i) =>
      `<span class="tk${i === 0 ? ' first' : i === 4 ? ' last' : ''}" style="left:${f * 100}%">${esc(money(max * f, 0))}</span>`).join('');
    let marks = '';
    const refP = pct(ref);
    if (ref > 0) marks += `<div class="mk ${refP > 60 ? 'r' : 'l'}" style="left:${refP}%"><span>${hasB ? 'Budget' : 'Income'}</span></div>`;
    const pace = hasB && T.current ? T.budget * T.elapsed / T.days : 0;
    if (pace > 0 && Math.abs(pct(pace) - refP) > 22) {
      const pp = pct(pace);
      marks += `<div class="mk pace ${pp > 60 ? 'r' : 'l'}" style="left:${pp}%"><span>Today’s pace</span></div>`;
    } else if (pace > 0) marks += `<div class="mk pace" style="left:${pct(pace)}%"></div>`;
    const over = ref > 0 && T.spent > ref;
    el.innerHTML = `<div class="track"><div class="fill${over ? ' over' : ''}" style="width:${pct(T.spent)}%"></div>${marks}` +
      `<div class="ptr" style="left:${pct(T.spent)}%"></div>${ticks}</div>`;
    let cap;
    if (!S.ready.m) cap = 'Loading your entries…';
    else if (hasB && pace > 0) cap = T.spent <= pace
      ? `You’re on track. By today you could have spent ${money(pace)} and you’ve spent ${money(T.spent)}.`
      : `You’re ahead of pace by ${money(T.spent - pace)}. Today’s pace is ${money(pace)}.`;
    else if (hasB) cap = `Your monthly budget is ${money(T.budget)}.`;
    else if (T.spent || T.income) cap = 'Set budgets for your categories to see how far your money goes this month.';
    else cap = 'Nothing logged yet for this month. Use Add to log your first expense or income.';
    $('#scaleCap').textContent = cap;
  };

  const renderOverview = () => {
    const T = totals();
    $('#spentLbl').textContent = 'Spent in ' + monthName(S.ym, { month: 'long' });
    $('#spentBig').textContent = S.ready.m ? money(T.spent) : '—';
    const left = T.budget > 0 ? T.budget - T.spent : T.income - T.spent;
    $('#leftLbl').textContent = T.budget > 0 ? (left >= 0 ? 'Left in budget' : 'Over budget by') : (left >= 0 ? 'Income left' : 'Spent beyond income');
    $('#leftBig').textContent = S.ready.m ? money(left) : '—';
    $('#leftBig').classList.toggle('over', left < 0);
    renderScale(T);

    const net = T.income - T.spent;
    const avg = T.elapsed ? T.spent / T.elapsed : 0;
    $('#figs').innerHTML = [
      ['Income', money(T.income), 'pos'], ['Spent', money(T.spent), ''],
      ['Balance', signed(net), net < 0 ? 'neg' : ''], ['Daily average', money(avg), '']
    ].map(([l, v, c]) => `<div class="fig"><p class="lbl">${l}</p><b class="${c}">${esc(v)}</b></div>`).join('');

    const rows = catsOf('expense').map(c => ({ c, s: T.byCat[c.id] || 0, b: S.budgets[c.id] || 0 }));
    Object.keys(T.byCat).forEach(id => { if (!S.settings.cats.some(c => c.id === id)) rows.push({ c: catById(id), s: T.byCat[id], b: 0 }); });
    const shown = rows.filter(r => r.s > 0 || r.b > 0).sort((a, b) => b.s - a.s || b.b - a.b);
    const top = Math.max(1, ...shown.map(r => r.s));
    $('#cats').innerHTML = shown.length ? shown.map(({ c, s, b }) => {
      const scale = b ? Math.max(b, s) : top;
      const noteTxt = b ? (s > b ? `Over by ${money(s - b)}` : `${money(b - s)} left`) : 'No budget set';
      return `<div class="crow"><div class="ctop"><span class="dot" style="background:${c.color}"></span><b>${esc(c.name)}</b>` +
        `<span class="camt">${esc(money(s))}${b ? ` <small>of ${esc(money(b))}</small>` : ''}</span></div>` +
        `<div class="cbar"><i style="width:${(s / scale) * 100}%;background:${s > b && b ? 'var(--acc)' : c.color}"></i>${b ? `<em style="left:${(b / scale) * 100}%"></em>` : ''}</div>` +
        `<p class="cnote${b && s > b ? ' over' : ''}">${esc(noteTxt)}</p></div>`;
    }).join('') : `<p class="empty">${S.ready.m ? 'No spending yet this month.' : 'Loading…'}</p>`;

    const dmax = Math.max(1, ...T.byDay);
    const bigDay = T.byDay.indexOf(Math.max(...T.byDay));
    $('#days').innerHTML = `<div class="days" role="img" aria-label="Spending for each day of ${esc(monthName(S.ym))}">` +
      T.byDay.map((v, i) => `<i class="${T.current && i + 1 === T.elapsed ? 'now' : i + 1 > T.elapsed ? 'fut' : ''}" style="height:${(v / dmax) * 100}%" title="${esc(`${i + 1}: ${money(v)}`)}"></i>`).join('') +
      `</div><div class="dlab"><span>1</span><span>8</span><span>15</span><span>22</span><span>${T.days}</span></div>` +
      `<p class="dcap">${T.spent ? esc(`Biggest day: ${dayLabel(`${S.ym}-${pad(bigDay + 1)}`, { weekday: 'long', day: 'numeric' })}, ${money(T.byDay[bigDay])}`) : ''}</p>`;

    const recent = sortTx(S.tx).slice(0, 6);
    $('#recent').innerHTML = recent.length ? recent.map(txRow).join('') : `<p class="empty">${S.ready.m ? 'No entries yet.' : 'Loading…'}</p>`;
  };

  const renderActivity = () => {
    const sel = $('#catF');
    const opts = `<option value="all">All categories</option>` + S.settings.cats.map(c => `<option value="${esc(c.id)}">${esc(c.name)}</option>`).join('');
    if (sel.dataset.sig !== opts) { sel.innerHTML = opts; sel.dataset.sig = opts; }
    if (![...sel.options].some(o => o.value === S.f.cat)) S.f.cat = 'all';
    sel.value = S.f.cat;
    document.querySelectorAll('#typeSeg button').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.t === S.f.type)));
    const q = S.f.q.trim().toLowerCase();
    const list = sortTx(S.tx).filter(t => (S.f.type === 'all' || t.type === S.f.type) && (S.f.cat === 'all' || t.cat === S.f.cat) &&
      (!q || t.note.toLowerCase().includes(q) || catById(t.cat).name.toLowerCase().includes(q)));
    let sp = 0, inc = 0; list.forEach(t => { if (t.type === 'expense') sp += t.amount; else inc += t.amount; });
    $('#actSum').textContent = S.ready.m ? `${list.length} ${list.length === 1 ? 'entry' : 'entries'} in ${monthName(S.ym)} · spent ${money(sp)} · income ${money(inc)}` : 'Loading…';
    const groups = [];
    list.forEach(t => { const g = groups[groups.length - 1]; if (g && g.d === t.date) g.items.push(t); else groups.push({ d: t.date, items: [t] }); });
    $('#list').innerHTML = groups.length ? groups.map(g => {
      const net = g.items.reduce((a, t) => a + (t.type === 'income' ? t.amount : -t.amount), 0);
      return `<div class="dayHead"><span>${esc(dayLabel(g.d, { weekday: 'long', day: 'numeric', month: 'long' }))}</span><span>${esc(signed(net))}</span></div>` + g.items.map(txRow).join('');
    }).join('') : (S.ready.m ? `<p class="empty">${S.tx.length ? 'Nothing matches that search.' : 'No entries in this month yet.'}</p>` : '');
  };

  const renderBudgets = () => {
    const T = totals();
    const cats = catsOf('expense');
    const box = $('#budList');
    const sig = cats.map(c => c.id + c.name + c.color).join('|') + cur()[1];
    if (box.dataset.sig !== sig) {
      box.dataset.sig = sig;
      box.innerHTML = cats.map(c => `<div class="brow" data-c="${esc(c.id)}"><div class="ctop"><span class="dot" style="background:${c.color}"></span><b>${esc(c.name)}</b></div>` +
        `<label class="binp"><span>${esc(cur()[1])}</span><input id="bud-${esc(c.id)}" inputmode="decimal" placeholder="No limit" aria-label="${esc(c.name)} monthly budget" autocomplete="off"></label>` +
        `<div class="cbar"><i></i></div><p class="cnote"></p></div>`).join('');
    }
    box.querySelectorAll('.brow').forEach(row => {
      const id = row.dataset.c, c = catById(id), b = S.budgets[id] || 0, s = T.byCat[id] || 0;
      const inp = row.querySelector('input');
      if (inp !== document.activeElement) inp.value = b ? String(b) : '';
      inp.disabled = S.readOnly;
      const bar = row.querySelector('.cbar i');
      bar.style.width = (b ? Math.min(100, (s / b) * 100) : 0) + '%';
      bar.style.background = b && s > b ? 'var(--acc)' : c.color;
      const n = row.querySelector('.cnote');
      n.textContent = b ? (s > b ? `Spent ${money(s)} in ${monthName(S.ym, { month: 'long' })}, over by ${money(s - b)}` : `Spent ${money(s)} in ${monthName(S.ym, { month: 'long' })}, ${money(b - s)} left`) : `Spent ${money(s)} in ${monthName(S.ym, { month: 'long' })}`;
      n.classList.toggle('over', !!b && s > b);
    });
    const incomeNote = T.income ? ` · income this month ${money(T.income)}` : '';
    $('#budTotal').innerHTML = `<span>Total monthly budget</span><span>${esc(money(T.budget))}</span>` +
      (T.budget ? `<span class="sub" style="width:100%;font-weight:400">${esc(`Spent ${money(T.spent)} of it so far${incomeNote}`)}</span>` : '');
  };

  const renderSettings = () => {
    const curSel = $('#cur');
    if (!curSel.options.length) curSel.innerHTML = CURRENCIES.map(c => `<option value="${c[0]}">${esc(c[1])} · ${esc(c[2])}</option>`).join('');
    curSel.value = S.settings.currency;
    curSel.disabled = S.readOnly;
    const box = $('#catEdit');
    const sig = S.settings.cats.map(c => c.id + c.color + c.kind).join('|');
    if (box.dataset.sig !== sig) {
      box.dataset.sig = sig;
      box.innerHTML = S.settings.cats.map(c => `<div class="crowEdit" data-c="${esc(c.id)}">` +
        `<button type="button" class="sw" aria-label="Change colour of ${esc(c.name)}"><i style="background:${c.color}"></i></button>` +
        `<input maxlength="30" aria-label="Category name" autocomplete="off"><small>${c.kind === 'income' ? 'Income' : 'Expense'}</small>` +
        `<button type="button" class="rm">Remove</button></div>`).join('');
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

  const renderNav = () => {
    document.querySelectorAll('#nav a').forEach(a => a.setAttribute('aria-current', a.getAttribute('href') === '#' + S.route ? 'page' : 'false'));
    VIEWS.forEach(v => { $('#v-' + v).hidden = v !== S.route; });
    $('#mLabel').textContent = monthName(S.ym);
    $('.month').style.visibility = S.route === 'settings' ? 'hidden' : 'visible';
    $('#fab').hidden = S.readOnly;
  };

  const renderAll = () => {
    renderNav();
    if (S.route === 'overview') renderOverview();
    else if (S.route === 'activity') renderActivity();
    else if (S.route === 'reports') renderReports();
    else if (S.route === 'budgets') renderBudgets();
    else renderSettings();
    if (!$('#sheet').hidden) renderChips();
  };


  /* ---------- reports (compare months) ---------- */
  const R = { n: 6, tx: [], ready: false, key: '', unsub: null, focus: null, wk: null };
  // 1 month mode still reads the month before, for comparison.
  const span = () => (R.n === 1 ? 2 : R.n);
  const rangeMonths = () => Array.from({ length: span() }, (_, i) => shiftYM(S.ym, i - span() + 1));
  // Subscribe only when the reports view is open and its range really changes.
  const syncRange = () => {
    if (!S.store || S.route !== 'reports') return;
    const ms = rangeMonths();
    const key = S.store.kind + ms[0] + ms[ms.length - 1];
    if (key === R.key) return;
    R.unsub && R.unsub();
    R.key = key; R.ready = false; R.tx = []; R.focus = null;
    R.unsub = S.store.onRange(ms[0], ms[ms.length - 1], (list, meta) => {
      if (R.key !== key) return;
      R.tx = list.map(normTx).filter(Boolean); R.ready = true; settled(meta);
      if (S.route === 'reports') renderReports();
    });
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

  // 1 month mode: spending and income week by week, tap a week to read it.
  const renderWeeks = F => {
    const n = daysIn(F.ym);
    const W = [[1, 7], [8, 14], [15, 21], [22, 28]].concat(n > 28 ? [[29, n]] : []).map(([a, b]) => ({ a, b, spent: 0, income: 0 }));
    R.tx.filter(t => t.month === F.ym).forEach(t => {
      const w = W[Math.min(W.length - 1, Math.floor((Number(t.date.slice(8)) - 1) / 7))];
      if (t.type === 'expense') w.spent += t.amount; else w.income += t.amount;
    });
    const nowYM = ymOf(today());
    const lastWk = F.ym < nowYM ? W.length : F.ym > nowYM ? 0 : Math.min(W.length, Math.floor((new Date().getDate() - 1) / 7) + 1);
    if (R.wk !== null && !W[R.wk]) R.wk = null;
    const top = Math.max(1, ...W.map(w => Math.max(w.spent, w.income)));
    const avg = lastWk ? W.slice(0, lastWk).reduce((x, w) => x + w.spent, 0) / lastWk : 0;
    const mo = monthName(F.ym, { month: 'short' });
    const cols = `grid-template-columns:repeat(${W.length},minmax(0,1fr))`;
    $('#rChart').innerHTML = `<div class="plot" style="${cols}">` +
      W.map((w, i) => `<button type="button" class="mcol${i === R.wk ? ' sel' : ''}" data-wk="${i}" aria-label="${esc(`${w.a} to ${w.b} ${mo}: spent ${money(w.spent)}, income ${money(w.income)}`)}">` +
        `<i class="sp" style="height:${(w.spent / top) * 100}%"></i><i class="in" style="height:${(w.income / top) * 100}%"></i></button>`).join('') +
      (avg ? `<div class="avg" style="bottom:${(avg / top) * 100}%"><span>Average week</span></div>` : '') +
      `</div><div class="mlab" style="${cols}">` + W.map((w, i) => `<span class="${i === R.wk ? 'sel' : ''}">${w.a}\u2013${w.b} ${esc(mo)}</span>`).join('') + '</div>';
    const w = R.wk !== null ? W[R.wk] : null;
    const sp = w ? w.spent : F.spent, inc = w ? w.income : F.income;
    $('#rFocus').innerHTML = `${esc(w ? `${w.a}\u2013${w.b} ${mo}` : monthName(F.ym))}: <span class="key" style="background:${w ? '#ff4f00' : '#e9eaec'}"></span>spent ${esc(money(sp))} \u00B7 ` +
      `<span class="key" style="background:#4fd39b"></span>income ${esc(money(inc))}. ${w ? 'Tap it again to see the whole month.' : 'Tap a week to look at it.'}`;
  };

  const renderReports = () => {
    document.querySelectorAll('#rangeSeg button').forEach(b => b.setAttribute('aria-pressed', String(Number(b.dataset.n) === R.n)));
    const ms = rangeMonths();
    const A = aggregate(ms);
    const nowYM = ymOf(today());
    const one = R.n === 1;
    const firstIdx = A.findIndex(a => a.spent || a.income);
    let act = firstIdx < 0 ? [] : A.slice(firstIdx);
    const fin = $('#rFinding');
    if (!R.ready) { fin.textContent = 'Loading your months…'; }
    if (one || !R.focus || !ms.includes(R.focus)) R.focus = ms[ms.length - 1];
    const fi = ms.indexOf(R.focus), F = A[fi], P = fi > 0 ? A[fi - 1] : null;
    const soFar = F.ym === nowYM ? ' so far' : '';
    if (one) act = F.spent || F.income ? [F] : [];

    // Finding
    if (R.ready) {
      if (!act.length) fin.textContent = `No entries between ${monthName(ms[0])} and ${monthName(ms[ms.length - 1])} yet.`;
      else if (F.spent && P && P.spent) {
        const up = F.spent > P.spent;
        fin.innerHTML = `You’ve spent ${esc(money(F.spent, 0))}${soFar} in ${esc(mLong(F.ym))}, <em class="${up ? '' : 'down'}">${esc(pctTxt(F.spent, P.spent))} ${up ? 'more' : 'less'}</em> than in ${esc(mLong(P.ym))}.`;
      } else if (F.spent) fin.textContent = `You’ve spent ${money(F.spent, 0)}${soFar} in ${mLong(F.ym)}. Keep logging to see how months compare.`;
      else fin.textContent = `No spending logged in ${monthName(F.ym)}.`;
    }

    if (one) renderWeeks(F);
    else {
    // Monthly chart: spent and income side by side, average spend line
    const top = Math.max(1, ...A.map(a => Math.max(a.spent, a.income)));
    const avgSpent = act.length ? act.reduce((x, a) => x + a.spent, 0) / act.length : 0;
    const cols = `grid-template-columns:repeat(${ms.length},minmax(0,1fr))`;
    $('#rChart').innerHTML = `<div class="plot" style="${cols}">` +
      A.map(a => `<button type="button" class="mcol${a.ym === R.focus ? ' sel' : ''}" data-ym="${a.ym}" aria-label="${esc(`${monthName(a.ym)}: spent ${money(a.spent)}, income ${money(a.income)}`)}">` +
        `<i class="sp" style="height:${(a.spent / top) * 100}%"></i><i class="in" style="height:${(a.income / top) * 100}%"></i></button>`).join('') +
      (avgSpent ? `<div class="avg" style="bottom:${(avgSpent / top) * 100}%"><span>Average spent</span></div>` : '') +
      `</div><div class="mlab" style="${cols}">` +
      A.map((a, i) => `<span class="${a.ym === R.focus ? 'sel' : ''}">${R.n > 6 && i % 2 && a.ym !== R.focus ? '' : esc(mShort(a.ym))}</span>`).join('') + '</div>';
    const saved = F.income - F.spent;
    $('#rFocus').innerHTML = `${esc(monthName(F.ym))}: <span class="key" style="background:#ff4f00"></span>spent ${esc(money(F.spent))} · ` +
      `<span class="key" style="background:#4fd39b"></span>income ${esc(money(F.income))} · ${saved >= 0 ? 'saved' : 'overspent'} ${esc(money(saved))}. Tap a month to look at it.`;
    }

    // Figures across the active months
    const totIn = act.reduce((x, a) => x + a.income, 0), totSp = act.reduce((x, a) => x + a.spent, 0);
    const hi = act.reduce((b, a) => (!b || a.spent > b.spent ? a : b), null);
    const lo = act.filter(a => a.ym !== nowYM).reduce((b, a) => (!b || a.spent < b.spent ? a : b), null);
    const rate = totIn ? Math.round(((totIn - totSp) / totIn) * 100) : null;
    const elapsed = F.ym < nowYM ? daysIn(F.ym) : F.ym > nowYM ? 0 : new Date().getDate();
    const fRate = F.income ? Math.round(((F.income - F.spent) / F.income) * 100) : null;
    $('#rFigs').innerHTML = (one ? [
      ['Spent', money(F.spent), ''], ['Income', money(F.income), 'pos'],
      [F.income - F.spent >= 0 ? 'Saved' : 'Overspent', signed(F.income - F.spent) + (fRate !== null ? ` (${fRate}%)` : ''), F.income - F.spent < 0 ? 'neg' : 'pos'],
      ['Daily average', money(elapsed ? F.spent / elapsed : 0), '']
    ] : [
      ['Average spent a month', act.length ? money(avgSpent) : '—', ''],
      ['Highest month', hi && hi.spent ? `${mShort(hi.ym)} · ${money(hi.spent, 0)}` : '—', ''],
      ['Lowest full month', lo ? `${mShort(lo.ym)} · ${money(lo.spent, 0)}` : '—', ''],
      [`Saved over ${act.length || R.n} ${act.length === 1 ? 'month' : 'months'}`, act.length ? signed(totIn - totSp) + (rate !== null ? ` (${rate}%)` : '') : '—', totIn - totSp < 0 ? 'neg' : 'pos']
    ]).map(([l, v, c]) => `<div class="fig"><p class="lbl">${l}</p><b class="${c}">${esc(v)}</b></div>`).join('');

    // Category change vs the month before the focused one
    $('#rChgTitle').textContent = P ? `${mLong(F.ym)} compared with ${mLong(P.ym)}` : 'Compared with last month';
    const ids = [...new Set([...Object.keys(F.byCat), ...(P ? Object.keys(P.byCat) : [])])];
    const chg = ids.map(id => ({ c: catById(id), a: F.byCat[id] || 0, b: P ? P.byCat[id] || 0 : 0 }))
      .sort((x, y) => Math.abs(y.a - y.b) - Math.abs(x.a - x.b)).slice(0, 8);
    $('#rChange').innerHTML = chg.length && P ? chg.map(({ c, a, b }) => {
      const pill = !b ? '<span class="pill up">New</span>' : !a ? '<span class="pill down">None</span>'
        : a === b ? '<span class="pill">Same</span>' : `<span class="pill ${a > b ? 'up' : 'down'}">${a > b ? '▲' : '▼'} ${esc(pctTxt(a, b))}</span>`;
      return `<div class="chg"><div class="ctop"><span class="dot" style="background:${c.color}"></span><b>${esc(c.name)}</b></div>` +
        `<span class="camt">${esc(money(a))}</span>${pill}<small>${esc(`${mShort(P.ym)}: ${money(b)}`)}</small></div>`;
    }).join('') : `<p class="empty">${R.ready ? 'Nothing to compare yet.' : 'Loading…'}</p>`;

    // Budget record against current budgets
    const budget = catsOf('expense').reduce((x, c) => x + (S.budgets[c.id] || 0), 0);
    const bBox = $('#rBudget');
    if (!budget) bBox.innerHTML = `<p class="empty">Set budgets on the Budgets tab to see which months stayed within them.</p>`;
    else if (!act.length) bBox.innerHTML = `<p class="empty">${R.ready ? 'No months to check yet.' : 'Loading…'}</p>`;
    else {
      const full = act.filter(a => a.ym !== nowYM);
      const within = full.filter(a => a.spent <= budget).length;
      const maxP = Math.max(1.2, ...act.map(a => a.spent / budget));
      const overCats = catsOf('expense').filter(c => S.budgets[c.id]).map(c => ({ c, n: full.filter(a => (a.byCat[c.id] || 0) > S.budgets[c.id]).length }))
        .filter(x => x.n).sort((x, y) => y.n - x.n);
      bBox.innerHTML = (full.length ? `<p class="sub">You stayed within your ${esc(money(budget, 0))} budget in ${within} of ${full.length} full ${full.length === 1 ? 'month' : 'months'}.</p>` : '') +
        act.map(a => {
          const p = a.spent / budget;
          return `<div class="brec"><span>${esc(mShort(a.ym))}</span><div class="cbar"><i style="width:${(p / maxP) * 100}%;background:${p > 1 ? 'var(--acc)' : 'var(--ink)'}"></i><em style="left:${(1 / maxP) * 100}%"></em></div><b class="${p > 1 ? 'over' : ''}">${Math.round(p * 100)}%</b></div>`;
        }).join('') +
        (overCats.length ? `<p class="cnote">Most often over budget: ${esc(overCats.slice(0, 3).map(x => `${x.c.name} (${x.n} ${x.n === 1 ? 'month' : 'months'})`).join(', '))}.</p>` : '') +
        `<p class="cnote">Measured against the budgets you have set now.</p>`;
    }

    $('#rTrTitle').textContent = one ? `Where your money went in ${mLong(F.ym)}` : 'Category trends';
    if (one) {
      const sh = Object.entries(F.byCat).sort((x, y) => y[1] - x[1]);
      $('#rTrends').innerHTML = sh.length ? sh.map(([id, v]) => {
        const c = catById(id), p = (v / F.spent) * 100;
        return `<div class="trend"><div class="ctop"><span class="dot" style="background:${c.color}"></span><b>${esc(c.name)}</b>` +
          `<span class="camt">${esc(money(v))} <small>${Math.round(p)}%</small></span></div><div class="cbar"><i style="width:${p}%;background:${c.color}"></i></div></div>`;
      }).join('') : `<p class="empty">${R.ready ? 'No spending in this month yet.' : 'Loading\u2026'}</p>`;
    } else {
    // Category trends: top categories by total over the range
    const totals = {};
    act.forEach(a => Object.entries(a.byCat).forEach(([id, v]) => { totals[id] = (totals[id] || 0) + v; }));
    const topCats = Object.entries(totals).sort((x, y) => y[1] - x[1]).slice(0, 6);
    $('#rTrends').innerHTML = topCats.length ? topCats.map(([id, tot]) => {
      const c = catById(id);
      const vals = A.map(a => a.byCat[id] || 0);
      const mx = Math.max(1, ...vals);
      return `<div class="trend"><div class="ctop"><span class="dot" style="background:${c.color}"></span><b>${esc(c.name)}</b>` +
        `<span class="camt">${esc(money(tot / act.length, 0))} <small>a month</small></span></div>` +
        `<div class="spark" style="${cols}" role="img" aria-label="${esc(`${c.name} by month: ${A.map(a => `${mShort(a.ym)} ${money(a.byCat[id] || 0, 0)}`).join(', ')}`)}">` +
        vals.map((v, i) => `<i class="${A[i].ym === R.focus ? 'last' : ''}" style="height:${(v / mx) * 100}%" title="${esc(`${mShort(A[i].ym)}: ${money(v)}`)}"></i>`).join('') + '</div></div>';
    }).join('') : `<p class="empty">${R.ready ? 'No spending in these months yet.' : 'Loading\u2026'}</p>`;
    }

    // Month-by-month table
    const head = ['Month', 'Income', 'Spent', 'Saved', 'Saved %'];
    $('#rTable').innerHTML = `<table class="stack"><thead><tr>${head.map(h => `<th>${h}</th>`).join('')}</tr></thead><tbody>` +
      [...A].reverse().map(a => {
        const sv = a.income - a.spent;
        const cells = [monthName(a.ym), money(a.income), money(a.spent), signed(sv), a.income ? Math.round((sv / a.income) * 100) + '%' : '—'];
        return '<tr>' + cells.map((v, i) => `<td data-l="${head[i]}" class="${i >= 3 && sv < 0 ? 'neg' : ''}">${esc(v)}</td>`).join('') + '</tr>';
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
  const sh = { edit: null, kind: 'expense', cat: null };
  const renderChips = () => {
    const cats = catsOf(sh.kind);
    if (!cats.some(c => c.id === sh.cat)) sh.cat = cats[0] ? cats[0].id : null;
    $('#fCats').innerHTML = cats.map(c => `<button type="button" data-c="${esc(c.id)}" aria-pressed="${c.id === sh.cat}"><span class="dot" style="background:${c.color}"></span>${esc(c.name)}</button>`).join('');
    document.querySelectorAll('#kindSeg button').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.k === sh.kind)));
    $('#curSym').textContent = cur()[1];
  };
  const openSheet = t => {
    sh.edit = t || null; sh.kind = t ? t.type : 'expense'; sh.cat = t ? t.cat : null;
    $('#sheetTitle').textContent = t ? 'Edit entry' : 'New entry';
    $('#fAmt').value = t ? String(t.amount) : '';
    $('#fDate').value = t ? t.date : (S.ym === ymOf(today()) ? today() : S.ym + '-01');
    $('#fNote').value = t ? t.note : '';
    $('#fDel').hidden = !t;
    $('#fErr').textContent = '';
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
    const wasEdit = !!sh.edit;
    write(S.store.saveTx(t));
    closeSheet();
    if (t.month !== S.ym) toast(`Saved in ${monthName(t.month)}`, 'Show', () => { S.ym = t.month; subMonth(); });
    else toast(wasEdit ? 'Entry updated' : 'Entry saved');
  };

  const deleteFromSheet = () => {
    const t = sh.edit;
    if (!t) return;
    write(S.store.deleteTx(t));
    closeSheet();
    toast('Entry deleted', 'Undo', () => write(S.store.saveTx(t)));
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
  const route = () => {
    const h = location.hash.slice(1);
    S.route = VIEWS.includes(h) ? h : 'overview';
    syncRange();
    if (S.route === 'settings' && noteKind === 'migrate') note('');
    renderAll();
    window.scrollTo(0, 0);
  };
  window.addEventListener('hashchange', route);
  $('#prevM').onclick = () => { S.ym = shiftYM(S.ym, -1); subMonth(); };
  $('#nextM').onclick = () => { S.ym = shiftYM(S.ym, 1); subMonth(); };
  $('#fab').onclick = () => openSheet(null);
  document.addEventListener('click', e => {
    const row = e.target.closest('.tx');
    if (row) { const t = S.tx.find(x => x.id === row.dataset.id); if (t && !S.readOnly) openSheet(t); }
  });

  $('#closeSheet').onclick = closeSheet;
  $('#sheet').addEventListener('click', e => { if (e.target.id === 'sheet') closeSheet(); });
  document.addEventListener('keydown', e => { if (e.key === 'Escape' && !$('#sheet').hidden) closeSheet(); });
  $('#kindSeg').onclick = e => { const b = e.target.closest('button'); if (b) { sh.kind = b.dataset.k; renderChips(); } };
  $('#fCats').onclick = e => { const b = e.target.closest('button'); if (b) { sh.cat = b.dataset.c; renderChips(); } };
  $('#txForm').addEventListener('submit', e => { e.preventDefault(); saveSheet(); });
  $('#fDel').onclick = deleteFromSheet;

  $('#rangeSeg').onclick = e => { const b = e.target.closest('button'); if (b) { R.n = Number(b.dataset.n); R.focus = null; R.wk = null; syncRange(); renderReports(); } };
  $('#rChart').onclick = e => {
    const b = e.target.closest('.mcol'); if (!b) return;
    if (b.dataset.wk !== undefined) { const i = Number(b.dataset.wk); R.wk = R.wk === i ? null : i; } else R.focus = b.dataset.ym;
    renderReports();
  };
  $('#rDl').onclick = () => {
    const out = $('#rDlNote');
    const ms = rangeMonths();
    const csv = reportCsv();
    const name = `expense-report-${ms[0]}-to-${ms[ms.length - 1]}.csv`;
    const copyInstead = () => {
      navigator.clipboard.writeText(csv).then(() => { out.textContent = 'Copied the report. Paste it into a spreadsheet.'; })
        .catch(() => { out.textContent = 'Downloads aren’t available here. Use Copy all entries in Settings instead.'; });
    };
    out.textContent = '';
    if (!dl) { copyInstead(); return; }
    dl.save({ filename: name, data: csv }).then(() => { out.textContent = 'Saved ' + name; })
      .catch(err => {
        const c = err && err.code;
        if (c === 'declined') out.textContent = '';
        else if (c === 'rate_limited') out.textContent = 'A save is already waiting for you. Try again in a moment.';
        else if (c === 'host_unavailable') out.textContent = 'This app can’t save files here. Open it in a browser to download, or use Copy all entries in Settings.';
        else copyInstead();
      });
  };
  $('#q').addEventListener('input', e => { S.f.q = e.target.value; renderActivity(); });
  $('#typeSeg').onclick = e => { const b = e.target.closest('button'); if (b) { S.f.type = b.dataset.t; renderActivity(); } };
  $('#catF').onchange = e => { S.f.cat = e.target.value; renderActivity(); };

  $('#budList').addEventListener('change', e => {
    const row = e.target.closest('.brow');
    if (!row || !S.store) return;
    const raw = e.target.value.replace(/[,\s]/g, '');
    const v = raw === '' ? 0 : round2(Number(raw));
    if (!isFinite(v) || v < 0) { toast('Enter a number for the budget, or leave it empty.'); e.target.value = S.budgets[row.dataset.c] || ''; return; }
    if ((S.budgets[row.dataset.c] || 0) === v) return;
    S.budgets = { ...S.budgets }; if (v > 0) S.budgets[row.dataset.c] = v; else delete S.budgets[row.dataset.c];
    write(S.store.saveBudget(row.dataset.c, v));
    renderBudgets();
  });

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
      if (!b.classList.contains('sure')) { b.classList.add('sure'); b.textContent = 'Confirm'; setTimeout(() => { b.classList.remove('sure'); b.textContent = 'Remove'; }, 4000); return; }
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
    if (!C || typeof C.use !== 'function') { attach(S.local); note('Your entries are saved in this browser only.'); return; }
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

  route();
  boot();
}
