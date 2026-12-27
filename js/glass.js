/* The liquid parts of the look. The app works the same without this file.
 *   1. A pill that slides between the choices of a switch, stretching as it moves.
 *   2. Bent edges on the floating glass (tab bar, add button). Only Chrome and other Chromium browsers can bend
 *      what is behind an element; everywhere else css/app.css already gives plain frosted glass.
 */
{
  /* ---------- sliding pill ---------- */
  const PICKED = '[aria-pressed=true],[aria-current=page]';
  const pill = box => {
    const thumb = document.createElement('i');
    thumb.className = 'thumb';
    thumb.setAttribute('aria-hidden', 'true');
    box.prepend(thumb);
    let last = null;
    const place = () => {
      const on = box.querySelector(PICKED);
      thumb.hidden = !on;
      if (!on || !on.offsetWidth) { last = null; return; }
      const l = on.offsetLeft, r = box.clientWidth - l - on.offsetWidth;
      // The leading edge moves fast and the trailing edge follows, like a drop.
      thumb.dataset.go = last === null ? 'jump' : l > last ? 'right' : 'left';
      thumb.style.left = l + 'px'; thumb.style.right = r + 'px';
      last = l;
    };
    new MutationObserver(place).observe(box, { subtree: true, attributes: true, attributeFilter: ['aria-pressed', 'aria-current'] });
    new ResizeObserver(() => { last = null; place(); }).observe(box);
  };
  document.querySelectorAll('.seg').forEach(pill);
  // The tab bar's pill goes where js/pages.js says, so it can follow a finger.
  const nav = document.createElement('i');
  nav.className = 'thumb'; nav.setAttribute('aria-hidden', 'true');
  document.querySelector('#nav').prepend(nav);

  /* ---------- lens ---------- */
  const canBend = !!window.chrome && CSS.supports('backdrop-filter', 'url(#a)');
  const NS = 'http://www.w3.org/2000/svg';
  let defs = null, n = 0;
  const make = (tag, attrs, parent) => {
    const el = document.createElementNS(NS, tag);
    for (const k in attrs) el.setAttribute(k, attrs[k]);
    parent.append(el);
    return el;
  };

  /* A picture whose red and green say how far to move each pixel sideways and up or down: none in the middle, most at the rim. */
  const bendMap = (w, h, r, rim) => {
    const c = document.createElement('canvas');
    c.width = w; c.height = h;
    const ctx = c.getContext('2d'), img = ctx.createImageData(w, h);
    const edge = (x, y) => {
      const qx = Math.abs(x) - w / 2 + r, qy = Math.abs(y) - h / 2 + r;
      return Math.min(Math.max(qx, qy), 0) + Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) - r;
    };
    for (let j = 0, i = 0; j < h; j++) for (let k = 0; k < w; k++, i += 4) {
      const x = k + .5 - w / 2, y = j + .5 - h / 2;
      const t = Math.min(1, Math.max(0, 1 + edge(x, y) / rim));
      const bend = 1 - Math.sqrt(1 - t * t);
      let nx = edge(x + 1, y) - edge(x - 1, y), ny = edge(x, y + 1) - edge(x, y - 1);
      const len = Math.hypot(nx, ny) || 1;
      img.data[i] = 128 - 127 * bend * nx / len;
      img.data[i + 1] = 128 - 127 * bend * ny / len;
      img.data[i + 2] = 128; img.data[i + 3] = 255;
    }
    ctx.putImageData(img, 0, 0);
    return c.toDataURL();
  };

  const lens = el => {
    const id = 'lens' + n++;
    if (!defs) {
      const svg = make('svg', { width: 0, height: 0, 'aria-hidden': 'true', style: 'position:absolute' }, document.body);
      defs = make('defs', {}, svg);
    }
    const f = make('filter', { id, x: 0, y: 0, 'color-interpolation-filters': 'sRGB', filterUnits: 'userSpaceOnUse', primitiveUnits: 'userSpaceOnUse' }, defs);
    const map = make('feImage', { x: 0, y: 0, result: 'map', preserveAspectRatio: 'none' }, f);
    make('feGaussianBlur', { in: 'SourceGraphic', stdDeviation: 5, result: 'soft' }, f);
    make('feDisplacementMap', { in: 'soft', in2: 'map', scale: 56, xChannelSelector: 'R', yChannelSelector: 'G' }, f);
    let size = '';
    new ResizeObserver(() => {
      const w = el.offsetWidth, h = el.offsetHeight;
      if (!w || !h || size === w + 'x' + h) return;
      size = w + 'x' + h;
      for (const node of [f, map]) { node.setAttribute('width', w); node.setAttribute('height', h); }
      map.setAttribute('href', bendMap(w, h, Math.min(w, h) / 2, 20));
      el.style.backdropFilter = `url(#${id}) saturate(1.5)`;
    }).observe(el);
  };
  if (canBend) document.querySelectorAll('[data-lens]').forEach(lens);
}
