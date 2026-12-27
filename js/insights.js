/* The sums behind the dial and the charts in Reports. No drawing here. The Android app has the same ones in util/Insights.kt.
 * A list is entries: { type, amount, cat, date: 'yyyy-mm-dd', month: 'yyyy-mm' }.
 */
window.ET = window.ET || {};
{
  const round2 = n => Math.round(n * 100) / 100;
  const add = (o, k, v) => { o[k] = round2((o[k] || 0) + v); };
  const daysIn = ym => { const [y, m] = ym.split('-').map(Number); return new Date(y, m, 0).getDate(); };
  const before = ym => { const [y, m] = ym.split('-').map(Number); return m === 1 ? `${y - 1}-12` : `${y}-${String(m - 1).padStart(2, '0')}`; };
  const out = (list, ym) => list.filter(t => t.type === 'expense' && t.month === ym);
  const perDay = (list, ym) => { const v = new Array(daysIn(ym)).fill(0); out(list, ym).forEach(t => add(v, Number(t.date.slice(8)) - 1, t.amount)); return v; };

  /** Where the money went: one part per category, biggest first. Categories that no longer exist are one part, ''. */
  ET.split = (list, ym, known) => {
    const by = {};
    out(list, ym).forEach(t => add(by, known(t.cat) ? t.cat : '', t.amount));
    const parts = Object.entries(by).map(([id, v]) => ({ id, v })).sort((a, b) => b.v - a.v);
    return { total: round2(parts.reduce((s, p) => s + p.v, 0)), parts };
  };

  /** The dial: how much of the budget is used. [bars] of its [count] are filled, [turn] is where the pointer stands, 0 to 1.
   *  It never says 100% while some is left, and never 100% or less once it's over. */
  ET.DIAL = 21;
  ET.used = (spent, budget, count = ET.DIAL) => {
    const s = Math.round(spent * 100), b = Math.round(budget * 100), p = b > 0 ? (s / b) * 100 : 0, over = b > 0 && s > b;
    const n = over ? Math.max(101, Math.round(p)) : s === b ? 100 : Math.min(99, Math.round(p));
    return {
      over, left: (b - s) / 100, turn: Math.min(1, p / 100),
      bars: s <= 0 || b <= 0 ? 0 : Math.min(count, Math.floor((s * (count - 1)) / b) + 1),
      text: s <= 0 || b <= 0 ? '0%' : n > 999 ? '>999%' : p < 1 ? '<1%' : n + '%'
    };
  };

  /** Everything left: [set] is what the user said they had ({ amount, day, at }), and only entries after that moment move it.
   *  Older ones were already in the amount they typed. With nothing set it is all money in minus all money out.
   *  An entry dated later than [today] waits for its day. */
  ET.balance = (list, set, today) => {
    const after = t => t.date <= today && (!set || t.date > set.day || (t.date === set.day && t.created > set.at));
    return round2(list.filter(after).reduce((a, t) => a + (t.type === 'income' ? t.amount : -t.amount), set ? set.amount : 0));
  };

  /** How many days of the month to look at: up to today, or up to the last entry if that is later. */
  const upto = (v, ym, today) => {
    const now = today.slice(0, 7), last = v.reduce((l, x, i) => (x > 0 ? i + 1 : l), 0);
    return ym < now ? v.length : Math.max(1, last, ym === now ? Number(today.slice(8)) : 0);
  };

  /** Money out on each day. In someone's first month the count starts at their first entry, not on the 1st. */
  ET.days = (list, ym, today) => {
    const v = perDay(list, ym), end = upto(v, ym, today);
    const older = list.some(t => t.month < ym), mine = list.filter(t => t.month === ym).map(t => Number(t.date.slice(8)));
    const from = older || !mine.length ? 1 : Math.min(...mine);
    const seen = v.slice(from - 1, end), total = round2(v.reduce((a, b) => a + b, 0)), top = Math.max(...v);
    return { v, end, from, total, top, best: top > 0 ? v.indexOf(top) + 1 : 0, counted: seen.length, none: seen.filter(x => !x).length, average: round2(total / seen.length) };
  };
  /** 0 for nothing, then 1 to 4. The curve keeps small days visible next to a day when rent was paid. */
  ET.level = (v, top) => (v > 0 && top > 0 ? Math.min(4, Math.ceil(4 * (v / top) ** .7)) : 0);

  /** Running total through the month, and the same for the month before. Index 0 is the start of day 1. */
  ET.pace = (list, ym, today) => {
    const sum = v => v.reduce((a, x) => (a.push(round2(a[a.length - 1] + x)), a), [0]);
    const v = perDay(list, ym), prev = sum(perDay(list, before(ym)));
    return { days: v.length, end: upto(v, ym, today), now: sum(v), prev, prevMonth: before(ym), hasPrev: prev[prev.length - 1] > 0, prevAt: d => prev[Math.min(d, prev.length - 1)] };
  };
}
