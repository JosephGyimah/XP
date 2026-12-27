/* One icon set, shared with the Android app (Icons.kt has the same paths): 24 x 24, rounded strokes. */
window.ET = window.ET || {};
{
  const PATHS = {
    home: 'M3.5 10.5L12 3.5l8.5 7V18.5a2 2 0 0 1-2 2H5.5a2 2 0 0 1-2-2zM9.5 20.5V14h5v6.5',
    activity: 'M7 4v16M3.5 7.5L7 4l3.5 3.5M17 20V4M13.5 16.5L17 20l3.5-3.5',
    reports: 'M5 20v-7M12 20V4M19 20V9',
    budgets: 'M12 3.5a8.5 8.5 0 1 0 8.5 8.5H12zM15.5 3.7a8.5 8.5 0 0 1 4.8 4.8H15.5z',
    edit: 'M4 20l1-4.5L16 4.5a2.1 2.1 0 0 1 3 0l.5.5a2.1 2.1 0 0 1 0 3L8.5 19zM14 6.5l3.5 3.5',
    del: 'M4 7h16M9.5 7V4.5h5V7M6.5 7l1 13h9l1-13M10 11v5.5M14 11v5.5',
    settings: 'M4 7h9.5M18.5 7H20M4 17h1.5M10.5 17H20M13.5 7a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M5.5 17a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0',
    add: 'M12 5v14M5 12h14',
    dial: 'M3.5 17a8.5 8.5 0 0 1 17 0M12 17l3.8-4.6',
    bar: 'M7 8.5h10a3.5 3.5 0 0 1 0 7H7a3.5 3.5 0 0 1 0-7zM7.5 12h4.5',
    cards: 'M5 4h4.5v5.5H4V5a1 1 0 0 1 1-1zM14.5 4H19a1 1 0 0 1 1 1v4.5h-5.5zM4 14.5h5.5V20H5a1 1 0 0 1-1-1zM14.5 14.5H20V19a1 1 0 0 1-1 1h-4.5z',
    list: 'M9 6.5h11M9 12h11M9 17.5h11M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01',
    right: 'M9.5 6l6 6l-6 6',
    close: 'M6 6l12 12M18 6L6 18',
    back: 'M20 12H4.5M11 5.5L4.5 12l6.5 6.5',
    search: 'M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0M20.5 20.5L16 16'
  };
  const CATS = {
    food: 'M4 3v6a3 3 0 0 0 6 0V3M7 3v18M19 21V3c-2.5 1-4 4-4 7.5V14h4',
    transport: 'M6 4h12a2 2 0 0 1 2 2v11H4V6a2 2 0 0 1 2-2zM4 11.5h16M7 17v2.5M17 17v2.5M8 14.3h.01M16 14.3h.01',
    data: 'M2.5 9a14 14 0 0 1 19 0M6 12.7a9 9 0 0 1 12 0M9.2 16.2a4.5 4.5 0 0 1 5.6 0M12 19.7h.01',
    rent: 'M6 3h12v18l-3-2l-3 2l-3-2l-3 2zM9.5 8h5M9.5 12h5',
    school: 'M2 9.5L12 5l10 4.5L12 14zM6 11.5V16c3.5 2.7 8.5 2.7 12 0v-4.5M22 9.5V15',
    shopping: 'M6 8h12l1 12.5H5zM9 10.5V7a3 3 0 0 1 6 0v3.5',
    health: 'M12 20.5C12 20.5 4 15.6 4 9.5A4.4 4.4 0 0 1 12 7A4.4 4.4 0 0 1 20 9.5C20 15.6 12 20.5 12 20.5z',
    fun: 'M7 7h10a5 5 0 0 1 5 5v1.5a3.5 3.5 0 0 1-6.3 2L15 15H9l-.7.5A3.5 3.5 0 0 1 2 13.5V12a5 5 0 0 1 5-5zM7.3 9.8v3M5.8 11.3h3M15.5 12h.01M18 10.5h.01',
    other: 'M5 12h.01M12 12h.01M19 12h.01',
    allowance: 'M17 8.5V5H5.5A1.8 1.8 0 0 0 5.5 8.5H19a2 2 0 0 1 2 2V18a2 2 0 0 1-2 2H6a2.5 2.5 0 0 1-2.5-2.5V6.7M17 14.3h.01',
    work: 'M4.5 8h15a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-15a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2zM8.5 8V6a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v2M2.5 13.5h19',
    gifts: 'M4.5 11.5V20h15v-8.5M3 7.5h18v4H3zM12 7.5V20M12 7.5C9 7.5 7.3 6.4 7.3 4.9C7.3 2.6 11 2.4 12 7.5C13 2.4 16.7 2.6 16.7 4.9C16.7 6.4 15 7.5 12 7.5z',
    otherin: 'M12 4v11.5M7 10.5l5 5l5-5M5 20h14'
  };
  const svg = d => `<svg class="ico" viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
  const has = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
  const esc = s => String(s).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);

  ET.icon = name => svg(PATHS[name]);
  /** Category icon, or the first letter for categories people make themselves. */
  ET.mark = c => has(CATS, c.id) ? svg(CATS[c.id]) : esc((c.name || '?').slice(0, 1).toUpperCase());
  /** The same on a tinted tile. c.color is already checked to be #rrggbb. */
  ET.tile = (c, small) => `<span class="tile${small ? ' small' : ''}" style="--c:${c.color}" aria-hidden="true">${ET.mark(c)}</span>`;

  document.querySelectorAll('[data-icon]').forEach(el => el.insertAdjacentHTML('afterbegin', ET.icon(el.dataset.icon)));
}
