const { chromium } = require('playwright-core');
const pad = n => String(n).padStart(2, '0'), now = new Date(), YM = now.getFullYear() + '-' + pad(now.getMonth() + 1), T = now.getDate();
const P = ['#ff4f00', '#2f6fed', '#0a9b6c', '#c2388f', '#d99a00', '#7a4fe0', '#00a3b8', '#e0533d', '#6b8a1f', '#8a5a3c', '#5a6578', '#e07cb0'];
const cats = [['food', 'Food'], ['transport', 'Transport'], ['data', 'Data & airtime'], ['rent', 'Rent & bills'], ['school', 'School'], ['shopping', 'Shopping'], ['health', 'Health'], ['fun', 'Fun & games'], ['other', 'Other'], ['cgym', 'Gym'], ['allowance', 'Allowance', 1], ['work', 'Work & gigs', 1]].map(([id, name, k], i) => ({ id, name, kind: k ? 'income' : 'expense', color: P[i % 12] }));
const row = (id, amount, cat, ym, day, type = 'expense') => ({ id, type, amount, cat, date: `${ym}-${pad(day)}`, month: ym, note: '', created: 0, updated: 0 });
const full = () => { const tx = {}, c = ['food', 'transport', 'data', 'food', 'shopping', 'fun', 'rent', 'cgym', 'food', 'goneCat'];
  for (let m = 0; m < 6; m++) { const f = new Date(now.getFullYear(), now.getMonth() - m, 1), ym = f.getFullYear() + '-' + pad(f.getMonth() + 1);
    for (let i = 0; i < 26; i++) { const id = `t${m}x${i}`; tx[id] = row(id, (850 + (i * 977 + m * 1313) % 7400) / 100, c[(i * 7 + m) % 10], ym, 1 + (i * 7 + m * 3) % (m ? 28 : T)); }
    tx['in' + m] = row('in' + m, 1500 + m * 90, 'allowance', ym, 1, 'income'); } return tx; };
const B = { food: 600, transport: 300, data: 120, rent: 450, shopping: 200 };
const sets = {
  full: { budgets: B, tx: full() },
  over: { budgets: { food: 100, rent: 50 }, tx: full() },
  large: { budgets: { rent: 9000000 }, tx: { ...full(), big: row('big', 12345678.9, 'rent', YM, 2) } },
  two: { budgets: {}, tx: { a: row('a', 12.5, 'food', YM, T), b: row('b', .4, 'goneCat', YM, T) } },
  one: { budgets: B, tx: { a: row('a', 20, 'food', YM, 1) } },
  empty: { budgets: {}, tx: {} }
};
const cedi = (v, n = 2) => 'GH₵ ' + Math.abs(v).toLocaleString(undefined, { minimumFractionDigits: n, maximumFractionDigits: n });
(async () => {
  const b = await chromium.launch({ channel: 'chrome' });
  const jobs = []; for (const s of Object.keys(sets)) for (const [size, w, h, theme] of [['phone', 400, 860, 'light'], ['phone', 400, 860, 'dark'], ['small', 320, 600, 'light'], ['wide', 1360, 900, 'light']]) if (size === 'phone' || ['full', 'large'].includes(s)) jobs.push([s, size, w, h, theme]);
  await Promise.all(jobs.map(async ([set, size, w, h, theme]) => {
    const data = { settings: { currency: 'GHS', cats, v: 1 }, ...sets[set] }, touch = size !== 'wide', say = (...x) => console.log(set, size, theme, ...x);
    const c = await b.newContext({ hasTouch: touch, isMobile: touch, viewport: { width: w, height: h }, colorScheme: theme, deviceScaleFactor: 1.5 });
    await c.addInitScript(d => { if (!localStorage['expense-tracker.v1']) localStorage['expense-tracker.v1'] = JSON.stringify(d); }, data);
    const p = await c.newPage(); p.setDefaultTimeout(8000); p.on('pageerror', e => say('BAD  ERROR', e.message));
    const eq = (what, got, want) => say(got === want ? 'ok  ' : 'BAD ', what, got === want ? '' : `got "${got}", want "${want}"`);
    const txt = async s => (await p.textContent(s)).replace(/\u00a0/g, ' ').trim(), press = s => touch ? p.tap(s) : p.click(s);
    const shot = async n => { await p.waitForTimeout(500); await p.screenshot({ path: `got/charts/${set}-${size}-${theme}-${n}.jpg`, quality: 85, type: 'jpeg', fullPage: false });
      const o = await p.evaluate(() => { const r = [Math.max(document.documentElement.scrollWidth - innerWidth, ...[...document.querySelectorAll('.page:not([hidden])')].map(e => { const bigs = [...e.querySelectorAll('.big')], was = bigs.map(b => b.style.overflow); bigs.forEach(b => { b.style.overflow = 'hidden'; }); const o = e.scrollWidth - e.clientWidth; bigs.forEach((b, i) => { b.style.overflow = was[i]; }); return o; }))]; document.querySelectorAll('#rSeg button,.part b,.part span,#rBig,#rPair b,#rLbl,#rVs').forEach(e => { if (e.scrollWidth > e.clientWidth + 1 && getComputedStyle(e).display !== 'inline') r.push(e.textContent + ' cut'); }); const big = document.querySelector('#rBig'); if (big.offsetHeight > parseFloat(getComputedStyle(big).fontSize) * 1.6) r.push('big wraps'); return r; });
      if (o[0] > 0 || o.length > 1) say('BAD  layout', n, o.join(' | ')); };
    // the same figures, added up again from the saved entries
    const L = Object.values(data.tx).filter(t => t.type === 'expense'), sum = f => L.filter(f).reduce((a, t) => a + Math.round(t.amount * 100), 0) / 100;
    const check = async (v, ym) => {
      const days = new Date(+ym.slice(0, 4), +ym.slice(5), 0).getDate(), end = ym === YM ? T : days, day = t => +t.date.slice(8), all = sum(t => t.month === ym);
      if (!all && v !== 'months' ) { if (v !== 'pace' || !L.length) { eq('empty ' + v, await txt('#rChart'), 'Add money out and the chart fills in.'); return; } }
      if (v === 'months') { eq('months total', await txt('#rBig'), cedi(all)); return; }
      if (v === 'cats') {
        const key = t => cats.some(c => c.id === t.cat) ? t.cat : '', ids = [...new Set(L.filter(t => t.month === ym).map(key))].map(k => [k, sum(t => t.month === ym && key(t) === k)]).sort((a, b) => b[1] - a[1]);
        eq('top category', await txt('#rBig'), cedi(ids[0][1])); eq('share', await txt('#rVs'), Math.round(ids[0][1] / all * 100) + '% of ' + new Date(+ym.slice(0, 4), +ym.slice(5) - 1).toLocaleDateString(undefined, ym.slice(0, 4) === YM.slice(0, 4) ? { month: 'long' } : { month: 'long', year: 'numeric' }));
        const got = await p.$$eval('.part', r => r.map(x => x.querySelector('span:not(.tile)').textContent)); const n = ids.length > 6 ? 5 : ids.length;
        eq('rows', got.map(x => x.replace(/\u00a0/g, ' ')).join(), ids.slice(0, n).map(x => x[1] < 10 ? cedi(x[1]) : x[1] < 1e6 ? cedi(x[1], 0) : 'GH₵ 12.3M').join());
        const w2 = await p.$$eval('.split button', r => { const a = r.map(x => x.getBoundingClientRect().width), s = a.reduce((x, y) => x + y); return a.map(x => x / s); });
        eq('tube widths', w2.slice(0, n).every((x, i) => Math.abs(x - ids[i][1] / all) < (set === 'large' ? .1 : .025)), true);
      }
      if (v === 'days') {
        const per = Array.from({ length: days }, (_, i) => sum(t => t.month === ym && day(t) === i + 1)), from = L.some(t => t.month < ym) || Object.values(data.tx).some(t => t.month < ym) ? 1 : Math.min(...L.map(day)), seen = per.slice(from - 1, end);
        eq('biggest day', await txt('#rBig'), cedi(Math.max(...per))); eq('no-spend and average', await txt('#rPair'), `No-spend days${seen.filter(x => !x).length} of ${seen.length}Average day${cedi(all / seen.length)}`);
        const lab = await p.$$eval('.cal button', r => r.map(x => x.getAttribute('aria-label').split(': ')[1].replace(/\u00a0/g, ' '))); eq('every day in the calendar', lab.join(), per.map(x => cedi(x)).join());
        const col = await p.$$eval('.cal button', r => [...r].findIndex(x => x.textContent === '1') && getComputedStyle(r[0]) && Math.round((r[0].getBoundingClientRect().left - r[0].parentNode.getBoundingClientRect().left) / (r[0].parentNode.getBoundingClientRect().width / 7)) || Math.round((r[0].getBoundingClientRect().left - r[0].parentNode.getBoundingClientRect().left) / (r[0].parentNode.getBoundingClientRect().width / 7))); eq('month starts on the right weekday', col, (new Date(+ym.slice(0, 4), +ym.slice(5) - 1, 1).getDay() + 6) % 7);
      }
      if (v === 'pace') {
        const pd = new Date(+ym.slice(0, 4), +ym.slice(5) - 2, 1), pm = pd.getFullYear() + '-' + pad(pd.getMonth() + 1), pn = Math.min(end, new Date(pd.getFullYear(), pd.getMonth() + 1, 0).getDate()), was = sum(t => t.month === pm && day(t) <= pn), bud = Object.values(data.budgets).reduce((a, x) => a + x, 0);
        eq('pace total', await txt('#rBig'), cedi(all)); if (sum(t => t.month === pm)) { eq('compared', (await txt('#rVs')).startsWith(`${cedi(all - was, 0)} ${all > was ? 'more' : 'less'} than by`), true); eq('last month by then', (await txt('#rPair')).includes(cedi(was)), true); } if (bud) eq('budget', (await txt('#rPair')).endsWith('Budget' + cedi(bud)), true);
      }
    };
    try {
      await p.goto('http://localhost:8123/#reports'); await p.waitForTimeout(500); await check('months', YM); await shot('1-months');
      for (const [i, v] of ['cats', 'days', 'pace'].entries()) { await press(`#rSeg [data-v=${v}]`); await p.waitForTimeout(200); await check(v, YM); await shot(`${i + 2}-${v}`); }
      if (set === 'full') {
        // tap, drag, arrow keys
        const X = d => p.evaluate(d => { const r = document.querySelector('.pace').getBoundingClientRect(); return [r.left + r.width * d, r.top + r.height / 2]; }, d), n = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate(), upto = d => cedi(sum(t => t.month === YM && +t.date.slice(8) <= d));
        let [x, y] = await X(10 / n), [x2] = await X(4 / n);
        if (touch) { const cdp = await c.newCDPSession(p); const t = (type, x) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: x === undefined ? [] : [{ x, y }] });
          await t('touchStart', x); await t('touchEnd'); await p.waitForTimeout(100); eq('tap day 10', await txt('#rBig'), upto(10)); await shot('5-pace-tapped');
          await t('touchStart', x); for (let k = 1; k <= 6; k++) await t('touchMove', x + (x2 - x) * k / 6); await t('touchEnd'); await p.waitForTimeout(100); eq('drag to day 4', await txt('#rBig'), upto(4)); }
        else { await p.mouse.move(x, y); await p.waitForTimeout(100); eq('mouse over day 10', await txt('#rBig'), upto(10)); }
        await p.focus('.pace'); const at = +await p.getAttribute('.pace', 'aria-valuenow'); await p.keyboard.press('ArrowRight'); await p.keyboard.press('ArrowRight'); eq('arrow keys', await txt('#rBig'), upto(at + 2)); await p.keyboard.press('End'); eq('End key', await txt('#rBig'), upto(T));
        await press('#rSeg [data-v=days]'); await press('[data-day="3"]'); eq('tap a day', await txt('#rBig'), cedi(sum(t => t.month === YM && +t.date.slice(8) === 3))); eq('says which', (await txt('#rLbl')).includes('3'), true); await press('[data-day="3"]'); eq('tap again', (await txt('#rLbl')).startsWith('Biggest day'), true);
        await press('#rSeg [data-v=cats]'); await press('.part >> nth=1'); const nm = await txt('.part >> nth=1 >> b'); eq('tap a row', await txt('#rLbl'), 'Spent on ' + nm); await shot('6-cat-tapped'); await press('.split button >> nth=1'); eq('tap the part again', (await txt('#rLbl')).startsWith('Most went to'), true);
        if (await p.locator('#rChart .quiet').count()) { const c0 = await p.locator('.part').count(); await press('#rChart .quiet'); eq('show more rows', await p.locator('.part').count() > c0, true); await shot('7-cat-all'); }
        // another month, then every month choice
        const pm = await p.evaluate(() => document.querySelector('#p-overview .month select').options[1].value); await p.selectOption('#p-overview .month select', pm); await p.waitForTimeout(200);
        for (const v of ['cats', 'days', 'pace']) { await press(`#rSeg [data-v=${v}]`); await p.waitForTimeout(100); await check(v, pm); await shot('8-last-month-' + v); }
        await p.selectOption('#p-overview .month select', YM); await press('#rSeg [data-v=months]'); for (const n of ['3', '12', '6']) { await p.selectOption('#range', n); await p.waitForTimeout(150); eq('bars', await p.locator('.mcol').count(), +n); await check('months', YM); }
        await press('.mcol >> nth=2'); eq('tap a bar', (await txt('#rVs')).includes('than'), true); await press('#rToggle'); eq('details', await p.isVisible('#rTable table'), true); await p.screenshot({ path: `got/charts/${set}-${size}-${theme}-9-more.jpg`, quality: 80, type: 'jpeg', fullPage: false });
        const after = await p.evaluate(() => JSON.parse(localStorage['expense-tracker.v1'])); eq('entries untouched', JSON.stringify([after.tx, after.budgets]), JSON.stringify([data.tx, data.budgets]));
        for (const v of ['overview', 'activity', 'budgets']) { await press(`#nav a[href="#${v}"]`); await p.waitForTimeout(100); eq(v + ' opens', await p.isVisible('#v-' + v), true); }
      }
      say('done');
    } catch (e) { say('BAD  stopped:', e.message.split('\n').slice(0, 3).join(' ')); await shot('stopped'); }
    await c.close();
  }));
  await b.close(); console.log('ALL DONE');
})().catch(e => { console.log('BAD FAILED', e.message); process.exit(1); });
