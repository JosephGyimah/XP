/* Swiping between the sections.
 * The screens sit side by side in one strip that scrolls sideways and snaps, so the browser itself moves them with the finger.
 * The tab bar can be swiped too: the pill follows the finger and the screens follow the pill. A tap glides there.
 *   ET.Pages({ strip, bar, onMove(at), onPage(i) }) -> { go(i, jump) }
 * onMove gets every position on the way (1.5 is halfway between the second and third screen), onPage the screen it stops on
 * (and may say the same one again).
 */
window.ET = window.ET || {};
{
  const calm = matchMedia('(prefers-reduced-motion: reduce)');

  ET.Pages = ({ strip, bar, onMove, onPage }) => {
    const n = strip.children.length, width = () => strip.clientWidth || 1;
    const at = () => strip.scrollLeft / width(), put = p => { strip.scrollLeft = p * width(); };
    const inside = p => Math.min(n - 1, Math.max(0, p));
    let frame = 0, goal = null, held = false, last = 0, sized = width();

    const stop = () => { cancelAnimationFrame(frame); frame = 0; };
    const loop = step => {
      stop();
      let was = performance.now();
      const run = now => { const dt = Math.max(0, now - was); was = now; frame = requestAnimationFrame(run); step(dt / 1000); };
      frame = requestAnimationFrame(run);
    };
    const rest = i => { stop(); goal = null; put(i); strip.classList.remove('free'); last = i; onMove(i); onPage(i); };

    // A spring that doesn't overshoot, starting at the finger's speed (screens a second).
    const go = (i, jump, speed = 0) => {
      if (jump || calm.matches || Math.abs(at() - i) * width() < 1.5) return rest(i);
      strip.classList.add('free'); goal = i;
      const a = at() - i, w = 15, b = speed + w * a;
      let t = 0;
      loop(dt => { t += dt; const d = (a + b * t) * Math.exp(-w * t); if (t > .1 && Math.abs(d) * width() < 1) rest(i); else put(inside(i + d)); });
    };

    strip.addEventListener('scroll', () => {
      if (width() !== sized) return; // the phone is turning: the observer below puts the screen back
      const p = at(), i = Math.round(p);
      onMove(inside(p));
      if (goal === null && !held && Math.abs(p - i) * width() < 1.5) { last = i; onPage(i); }
    }, { passive: true });
    // A finger on the screens while they glide: arrive now, so the finger has them.
    strip.addEventListener('pointerdown', e => { if (goal !== null && e.pointerType === 'touch') rest(goal); });
    // Turned, or a window made wider. A keyboard closing only changes the height, and must not stop a swipe.
    new ResizeObserver(() => { if (width() === sized) return; sized = width(); if (!held) rest(goal === null ? last : goal); }).observe(strip);

    /* the bar */
    let from = null, finger = 0, grab = 0, seen = [];
    const slot = x => { const r = bar.getBoundingClientRect(), pad = 5; return (x - r.left - pad) / ((r.width - pad * 2) / n) - .5; };
    const begin = e => {
      held = true; goal = null; strip.classList.add('free'); bar.setPointerCapture(e.pointerId);
      // Start on the pill and it stays under the finger. Start elsewhere and it glides over to the finger first.
      const apart = at() - slot(from.x);
      grab = Math.abs(apart) <= .6 ? apart : 0;
      let gap = at() - finger - grab;
      loop(dt => { gap *= Math.exp(-dt / .06); put(inside(finger + grab + gap)); });
    };
    bar.addEventListener('pointerdown', e => { if (e.button) return; if (held && from) end({ pointerId: from.id }); from = { id: e.pointerId, x: e.clientX }; seen = []; });
    bar.addEventListener('pointermove', e => {
      if (!from || e.pointerId !== from.id) return;
      if (e.pointerType === 'mouse' && !e.buttons) return end(e); // let go outside the window
      finger = slot(e.clientX); seen.push([e.timeStamp, finger]);
      if (!held && Math.abs(e.clientX - from.x) > 8) begin(e);
    });
    const end = e => {
      if (!from || e.pointerId !== from.id) return;
      from = null;
      if (!held) return;
      const old = seen.find(s => e.timeStamp - s[0] < 90), speed = old && e.timeStamp - old[0] > 8 ? (finger - old[1]) / (e.timeStamp - old[0]) * 1000 : 0;
      stop();
      setTimeout(() => { held = false; }); // after the click that a drag ends with
      go(inside(Math.round(inside(finger + grab) + Math.min(.6, Math.max(-.6, speed * .16)))), false, Math.min(12, Math.max(-12, speed)));
    };
    ['pointerup', 'pointercancel'].forEach(t => window.addEventListener(t, end));
    bar.addEventListener('lostpointercapture', e => { if (e.target === bar) end(e); });
    bar.addEventListener('click', e => { if (held) { e.preventDefault(); e.stopPropagation(); } }, true);
    bar.addEventListener('dragstart', e => e.preventDefault());

    return { go };
  };
}
