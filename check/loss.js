// Does every swipe arrive? The same finger on the app and on a bare page with the same kind of strip, one page at a time.
const { chromium } = require('playwright-core');
const bare = `<meta name=viewport content="width=device-width"><style>body{margin:0;overflow:hidden}#pages{position:fixed;inset:0;display:flex;overflow:auto hidden;scroll-snap-type:x mandatory}.page{flex:0 0 100%;height:100%;overflow:hidden auto;scroll-snap-align:start;scroll-snap-stop:always}</style><div id=pages>${'<div class=page><div style="height:1400px">x<input id=q></div></div>'.repeat(4)}</div>`;
(async () => {
  const b = await chromium.launch({ channel: 'chrome' });
  for (const kind of ['bare', 'app', 'app search']) {
    const c = await b.newContext({ hasTouch: true, isMobile: true, viewport: { width: 400, height: 860 }, deviceScaleFactor: 1.5 }), p = await c.newPage(), cdp = await c.newCDPSession(p);
    if (kind === 'bare') await p.setContent(bare); else await p.goto('http://localhost:8123/'); await p.waitForTimeout(800);
    await p.evaluate(() => { window.EV = []; for (const t of ['touchstart', 'pointercancel', 'touchend', 'touchcancel', 'scroll', 'scrollend']) document.addEventListener(t, e => EV.push(t[0] + t[5] + Math.round(performance.now()) + ':' + Math.round(document.querySelector('#pages').scrollLeft)), true); });
    const at = () => p.evaluate(() => { const s = document.querySelector('#pages'); return s.scrollLeft / s.clientWidth; }), T = (type, x, y) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: type === 'touchEnd' ? [] : [{ x, y }] });
    const swipe = async (x0, x1, y) => { await T('touchStart', x0, y); for (let i = 1; i <= 10; i++) { await T('touchMove', x0 + (x1 - x0) * i / 10, y); await p.waitForTimeout(12); } await T('touchEnd'); };
    let lost = 0, n = 0;
    for (const gap of [900, 260]) for (let k = 0; k < 3; k++) for (const dir of [1, 1, 1, -1, -1, -1]) {
      if (kind === 'app search' && Math.round(await at()) === 1) { await p.evaluate(() => { document.querySelector('#tools').hidden && document.querySelector('#find').click(); }); await p.tap('#q'); await p.keyboard.type('a'); await p.waitForTimeout(250); }
      const was = Math.round(await at()); await p.evaluate(() => { EV.length = 0; }); await swipe(dir > 0 ? 320 : 100, dir > 0 ? 100 : 320, 470); await p.waitForTimeout(gap === 900 ? 900 : 260); n++;
      if (gap === 900 && Math.abs(await at() - was - dir) > .01) { lost++; console.log(kind, 'LOST', was, dir, (await p.evaluate(() => EV)).join(' ')); }
      if (gap === 260 && dir !== [1, 1, 1, -1, -1, -1][0] && 0) break;
    }
    await p.waitForTimeout(900); console.log(kind, `swipes ${n}, lost at a calm pace ${lost}, ended at ${await at()} (want 0)`); await c.close();
  }
  await b.close();
})();
