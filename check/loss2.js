const { chromium } = require('playwright-core');
(async () => {
  const b = await chromium.launch({ channel: 'chrome' });
  const one = async (name, before) => {
    const c = await b.newContext({ hasTouch: true, isMobile: true, viewport: { width: 400, height: 860 }, deviceScaleFactor: 1.5 }), p = await c.newPage(), cdp = await c.newCDPSession(p);
    await c.addInitScript(() => { const tx = {}; for (let i = 0; i < 60; i++) { const d = new Date(Date.now() - i * 432e5).toISOString().slice(0, 10); tx['t' + i] = { id: 't' + i, type: 'expense', amount: 10 + i, cat: ['food', 'transport'][i % 2], date: d, month: d.slice(0, 7), note: (i % 3 ? 'Trotro ' : 'Waakye ') + i, created: i, updated: 1 }; } if (!localStorage['expense-tracker.v1']) localStorage['expense-tracker.v1'] = JSON.stringify({ settings: null, budgets: { food: 900 }, tx }); });
    await p.goto('http://localhost:8123/#activity'); await p.waitForTimeout(900);
    const at = () => p.evaluate(() => { const s = document.querySelector('#pages'); return +(s.scrollLeft / s.clientWidth).toFixed(3); }), T = (type, x, y) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: type === 'touchEnd' ? [] : [{ x, y }] });
    const swipe = async (x0, x1, y = 470, y1 = y) => { await T('touchStart', x0, y); for (let i = 1; i <= 10; i++) { await T('touchMove', x0 + (x1 - x0) * i / 10, y + (y1 - y) * i / 10); await p.waitForTimeout(12); } await T('touchEnd'); await p.waitForTimeout(900); };
    const res = []; for (let k = 0; k < 3; k++) { await before(p, swipe, T); const a = await at(); await swipe(320, 100); const z = await at(); res.push(z - a === 1 ? 'ok' : `LOST ${a}>${z}`); await p.evaluate(() => { location.hash = '#activity'; }); await p.waitForTimeout(900); }
    console.log(name.padEnd(40), res.join(', ')); await c.close();
  };
  const find = async (p, w) => { await p.evaluate(() => { if (document.querySelector('#tools').hidden) document.querySelector('#find').click(); }); if (w !== undefined) { await p.fill('#q', w); } await p.waitForTimeout(300); };
  await one('nothing', async () => {});
  await one('scrolled list', async (p, s) => { await s(200, 205, 600, 250); });
  await one('scrolled, back to top by script', async (p, s) => { await s(200, 205, 600, 250); await p.evaluate(() => document.querySelector('#p-activity').scrollTo(0, 0)); await p.waitForTimeout(100); });
  await one('search open', async p => { await find(p); });
  await one('search typed, many left', async p => { await find(p, 'Trotro'); });
  await one('search typed, two left', async p => { await find(p, 'Trotro 1'); });
  await one('search typed, none left', async p => { await find(p, 'zzz'); });
  await one('hold menu, Escape', async (p, s, T) => { await T('touchStart', 200, 470); await p.waitForTimeout(650); await T('touchEnd'); await p.waitForTimeout(100); await p.keyboard.press('Escape'); await p.waitForTimeout(200); });
  await one('sheet opened and closed', async p => { await p.tap('#fab'); await p.waitForTimeout(300); await p.tap('#closeSheet'); await p.waitForTimeout(300); });
  await one('sheet, swiped on, closed', async (p, s) => { await p.tap('#fab'); await p.waitForTimeout(300); await s(320, 100); await p.tap('#closeSheet'); await p.waitForTimeout(300); });
  await b.close();
})();
