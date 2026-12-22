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
    const c = await b.newContext({ viewport: { width: w, height: h }, colorScheme: theme, deviceScaleFactor: size === 'phone' ? 1.5 : 1 });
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
      await p.click('a[href="#budgets"]'); await shot('budgets');
      await p.click('#budList [data-c=transport]'); await shot('budget-edit'); await p.fill('#budList input', '350'); await p.press('#budList input', 'Enter'); await p.waitForTimeout(200);
      eq('budget saved', (await read()).budgets.transport, 350);
      await p.click('#budMore'); await p.click('#budList [data-c=health]'); await p.fill('#budList input', '80'); await p.press('#budList input', 'Enter'); await p.waitForTimeout(200);
      eq('new budget saved', (await read()).budgets.health, 80); await shot('budgets-all');
      await p.click('#back'); await p.click('#nav a[href="#activity"]'); await shot('activity');
      await p.click('#find'); await p.fill('#q', 'waakye'); await shot('search'); const found = await p.locator('.tx').count(); say(found > 0 ? 'ok  ' : 'BAD ', 'search found', found);
      await p.click('#find'); await p.waitForTimeout(100); const allRows = await p.locator('.tx').count(); say(allRows > found ? 'ok  ' : 'BAD ', 'closing search shows all', allRows);
      await p.click('#nav a[href="#reports"]'); await shot('reports');
      await p.click('#rToggle'); await p.waitForTimeout(200); await p.screenshot({ path: `got/${size}-${theme}-${String(++n).padStart(2, '0')}-reports-more.jpg`, quality: 80, type: 'jpeg', fullPage: true }); await p.click('#rToggle');
      const before = await p.textContent('#rBig'); await p.click('.mcol >> nth=2'); eq('tapping a month changes the figure', (await p.textContent('#rBig')) !== before, true); await shot('reports-tapped');
      await p.selectOption('#range', '1'); await p.click('.mcol >> nth=1'); await shot('reports-1-month'); await p.selectOption('#range', '12'); await shot('reports-12'); await p.selectOption('#range', '6');
      await p.click('#nav a[href="#overview"]'); await p.click('#gear'); await shot('settings'); await p.click('summary >> nth=0'); await shot('settings-categories'); await p.click('summary >> nth=1'); await shot('settings-data');
      await p.click('#back'); const was = Object.keys((await read()).tx).length;
      await p.click('#fab'); await p.fill('#fAmt', '45.50'); await p.click('#fCats [data-c=food]'); await shot('new-entry'); await p.click('#fCats [data-more]'); await p.click('#fCats [data-c=school]'); await shot('new-entry-more');
      await p.click('#fSave'); await p.waitForTimeout(300); eq('entry saved', Object.keys((await read()).tx).length, was + 1); await shot('saved');
      await p.click('#nav a[href="#activity"]'); await p.click('.tx >> nth=0'); await shot('edit'); await p.click('#fDel'); await p.waitForTimeout(200); eq('entry deleted', Object.keys((await read()).tx).length, was);
      await p.click('#toastBtn'); await p.waitForTimeout(200); eq('undo', Object.keys((await read()).tx).length, was + 1);
    } catch (e) { say('BAD  stopped:', e.message.split('\n').slice(0, 3).join(' ')); await shot('stopped'); }
    await c.close();
  }));
  // first visit, nothing saved yet
  { const c = await b.newContext({ viewport: { width: 400, height: 860 }, deviceScaleFactor: 1.5 }); const p = await c.newPage(); p.on('pageerror', e => console.log('empty ERROR', e.message));
    for (const v of ['overview', 'activity', 'reports', 'budgets', 'settings']) { await p.goto('http://localhost:8123/#' + v); await p.waitForTimeout(600); await p.screenshot({ path: `got/empty-${v}.jpg`, quality: 85, type: 'jpeg' }); } await c.close(); }
  await b.close(); console.log('done');
})().catch(e => { console.log('FAILED', e.message); process.exit(1); });
