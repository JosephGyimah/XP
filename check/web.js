const { chromium } = require('playwright-core');
const pad = n => String(n).padStart(2, '0'), now = new Date(), day = n => { const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() + n); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; };
const P = ['#ff4f00', '#2f6fed', '#0a9b6c', '#c2388f', '#d99a00'];
const cats = [['food', 'Food'], ['transport', 'Transport'], ['rent', 'Rent & bills'], ['allowance', 'Allowance', 1]].map(([id, name, k], i) => ({ id, name, kind: k ? 'income' : 'expense', color: P[i] }));
const row = (id, amount, date, type = 'expense', created = 1000) => ({ id, type, amount, cat: type === 'income' ? 'allowance' : 'food', date, month: date.slice(0, 7), note: id, created, updated: created });
const tx = {}; for (let i = 0; i < 120; i++) tx['t' + i] = row('t' + i, (850 + (i * 977) % 7400) / 100, day(-i * 4)); // goes back more than a year
for (let i = 0; i < 16; i++) tx['in' + i] = row('in' + i, 500 + i * 3.35, day(-i * 30), 'income');
const saved = { settings: { currency: 'GHS', cats, v: 1 }, budgets: { food: 600, transport: 300 }, tx };
const cedi = v => (v < 0 ? '−' : '') + 'GH₵ ' + Math.abs(v).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const addUp = T => Object.values(T).filter(t => t.date <= day(0)).reduce((a, t) => a + (t.type === 'income' ? 1 : -1) * Math.round(t.amount * 100), 0) / 100;
// A stand-in for the claude.ai account store: same calls, kept in the page's localStorage, answers a little late, refuses undefined like the real one.
const fakeCloud = seed => {
  const K = 'cloud'; if (!localStorage[K]) localStorage[K] = JSON.stringify(seed);
  const all = () => JSON.parse(localStorage[K]), subs = new Set(), later = f => setTimeout(f, 60), meta = { fromCache: false };
  const put = f => { const a = all(); f(a); localStorage[K] = JSON.stringify(a); subs.forEach(later); };
  const bad = v => v === undefined || (v && typeof v === 'object' && Object.values(v).some(bad));
  const doc = path => ({ id: path.split('/').pop(), collection: n => col(path + '/' + n, []), get: async () => snap(path),
    set: async v => { if (bad(v)) { document.title = 'UNDEFINED SAVED'; throw { code: 'invalid_argument' }; } put(a => { a[path] = v; }); }, delete: async () => put(a => { delete a[path]; }),
    onSnapshot: cb => { const f = () => subs.has(f) && cb(snap(path)); subs.add(f); later(f); return () => subs.delete(f); } });
  const snap = path => { const v = all()[path]; return { id: path.split('/').pop(), exists: !!v, data: () => v, metadata: meta }; };
  const col = (path, w) => { const q = () => { const docs = Object.keys(all()).filter(k => k.startsWith(path + '/') && !k.slice(path.length + 1).includes('/')).map(snap).filter(s => w.every(([f, op, v]) => { const x = s.data()[f]; return op === '==' ? x === v : op === '>=' ? x >= v : x <= v; })); return { docs, metadata: meta }; };
    return { doc: id => doc(path + '/' + id), where: (f, op, v) => col(path, [...w, [f, op, v]]), get: async () => q(), onSnapshot: cb => { const f = () => subs.has(f) && cb(q()); subs.add(f); later(f); return () => subs.delete(f); } }; };
  window.claude = { use: async n => n === 'db' ? { doc, collection: p => col(p, []) } : n === 'user' ? { id: async () => 'me' } : null };
};
(async () => {
  const b = await chromium.launch({ channel: 'chrome' });
  await Promise.all([['phone', 400, 860, 'light'], ['phone', 400, 860, 'dark'], ['small', 320, 600, 'light'], ['wide', 1360, 900, 'light'], ['account', 400, 860, 'light']].map(async ([size, w, h, theme]) => {
    const cloud = size === 'account', touch = size !== 'wide', say = (...x) => console.log(size, theme, ...x);
    const c = await b.newContext({ hasTouch: touch, isMobile: touch, viewport: { width: w, height: h }, colorScheme: theme, deviceScaleFactor: 1.5 });
    if (cloud) { const seed = { 'data/users/me/settings': saved.settings }; for (const [k, v] of Object.entries(tx)) seed['data/users/me/ledger/tx/' + k] = v; for (const [k, v] of Object.entries(saved.budgets)) seed['data/users/me/ledger/budgets/' + k] = { amount: v }; await c.addInitScript(fakeCloud, seed); }
    else await c.addInitScript(d => { if (!localStorage['expense-tracker.v1']) localStorage['expense-tracker.v1'] = JSON.stringify(d); }, saved);
    const p = await c.newPage(); p.setDefaultTimeout(8000); p.on('pageerror', e => say('BAD  ERROR', e.message));
    const eq = (what, got, want) => say(got === want ? 'ok  ' : 'BAD ', what, got === want ? '' : `got "${got}", want "${want}"`);
    const press = s => touch ? p.tap(s) : p.click(s), wait = () => p.waitForTimeout(cloud ? 750 : 650), txt = async s => (await p.textContent(s)).replace(/\u00a0/g, ' ').trim();
    const read = () => p.evaluate(cloud => { if (!cloud) return JSON.parse(localStorage['expense-tracker.v1']); const a = JSON.parse(localStorage.cloud), o = { settings: a['data/users/me/settings'], budgets: {}, tx: {} }; for (const [k, v] of Object.entries(a)) { const id = k.split('/').pop(); if (k.includes('/tx/')) o.tx[id] = v; if (k.includes('/budgets/')) o.budgets[id] = v.amount; } return o; }, cloud);
    let n = 0; const shot = async name => { await p.waitForTimeout(500); await p.screenshot({ path: `got/${size}-${theme}-${pad(++n)}-${name}.jpg`, quality: 85, type: 'jpeg' });
      const o = await p.evaluate(() => { const r = [], e = document.querySelector('#balNow'); if (Math.max(document.documentElement.scrollWidth - innerWidth, ...[...document.querySelectorAll('.page:not([hidden])')].map(e => { const bigs = [...e.querySelectorAll('.big')], was = bigs.map(b => b.style.overflow); bigs.forEach(b => { b.style.overflow = 'hidden'; }); const o = e.scrollWidth - e.clientWidth; bigs.forEach((b, i) => { b.style.overflow = was[i]; }); return o; })) > 0) r.push('sideways scroll'); if (e.offsetParent && e.scrollWidth > e.clientWidth + 1) r.push('balance cut'); if (e.offsetParent && e.offsetHeight > 40) r.push('balance wraps'); return r.join(); }); if (o) say('BAD  layout', name, o); };
    const is = async (what, want) => { await wait(); eq(what, await txt('#balNow'), cedi(want)); };
    const same = async what => { const d = await read(); eq(what, JSON.stringify([Object.entries(d.tx).sort(), d.budgets]), JSON.stringify([Object.entries(tx).sort(), saved.budgets])); };
    const type = async (v, enter) => { await press('#rBal'); await p.waitForTimeout(80); await p.keyboard.press('ControlOrMeta+A'); await p.keyboard.type(v); if (enter) await p.keyboard.press('Enter'); else await press('#budForm .primary'); };
    const add = async (amount, kind, date, note) => { await press('#fab'); if (kind === 'income') { await press('#kindSeg [data-k=income]'); await press('#fCats [data-c=allowance]'); } else await press('#fCats [data-c=food]'); await p.fill('#fAmt', String(amount)); if (date) await p.fill('#fDate', date); await p.fill('#fNote', note || 'new'); await press('#fSave'); };
    try {
      await p.goto('http://localhost:8123/#reports'); await p.waitForTimeout(700);
      await same('old entries and budgets untouched on opening'); await is('not set: same as adding up every entry', addUp(tx)); eq('hint', await p.isVisible('#balHint'), true); await shot('not-set');
      for (const v of ['cats', 'days', 'pace']) { await press(`#rSeg [data-v=${v}]`); await is('same on ' + v, addUp(tx)); await shot('not-set-' + v); }
      const pm = await p.evaluate(() => document.querySelector('#p-overview .month select').options[1].value), tm = await p.inputValue('#p-overview .month select'); await p.selectOption('#p-overview .month select', pm); await is('same when last month shows', addUp(tx)); await p.selectOption('#p-overview .month select', tm); await press('#rSeg [data-v=months]');
      await press('#rBal'); eq('sheet', [await txt('#budTitle'), await txt('#budLbl'), await p.inputValue('#budAmt')].join('|'), 'Account balance|What you have now|'); eq('nothing to remove yet', await p.isVisible('#budDel'), false); await shot('sheet');
      await press('#budForm .primary'); eq('empty refused', await txt('#budErr'), 'Enter an amount.'); await p.fill('#budAmt', 'abc'); await press('#budForm .primary'); eq('words refused', await txt('#budErr'), 'Enter an amount.'); await press('#budClose'); await is('closing changes nothing', addUp(tx));
      await type('500'); await is('shows what was typed', 500); eq('hint gone', await p.isVisible('#balHint'), false); await same('setting it touched no entry or budget'); await shot('set');
      await add(45.5); await is('money out comes off', 454.5); await shot('after-entry'); await add(100, 'income'); await is('money in goes on', 554.5);
      await add(7, 'expense', day(-1), 'forgot'); await is('dated before it was set: no change', 554.5); await add(9, 'expense', day(1), 'planned'); await is('dated tomorrow: waits for its day', 554.5);
      // edit, delete, undo in Activity
      await p.evaluate(() => { location.hash = '#activity'; }); await p.selectOption('#p-overview .month select', day(0).slice(0, 7)); await wait(); const id = Object.values((await read()).tx).find(t => t.amount === 45.5).id;
      await press(`.tx[data-id="${id}"]`); await p.fill('#fAmt', '50'); await press('#fSave'); await press('#nav a[href="#reports"]'); await is('editing moves it', 550);
      await press('#nav a[href="#activity"]'); await press(`.tx[data-id="${id}"]`); await press('#fDel'); await press('#nav a[href="#reports"]'); await is('deleting gives it back', 600); await press('#toastBtn'); await is('undo takes it off', 550);
      { const d = await read(), mine = Object.values(d.tx).filter(t => !tx[t.id] && t.date >= day(0)); eq('same as adding up the new entries by hand', await txt('#balNow'), cedi(500 + addUp(mine))); eq('sync and CSV: nothing else in the entries', Object.keys(Object.values(d.tx).pop()).sort().join(), Object.keys(tx.t0).sort().join()); }
      await p.reload(); await p.waitForTimeout(700); await is('still there after opening again', 550);
      await press('#rBal'); eq('opens with the balance now', await p.inputValue('#budAmt'), '550'); eq('can be removed', await p.isVisible('#budDel'), true); await shot('sheet-set'); await press('#budDel'); await is('removed: back to every entry', addUp((await read()).tx)); eq('hint back', await p.isVisible('#balHint'), true); await press('#toastBtn'); await is('undo', 550);
      // the other sheets still work, and don't touch the balance setting
      await p.evaluate(() => { location.hash = '#budgets'; }); await wait(); await press('#budList [data-c=food]'); eq('budget sheet is itself again', [await txt('#budTitle'), await txt('#budLbl'), await p.inputValue('#budAmt')].join('|'), 'Food budget|Each month|600'); await p.fill('#budAmt', '650'); await press('#budForm .primary'); await wait(); eq('budget saved', (await read()).budgets.food, 650);
      await p.evaluate(() => { location.hash = '#settings'; }); await wait(); await p.selectOption('#cur', 'USD'); await wait(); await p.evaluate(() => { location.hash = '#reports'; }); await wait(); eq('other settings keep the balance', await txt('#balNow'), '$ 550.00'); await p.evaluate(() => { location.hash = '#settings'; }); await p.selectOption('#cur', 'GHS'); await p.evaluate(() => { location.hash = '#reports'; });
      await type('1,234,567.89', true); await is('large, with commas and Enter', 1234567.89); await shot('large'); await add(.1); await is('to the pesewa', 1234567.79);
      await type('0'); await is('zero is allowed', 0); await add(25); await is('below zero', -25); eq('shown as a warning', await p.evaluate(() => document.querySelector('#balNow').classList.contains('over')), true); await shot('below-zero');
      await press('#rBal'); eq('below zero opens empty', await p.inputValue('#budAmt'), ''); await press('#budClose');
      // tomorrow comes: the planned entry now counts, on top of a balance typed today
      await type('100'); await is('typed again shows exactly that', 100); await p.clock.setFixedTime(new Date(Date.now() + 864e5)); await p.reload(); await p.waitForTimeout(700); await is('the planned entry comes off on its day', 91);
      eq('nothing broken was saved', await p.evaluate(() => document.title), 'Expense tracker');
      { const d = await read(); eq('every old entry is still the same', Object.keys(tx).every(k => JSON.stringify(d.tx[k]) === JSON.stringify(tx[k])), true); }
      say('done');
    } catch (e) { say('BAD  stopped:', e.message.split('\n').slice(0, 3).join(' ')); await shot('stopped'); }
    await c.close();
  }));
  await b.close(); console.log('ALL DONE');
})().catch(e => { console.log('BAD FAILED', e.message); process.exit(1); });
