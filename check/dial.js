const { chromium } = require('playwright-core'); const fs = require('fs');
const pad = n => String(n).padStart(2, '0'), now = new Date(), YM = `${now.getFullYear()}-${pad(now.getMonth() + 1)}`, T = `${YM}-${pad(now.getDate())}`, LD = new Date(now.getFullYear(), now.getMonth(), 0), LM = `${LD.getFullYear()}-${pad(LD.getMonth() + 1)}`;
const P = ['#ff4f00', '#2f6fed', '#0a9b6c', '#c2388f'], cats = [['food', 'Food'], ['transport', 'Transport'], ['rent', 'Rent & bills'], ['allowance', 'Allowance', 1]].map(([id, name, k], i) => ({ id, name, kind: k ? 'income' : 'expense', color: P[i] }));
const row = (id, amount, cat, date, type = 'expense') => ({ id, type, amount, cat, date, month: date.slice(0, 7), note: '', created: 1, updated: 1 });
const list = (...r) => Object.fromEntries(r.map((x, i) => ['t' + i, row('t' + i, ...x)]));
const D1 = YM + '-01', base = [[500, 'allowance', D1, 'income'], [30, 'food', LM + '-05']];
const sets = {
  some: { budgets: { food: 600, transport: 300, rent: 450 }, tx: list(...base, [310.4, 'food', D1], [120.35, 'transport', T], [402.11, 'rent', D1], [195, 'gone', T]) }, // 76%, one in a category that no longer exists
  over: { budgets: { food: 100, rent: 50 }, tx: list(...base, [120.55, 'food', D1], [61, 'rent', T]) },
  justover: { budgets: { food: 1000 }, tx: list(...base, [1000.01, 'food', D1]) },
  almost: { budgets: { food: 1000 }, tx: list(...base, [999.99, 'food', D1]) },
  exact: { budgets: { food: 60.3 }, tx: list(...base, [20.1, 'food', D1], [40.2, 'food', T]) },
  tiny: { budgets: { food: 1000 }, tx: list(...base, [1.5, 'food', T]) },
  zero: { budgets: { food: 1000 }, tx: list(...base) },
  large: { budgets: { food: 98765432 }, tx: list(...base, [12345678.9, 'food', T]) },
  hugeover: { budgets: { food: 10 }, tx: list(...base, [1234567.89, 'food', T]) },
  nobudget: { budgets: {}, tx: list(...base, [20, 'food', T]) }
};
const cedi = (v, n = 2) => 'GH₵ ' + Math.abs(v).toLocaleString(undefined, { minimumFractionDigits: n, maximumFractionDigits: n });
// worked out again from the saved entries, in whole pesewas
const want = (d, ym) => {
  const s = Object.values(d.tx).filter(t => t.type === 'expense' && t.month === ym).reduce((a, t) => a + Math.round(t.amount * 100), 0), b = Object.values(d.budgets).reduce((a, x) => a + Math.round(x * 100), 0), p = s * 100 / b, left = b - s;
  const text = s === 0 ? '0%' : p < 1 ? '<1%' : p > 999.5 ? '>999%' : (left > 0 && Math.round(p) >= 100 ? 99 : left < 0 && Math.round(p) <= 100 ? 101 : Math.round(p)) + '%';
  let bars = 0; for (let i = 0; i < 21; i++) if (s > 0 && i * b <= 20 * s) bars++;
  return { s: s / 100, b: b / 100, text, bars, over: left < 0, line: (Math.abs(left) < 1e8 ? cedi(left / 100, Math.abs(left) < 1e6 ? 2 : 0) : 'GH₵ ' + (Math.abs(left) / 1e8).toFixed(1).replace('.0', '') + 'M') + (left < 0 ? ' over' : ' left'), left: left / 100, turn: Math.min(1, s / b) * 180 };
};
const cloudSrc = fs.readFileSync(__dirname + '/web.js', 'utf8').match(/const fakeCloud = ([\s\S]*?\n});/)[1];
(async () => {
  const b = await chromium.launch({ channel: 'chrome' }), jobs = [];
  for (const s of Object.keys(sets)) for (const v of [['phone', 400, 860, 'light'], ['phone', 400, 860, 'dark'], ['small', 320, 600, 'light'], ['wide', 1360, 900, 'light']]) if (v[0] !== 'wide' || s === 'some') jobs.push([s, ...v]);
  jobs.push(['some', 'account', 400, 860, 'light']);
  const one = async ([set, size, w, h, theme]) => {
    const data = { settings: { currency: 'GHS', cats, v: 1 }, ...sets[set] }, cloud = size === 'account', touch = size !== 'wide', say = (...x) => console.log(set, size, theme, ...x);
    const c = await b.newContext({ hasTouch: touch, isMobile: touch, viewport: { width: w, height: h }, colorScheme: theme, deviceScaleFactor: 2 });
    if (cloud) { const seed = { 'data/users/me/settings': data.settings }; for (const [k, v] of Object.entries(data.tx)) seed['data/users/me/ledger/tx/' + k] = v; for (const [k, v] of Object.entries(data.budgets)) seed['data/users/me/ledger/budgets/' + k] = { amount: v }; await c.addInitScript(`(${cloudSrc})(${JSON.stringify(seed)})`); }
    else await c.addInitScript(d => { if (!localStorage['expense-tracker.v1']) localStorage['expense-tracker.v1'] = JSON.stringify(d); }, data);
    const p = await c.newPage(); p.setDefaultTimeout(8000); p.on('pageerror', e => say('BAD  ERROR', e.message));
    const eq = (what, got, w2) => say(got === w2 ? 'ok  ' : 'BAD ', what, got === w2 ? '' : `got "${got}", want "${w2}"`);
    const press = s => touch ? p.tap(s) : p.click(s), txt = async s => (await p.textContent(s)).replace(/\u00a0/g, ' ').trim(), wait = (n = 1100) => p.waitForTimeout(n);
    const read = () => p.evaluate(cloud => { if (!cloud) return JSON.parse(localStorage['expense-tracker.v1']); const a = JSON.parse(localStorage.cloud), o = { settings: a['data/users/me/settings'], budgets: {}, tx: {} }; for (const [k, v] of Object.entries(a)) { const id = k.split('/').pop(); if (k.includes('/tx/')) o.tx[id] = v; if (k.includes('/budgets/')) o.budgets[id] = v.amount; } return o; }, cloud);
    const shot = async n => { await p.waitForTimeout(150); await p.screenshot({ path: `got/dial/${set}-${size}-${theme}-${n}.jpg`, quality: 88, type: 'jpeg' }); const o = await p.evaluate(() => document.documentElement.scrollWidth - innerWidth); if (o > 0) say('BAD  sideways scroll', n); };
    const go = async v => { await press(`#nav a[href="#${v}"]`); await wait(200); };
    const check = async (page, ym, why = '') => {
      await wait(); const W = want(await read(), ym), box = page === 'home' ? '#ovDial' : '#budDial', n = `${page} ${why}`;
      eq(n + 'percent', await txt(box + ' b'), W.text); eq(n + 'line', await txt(box + ' span'), W.line); eq(n + 'bars filled', await p.locator(box + ' .on').count(), W.bars); eq(n + 'spoken', (await p.getAttribute(box, 'aria-label')).replace(/\u00a0/g, ' '), `${W.text} of the budget used, ${W.line}`);
      eq(n + 'top line', await txt(page === 'home' ? '#v-overview .lbl' : '#budOf'), page === 'home' ? 'Spent' + cedi(W.s) : 'Budget' + cedi(W.b, 0));
      const g = await p.evaluate(box => {
        const el = document.querySelector(box), r = el.getBoundingClientRect(), k = r.width / 200, cx = r.left + 100 * k, cy = r.top + 100 * k, m = new DOMMatrix(getComputedStyle(el.querySelector('.hand')).transform);
        let far = 0; el.querySelectorAll('b,span').forEach(e => { const a = document.createRange(); a.selectNodeContents(e); const q = a.getBoundingClientRect(), pad2 = e.tagName === 'B' ? q.height * .16 : 2; for (const x of [q.left, q.right]) far = Math.max(far, Math.hypot(x - cx, Math.max(0, cy - q.top - pad2)) / k); });
        const f = el.closest('.box').querySelector('.flip').getBoundingClientRect(), l = el.closest('.box').querySelector('.lbl'), lr = document.createRange(); lr.selectNodeContents(l);
        return { turn: Math.atan2(m.b, m.a) * 180 / Math.PI, far, hit: lr.getBoundingClientRect().right > f.left + 8, inside: r.left >= 0 && r.right <= innerWidth };
      }, box);
      eq(n + 'pointer', Math.abs(((g.turn + 360) % 360) - W.turn) < .6, true); if (g.far > 60.2) say('BAD ', n, 'text touches the arc', g.far.toFixed(1)); if (g.hit) say('BAD ', n, 'top line runs under the button'); eq(n + 'in the screen', g.inside, true);
      if (W.over !== await p.evaluate(b => document.querySelector(b).classList.contains('full'), box)) say('BAD ', n, 'over colour');
    };
    try {
      await p.goto('http://localhost:8123/'); await wait(700); const first = JSON.stringify([data.tx, data.budgets]);
      eq('starts on the view people know', await p.isVisible('#spentBig') && !await p.isVisible('#ovDial'), true); await shot('1-home-before');
      if (set === 'nobudget') { eq('no budget: no button', await p.isVisible('.flip[data-dial=home]'), false); await go('budgets'); eq('no budget: no card', await p.isVisible('#budTop'), false); say('done'); await c.close(); return; }
      const big = await p.evaluate(() => { const a = document.querySelector('#spentBig'), r = document.createRange(); r.selectNodeContents(a); const q = r.getBoundingClientRect(), i = document.querySelector('.flip .ico').getBoundingClientRect(); return q.right > i.left && q.top + q.height * .14 < i.bottom; }); if (big) say('BAD  big amount under the button');
      eq('button says', await p.getAttribute('.flip[data-dial=home]', 'aria-label'), 'Show the dial'); await press('.flip[data-dial=home]'); await wait(120); await shot('2-home-filling'); await check('home', YM); await shot('3-home-dial'); eq('old view hidden', await p.isVisible('#ovSum'), false);
      await go('budgets'); eq('each page has its own choice', await p.isVisible('#budBig') && !await p.isVisible('#budDial'), true); await shot('4-budgets-before'); if (await p.isVisible('#budDay')) eq('daily figure lines up as before', await p.evaluate(() => { const l = s => { const r = document.createRange(); r.selectNodeContents(document.querySelector(s)); return r.getBoundingClientRect(); }; return Math.abs(l('#budDay').left - l('#budOf').left) < 2 && l('#budDay').top - document.querySelector('#budBig').getBoundingClientRect().bottom < 6; }), true); const listWas = await txt('#budList'); await press('.flip[data-dial=budgets]'); await check('budgets', YM); await shot('5-budgets-dial'); eq('list unchanged', await txt('#budList'), listWas);
      { const W = want(await read(), YM), n = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate() - now.getDate() + 1; eq('a day', await p.isVisible('#budDay') ? await txt('#budDay') : '', W.left > 0 ? cedi(W.left / n) + ' a day until the month ends' : ''); }
      { const d = await read(); eq('entries and budgets untouched', JSON.stringify([d.tx, d.budgets]), first); }
      if (set === 'some') {
        await p.reload(); await wait(700); eq('still chosen after opening again', await p.isVisible('#budDial'), true); await check('budgets', YM, 'reopened '); await go('overview'); await check('home', YM, 'reopened ');
        await p.selectOption('#month', LM); await check('home', LM, 'last month '); await go('budgets'); await check('budgets', LM, 'last month '); eq('no daily figure for a past month', await p.isVisible('#budDay'), false); await p.selectOption('#month', YM);
        await go('overview'); await press('#fab'); await press('#fCats [data-c=food]'); await p.fill('#fAmt', '250.5'); await press('#fSave'); await check('home', YM, 'after an entry '); await wait(300); await shot('6-after-entry');
        await go('budgets'); await press('#budList [data-c=food]'); await p.fill('#budAmt', '100'); await press('#budForm .primary'); await check('budgets', YM, 'smaller budget '); await shot('7-smaller-budget');
        await p.evaluate(() => { location.hash = '#settings'; }); await wait(200); await p.selectOption('#cur', 'USD'); await p.evaluate(() => { location.hash = '#budgets'; }); await wait(400); eq('other settings keep the choice', (await txt('#budDial span')).startsWith('$ '), true);
        await press('#budList [data-c=food]'); await press('#budDel'); await wait(300); for (const k of ['transport', 'rent']) { await press(`#budList [data-c=${k}]`); await press('#budDel'); await wait(300); } eq('last budget removed: card goes', await p.isVisible('#budTop'), false); await go('overview'); eq('and Home shows the amount', await p.isVisible('#spentBig') && !await p.isVisible('.flip[data-dial=home]'), true); eq('no leftover in the label', await txt('#v-overview .lbl'), 'Spent');
        await press('#toastBtn'); await wait(400); eq('budget back: dial back', await p.isVisible('#ovDial'), true);
        for (const v of ['activity', 'reports', 'budgets']) { await go(v); eq(v + ' opens', await p.isVisible('#v-' + v), true); }
        await go('overview'); await p.focus('.flip[data-dial=home]'); await p.keyboard.press('Enter'); await wait(300); eq('back to the amount, from the keyboard', await p.isVisible('#spentBig') && !await p.isVisible('#ovDial'), true); await shot('8-home-back');
        await go('budgets'); await press('.flip[data-dial=budgets]'); await wait(300); eq('budgets back too', await p.isVisible('#budBig') && !await p.isVisible('#budDial'), true); await p.reload(); await wait(600); eq('and it stays so', await p.isVisible('#budBig'), true);
      }
      say('done');
    } catch (e) { say('BAD  stopped:', e.message.split('\n').slice(0, 3).join(' ')); await shot('stopped'); }
    await c.close();
  };
  await Promise.all(Array.from({ length: 8 }, async () => { while (jobs.length) await one(jobs.shift()); })); // a few at a time
  await b.close(); console.log('ALL DONE');
})().catch(e => { console.log('BAD FAILED', e.message); process.exit(1); });
