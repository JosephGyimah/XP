/* Storage layer for the expense tracker.
 * Two stores share one interface, so the app never cares where data lives:
 *   onSettings(cb)  cb(settingsOrNull, meta)
 *   onBudgets(cb)   cb({catId: amount}, meta)
 *   onMonth(ym, cb) cb([tx], meta)          ym = "YYYY-MM"
 *   onRange(from, to, cb) cb([tx], meta)    every entry with from <= month <= to (reports)
 *   saveTx(tx) / deleteTx(tx) / saveBudget(catId, amount) / saveSettings(s)
 *   allTx()         -> Promise<[tx]>         (export, migration)
 * Each on* returns an unsubscribe function. meta.fromCache false = confirmed by the server.
 *
 * Cloud layout (per person, private): data/users/<id>/settings           (doc)
 *                                     data/users/<id>/ledger/tx/<txId>   (one doc per entry, field month)
 *                                     data/users/<id>/ledger/budgets/<catId> {amount}
 */
window.ET = window.ET || {};
{
  const LS_KEY = 'expense-tracker.v1';
  const lsRead = () => { try { return JSON.parse(localStorage.getItem(LS_KEY)) || {}; } catch (e) { return {}; } };
  const lsWrite = d => { try { localStorage.setItem(LS_KEY, JSON.stringify(d)); return true; } catch (e) { return false; } };
  const META = { fromCache: false, hasPendingWrites: false };

  ET.LocalStore = function LocalStore() {
    const saved = lsRead();
    const data = { settings: saved.settings || null, budgets: saved.budgets || {}, tx: saved.tx || {} };
    const subs = { settings: new Set(), budgets: new Set(), month: new Map(), range: new Set() };
    const monthList = ym => Object.values(data.tx).filter(t => t && t.month === ym);
    const emitS = () => subs.settings.forEach(f => f(data.settings, META));
    const emitB = () => subs.budgets.forEach(f => f({ ...data.budgets }, META));
    const emitM = ym => { (subs.month.get(ym) || new Set()).forEach(f => f(monthList(ym), META)); subs.range.forEach(f => f()); };
    const persist = () => { if (!lsWrite(data)) { const e = new Error('Could not save on this device'); e.code = 'local_full'; throw e; } };
    return {
      kind: 'local',
      onSettings(cb) { subs.settings.add(cb); setTimeout(() => cb(data.settings, META)); return () => subs.settings.delete(cb); },
      onBudgets(cb) { subs.budgets.add(cb); setTimeout(() => cb({ ...data.budgets }, META)); return () => subs.budgets.delete(cb); },
      onMonth(ym, cb) {
        if (!subs.month.has(ym)) subs.month.set(ym, new Set());
        subs.month.get(ym).add(cb);
        setTimeout(() => cb(monthList(ym), META));
        return () => subs.month.get(ym).delete(cb);
      },
      onRange(from, to, cb) {
        const f = () => cb(Object.values(data.tx).filter(t => t && t.month >= from && t.month <= to), META);
        subs.range.add(f); setTimeout(f);
        return () => subs.range.delete(f);
      },
      async saveTx(t) { const prev = data.tx[t.id]; data.tx[t.id] = t; persist(); emitM(t.month); if (prev && prev.month !== t.month) emitM(prev.month); },
      async deleteTx(t) { delete data.tx[t.id]; persist(); emitM(t.month); },
      async saveBudget(cat, amount) { if (amount > 0) data.budgets[cat] = amount; else delete data.budgets[cat]; persist(); emitB(); },
      async saveSettings(s) { data.settings = s; persist(); emitS(); },
      async allTx() { return Object.values(data.tx); },
      async clearTx() { data.tx = {}; persist(); }
    };
  };

  ET.DbStore = function DbStore(db, uid, onIssue) {
    const root = 'data/users/' + uid;
    const settingsRef = db.doc(root + '/settings');
    const ledger = db.doc(root + '/ledger');
    const txCol = ledger.collection('tx');
    const budCol = ledger.collection('budgets');
    const queue = new Map();
    // One write at a time per document.
    const chain = (key, fn) => {
      const p = (queue.get(key) || Promise.resolve()).catch(() => {}).then(fn);
      queue.set(key, p);
      return p;
    };
    const retry = async fn => {
      try { return await fn(); }
      catch (e) {
        if (e && e.code === 'unavailable') { await new Promise(r => setTimeout(r, 400 + Math.random() * 900)); return fn(); }
        throw e;
      }
    };
    const rows = q => q.docs.map(d => ({ ...d.data(), id: d.id }));
    return {
      kind: 'cloud',
      onSettings(cb) { return settingsRef.onSnapshot(s => cb(s.exists ? s.data() : null, s.metadata), onIssue); },
      onBudgets(cb) {
        return budCol.onSnapshot(q => {
          const o = {};
          q.docs.forEach(d => { const v = d.data(); if (v && typeof v.amount === 'number') o[d.id] = v.amount; });
          cb(o, q.metadata);
        }, onIssue);
      },
      onRange(from, to, cb) { return txCol.where('month', '>=', from).where('month', '<=', to).onSnapshot(q => cb(rows(q), q.metadata), onIssue); },
      onMonth(ym, cb) { return txCol.where('month', '==', ym).onSnapshot(q => cb(rows(q), q.metadata), onIssue); },
      saveTx(t) { return chain('tx/' + t.id, () => retry(() => txCol.doc(t.id).set(t))); },
      deleteTx(t) { return chain('tx/' + t.id, () => retry(() => txCol.doc(t.id).delete())); },
      saveBudget(cat, amount) {
        return chain('b/' + cat, () => retry(() => amount > 0 ? budCol.doc(cat).set({ amount }) : budCol.doc(cat).delete()));
      },
      saveSettings(s) { return chain('settings', () => retry(() => settingsRef.set(s))); },
      async allTx() { return rows(await txCol.get()); }
    };
  };
}
