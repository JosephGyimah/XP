const { chromium } = require('playwright-core');
const pad = n => String(n).padStart(2, '0');
const tx = {}, now = new Date();
const notes = [['food', 'Waakye'], ['transport', 'Trotro to Legon'], ['data', 'MTN bundle'], ['food', 'Groceries'], ['shopping', 'Shoes'], ['fun', 'Game pass'], ['rent', 'Light bill'], ['cgym', 'Day pass'], ['food', 'Lunch with Ama']];
for (let m = 0; m < 6; m++) {
  const f = new Date(now.getFullYear(), now.getMonth() - m, 1), ym = f.getFullYear() + '-' + pad(f.getMonth() + 1);
  for (let i = 0; i < 26; i++) {
    const [cat, note] = notes[(i * 5 + m) % 9], day = 1 + (i * 7 + m * 3) % (m ? 28 : now.getDate()), id = `t${m}x${i}`;
    tx[id] = { id, type: 'expense', amount: (850 + (i * 977 + m * 1313) % 7400) / 100, cat, date: `${ym}-${pad(day)}`, month: ym, note, created: i, updated: i };
  }
  tx['in' + m] = { id: 'in' + m, type: 'income', amount: 1500 + m * 90, cat: 'allowance', date: ym + '-01', month: ym, note: 'From home', created: 0, updated: 0 };
}
const P = ['#ff4f00', '#2f6fed', '#0a9b6c', '#c2388f', '#d99a00', '#7a4fe0', '#00a3b8', '#e0533d', '#6b8a1f', '#8a5a3c', '#5a6578', '#e07cb0'];
const cats = [['food', 'Food'], ['transport', 'Transport'], ['data', 'Data & airtime'], ['rent', 'Rent & bills'], ['school', 'School'], ['shopping', 'Shopping'], ['health', 'Health'], ['fun', 'Fun & games'], ['other', 'Other'], ['cgym', 'Gym'], ['allowance', 'Allowance', 1], ['work', 'Work & gigs', 1], ['gifts', 'Gifts', 1]].map(([id, name, k], i) => ({ id, name, kind: k ? 'income' : 'expense', color: P[i % 12] }));
const data = { settings: { currency: 'GHS', cats, v: 1 }, budgets: { food: 600, transport: 300, data: 120, rent: 450, shopping: 200, fun: 100 }, tx };
(async () => {
  const b = await chromium.launch({ channel: 'chrome' });
  await Promise.all([['phone', 400, 860, 'light'], ['phone', 400, 860, 'dark'], ['small', 340, 640, 'light'], ['wide', 1360, 900, 'light']].map(async ([size, w, h, theme]) => {
    const touch = size !== 'wide', c = await b.newContext({ hasTouch: touch, isMobile: touch, viewport: { width: w, height: h }, colorScheme: theme, deviceScaleFactor: size === 'phone' ? 1.5 : 1 });
    await c.addInitScript(d => { if (!localStorage['expense-tracker.v1']) localStorage['expense-tracker.v1'] = JSON.stringify(d); }, data);
    const p = await c.newPage(), say = (...x) => console.log(size, theme, ...x);
    const read = () => p.evaluate(() => JSON.parse(localStorage['expense-tracker.v1']));
    p.setDefaultTimeout(6000);
    p.on('pageerror', e => say('ERROR', e.message)); p.on('console', m => m.type() === 'error' && say('CONSOLE', m.text()));
    let n = 0;
    const shot = async name => { await p.waitForTimeout(650); await p.screenshot({ path: `got/${size}-${theme}-${String(++n).padStart(2, '0')}-${name}.jpg`, quality: 85, type: 'jpeg' });
      const o = await p.evaluate(() => document.documentElement.scrollWidth - innerWidth); if (o > 0) say('SIDEWAYS SCROLL', name, o); };
    const eq = (what, got, want) => say(got === want ? 'ok  ' : 'BAD ', what, got === want ? '' : `got ${got}, want ${want}`);
    try {
      await p.goto('http://localhost:8123/'); await shot('home');
      const month = await p.inputValue('#month');
      const prev = await p.evaluate(() => document.querySelector('#month').options[1].value);
      await p.selectOption('#month', prev); await shot('home-last-month'); await p.selectOption('#month', month);
      const plain = t => t.replace(/\u00a0/g, ' ');
      const D = async () => { const x = await read(); x.sum = c => +Object.values(x.tx).filter(t => t.type === 'expense' && t.cat === c && t.month === month).reduce((s, t) => s + t.amount, 0).toFixed(2); x.n = Object.keys(x.tx).length; return x; };
      const cedi = v => 'GH₵ ' + Math.abs(v).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 }), toastIs = async (what, want) => { await p.waitForTimeout(250); eq(what, plain(await p.textContent('#toastMsg')), want); };
      const pick = async c => { if (!await p.locator(`#fCats [data-c=${c}]`).count()) await press('#fCats [data-more]'); await press(`#fCats [data-c=${c}]`); };
      const hold = async sel => { // real touch or mouse, held for 650 ms
        const el = p.locator(sel).first(); await el.scrollIntoViewIfNeeded(); await p.waitForTimeout(100); const r = await el.boundingBox(), x = r.x + r.width / 2, y = r.y + r.height / 2;
        if (touch) { const cdp = await c.newCDPSession(p); await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x, y }] }); await p.waitForTimeout(650); await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] }); }
        else { await p.mouse.move(x, y); await p.mouse.down(); await p.waitForTimeout(650); await p.mouse.up(); }
        await p.waitForTimeout(150); };
      const press = sel => touch ? p.tap(sel) : p.click(sel);
      eq('four tabs', await p.locator('#nav a').count(), 4);
      await press('#nav a[href="#budgets"]'); await shot('budgets');
      eq('month picker on Budgets', await p.isVisible('#mPick'), true);
      // a budget from the list
      await press('#budList [data-c=transport]'); eq('budget page', await p.textContent('#budTitle'), 'Transport budget'); await shot('budget-page'); await p.fill('#budAmt', '350'); await p.press('#budAmt', 'Enter'); await p.waitForTimeout(200);
      eq('budget saved', (await D()).budgets.transport, 350);
      await hold('#budList [data-c=transport]'); await shot('hold-budget'); await press('.pop button >> nth=1'); await toastIs('budget removed', 'Transport budget removed'); eq('budget gone', (await D()).budgets.transport, undefined);
      await press('#toastBtn'); await p.waitForTimeout(150); eq('undo budget', (await D()).budgets.transport, 350);
      // hold an entry: edit
      await press('#nav a[href="#activity"]'); await shot('activity');
      let id = await p.getAttribute('.tx >> nth=0', 'data-id'), a0 = await D(), t0 = a0.tx[id];
      await hold('.tx'); eq('menu opens and stays', await p.isVisible('.pop'), true); eq('hold does not open the entry', await p.isVisible('#sheet'), false); await shot('hold');
      await press('.pop button >> nth=0'); eq('edit opens', await p.textContent('#sheetTitle'), 'Edit entry'); await p.fill('#fAmt', String(+(t0.amount + 10).toFixed(2))); await press('#fSave'); await p.waitForTimeout(200);
      let a1 = await D(); eq('edit saved', a1.tx[id].amount, +(t0.amount + 10).toFixed(2)); eq('no copy made', a1.n, a0.n); eq('budget follows the edit', a1.sum(t0.cat), +(a0.sum(t0.cat) + 10).toFixed(2)); await shot('edited');
      // hold: delete and undo
      await hold(`.tx[data-id="${id}"]`); await press('.pop button >> nth=1'); await toastIs('deleted', 'Entry deleted'); eq('entry gone', !!(await D()).tx[id], false); eq('budget gets it back', (await D()).sum(t0.cat), +(a0.sum(t0.cat) - t0.amount).toFixed(2)); await shot('deleted');
      await press('#toastBtn'); await p.waitForTimeout(150); eq('undo entry', !!(await D()).tx[id], true);
      await hold('.tx'); await p.keyboard.press('Escape'); eq('Escape closes the menu', await p.isVisible('.pop'), false);
      await hold('.tx'); await p.mouse.click(5, 5); await p.waitForTimeout(100); eq('tap outside closes the menu', await p.isVisible('.pop'), false);
      await press('.tx'); eq('a tap still opens it', await p.textContent('#sheetTitle'), 'Edit entry'); await press('#closeSheet');
      if (!touch) { await p.click('.tx', { button: 'right' }); eq('right-click works', await p.isVisible('.pop'), true); await p.keyboard.press('Escape'); }
      await p.locator('.tx').first().evaluate(() => scrollTo(0, 0));
      // money out with a budget
      let b0 = await D(); await press('#fab'); await p.fill('#fAmt', '45.50'); await pick('food'); await shot('new-entry'); await press('#fSave');
      { const l = b0.budgets.food - b0.sum('food') - 45.5; await toastIs('says what is left', l >= 0 ? cedi(l) + ' left for Food' : cedi(l) + ' over your Food budget'); } eq('entry added', (await D()).n, b0.n + 1); await shot('saved');
      // money out with no budget, backing out, then finishing
      b0 = await D(); await press('#fab'); await p.fill('#fAmt', '45.50'); await p.fill('#fNote', 'Vitamins'); await pick('health'); await press('#fSave');
      eq('asks for the budget', await p.textContent('#budTitle'), 'Health budget'); await shot('budget-first'); eq('nothing saved yet', (await D()).n, b0.n);
      await press('#budBack'); eq('entry still there', [await p.inputValue('#fAmt'), await p.inputValue('#fNote'), await p.getAttribute('#fCats [aria-pressed=true]', 'data-c')].join(), '45.50,Vitamins,health');
      await press('#fSave'); await p.keyboard.press('Escape'); eq('Escape goes back, not away', await p.inputValue('#fAmt') + await p.isVisible('#txForm'), '45.50true'); eq('still nothing saved', (await D()).n + '' + (await D()).budgets.health, b0.n + 'undefined');
      await press('#fSave'); await p.press('#budAmt', 'Enter'); eq('empty budget is refused', await p.textContent('#budErr'), 'Enter an amount above zero.');
      await p.fill('#budAmt', '80'); eq('shows what would be left', plain(await p.textContent('#budLeft')), cedi(34.5) + ' left after this entry'); await shot('budget-typed'); await press('#budForm .primary'); await toastIs('left after both', cedi(34.5) + ' left for Health');
      { const x = await D(); eq('entry and budget saved', x.n + ',' + x.budgets.health + ',' + x.sum('health'), b0.n + 1 + ',80,45.5'); }
      // another month: the budget of that month
      const last = prev + '-10'; await press('#fab'); await p.fill('#fAmt', '20'); await pick('health'); await p.fill('#fDate', last); await press('#fSave'); await p.waitForTimeout(400);
      { const x = plain(await p.textContent('#toastMsg')); say(x.startsWith(cedi(60) + ' left for Health in ') ? 'ok  ' : 'BAD ', 'entry in last month', x); }
      // move an entry to a category with no budget
      await hold('.tx:has-text("Vitamins")'); await press('.pop button >> nth=0'); await pick('school'); await press('#fSave'); eq('moving asks too', await p.textContent('#budTitle'), 'School budget'); await p.fill('#budAmt', '40'); await press('#budForm .primary'); await toastIs('over', cedi(5.5) + ' over your School budget');
      // correcting an old entry in a category with no budget doesn't ask
      await p.evaluate(() => { document.querySelector('#find').click(); }); await p.fill('#q', 'Day pass'); await p.waitForTimeout(100);
      if (await p.locator('.tx').count()) { await press('.tx'); await p.fill('#fAmt', '9'); await press('#fSave'); await p.waitForTimeout(150); eq('old entry saved, no budget asked', await p.isVisible('#sheet') + '' + (await D()).budgets.cgym, 'falseundefined'); }
      await p.evaluate(() => { document.querySelector('#find').click(); });
      // money in never asks
      b0 = await D(); await press('#fab'); await p.fill('#fAmt', '5'); await press('#kindSeg [data-k=income]'); await press('#fSave'); await p.waitForTimeout(150); eq('money in saves straight away', (await D()).n, b0.n + 1);
      await press('#nav a[href="#budgets"]'); if (await p.isVisible('#budMore')) await press('#budMore'); await shot('budgets-end'); await press('#nav a[href="#overview"]'); await shot('home-end'); await press('.link'); await p.waitForTimeout(150); eq('Home opens Budgets', await p.isVisible('#v-budgets'), true); await press('#nav a[href="#reports"]'); await shot('reports');
      await p.reload(); await p.waitForTimeout(400); const x = await D(); eq('kept after a reload', x.budgets.health + ',' + x.budgets.school, '80,40'); say('done');
    } catch (e) { say('BAD  stopped:', e.message.split('\n').slice(0, 3).join(' ')); await shot('stopped'); }
    await c.close();
  }));
  // first visit, nothing saved yet
  { const c = await b.newContext({ viewport: { width: 400, height: 860 }, deviceScaleFactor: 1.5 }); const p = await c.newPage(); p.on('pageerror', e => console.log('empty ERROR', e.message));
    for (const v of ['overview', 'activity', 'reports', 'budgets', 'settings']) { await p.goto('http://localhost:8123/#' + v); await p.waitForTimeout(600); await p.screenshot({ path: `got/empty-${v}.jpg`, quality: 85, type: 'jpeg' }); } await c.close(); }
  await b.close(); console.log('done');
})().catch(e => { console.log('FAILED', e.message); process.exit(1); });
