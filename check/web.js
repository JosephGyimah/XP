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
  for (const [size, w, h] of [['phone', 400, 860], ['pane', 720, 900], ['wide', 1360, 900]]) for (const theme of size === 'pane' ? ['light'] : ['light', 'dark']) {
    const c = await b.newContext({ viewport: { width: w, height: h }, colorScheme: theme, deviceScaleFactor: size === 'phone' ? 1.5 : 1 });
    await c.addInitScript(d => { if (!localStorage['expense-tracker.v1']) localStorage['expense-tracker.v1'] = JSON.stringify(d); }, data);
    const p = await c.newPage();
    p.on('pageerror', e => console.log('ERROR', size, theme, e.message)); p.on('console', m => m.type() === 'error' && console.log('CONSOLE', m.text()));
    await p.goto('http://localhost:8123/'); await p.waitForTimeout(900);
    const shot = n => p.screenshot({ path: `got/${size}-${theme}-${n}.jpg`, quality: 85, type: 'jpeg' });
    const wide = async n => { const o = await p.evaluate(() => document.documentElement.scrollWidth - innerWidth); if (o > 0) console.log('SIDEWAYS SCROLL', size, n, o); };
    for (const v of ['overview', 'activity', 'reports', 'budgets']) {
      await p.click(`#nav a[href="#${v}"]`); await p.waitForTimeout(700); await shot(v); await wide(v);
      await p.evaluate(() => scrollTo(0, innerHeight * .8)); await p.waitForTimeout(250); await shot(v + '-2');
    }
    await p.evaluate(() => scrollTo(0, 0)); await p.click('#gear'); await p.waitForTimeout(500); await shot('settings'); await wide('settings');
    await p.click('#fab'); await p.waitForTimeout(400); await p.fill('#fAmt', '45.50'); await p.click('#fCats [data-c=data]'); await shot('add');
    await p.click('#fSave'); await p.waitForTimeout(500); await shot('saved');
    const n = await p.evaluate(() => Object.keys(JSON.parse(localStorage['expense-tracker.v1']).tx).length); console.log(size, theme, 'entries after save', n);
    await c.close();
  }
  await b.close(); console.log('done');
})().catch(e => { console.log('FAILED', e.message); process.exit(1); });
