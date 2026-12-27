import * as store from './store.js';
import * as g from './google.js';
import { TRACKER_NAME } from '../config.js';
import { readDate, serial, stamp } from './dates.js';

export const HUB_NAME = 'Project Hub Data';
export const STATUSES = ['Not applied', 'Applied', 'Interview', 'Offer', 'Rejected'];
const TABS = {
  Projects: { file: 'hub', key: 'id', cols: ['id', 'name', 'status', 'progress', 'next step', 'Drive link', 'chat link', 'updated at', 'deleted at'] },
  Tasks: { file: 'hub', key: 'id', cols: ['id', 'project id', 'title', 'due date', 'priority', 'done', 'updated at', 'deleted at'] },
  Learn: { file: 'hub', key: 'id', cols: ['id', 'lesson', 'score', 'times', 'review on', 'updated at', 'deleted at'], optional: true, newest: true },
  Notes: { file: 'hub', key: 'id', cols: ['id', 'about', 'kind', 'title', 'text', 'updated at', 'deleted at'], optional: true },
  Suggestions: { file: 'hub', key: 'id', cols: ['id', 'from', 'day', 'kind', 'title', 'text', 'about', 'due date', 'answer', 'updated at', 'deleted at'], optional: true, newest: true },
  Spectrum: { file: 'hub', key: 'id', cols: ['id', 'text', 'checked at', 'updated at', 'deleted at'], optional: true, newest: true }, // the latest course news, for Claude to read
  Shortlist: { file: 'tracker', key: 'Link', cols: ['Company', 'Role', 'Type', 'Closes', 'Cover letter ready', 'Status', 'Date applied', 'Link', 'Notes'], may: ['Status', 'Date applied', 'Notes'] },
};
const LOG = ['id', 'time', 'who made the change', 'what changed'];
const missing = () => (state.files.hub ? Object.keys(TABS).filter(t => TABS[t].optional && !(t in state.files.hub.tabs)) : []); // newer tabs an older Sheet may not have
const empty = () => Object.fromEntries(Object.keys(TABS).map(t => [t, []]));
export const state = { data: empty(), ops: [], status: 'idle', problem: '', files: {}, loaded: false, last: 0 };
let tell = () => {};
export const onChange = fn => { tell = fn; };
const who = () => 'Jarvis on ' + (/iPhone/.test(navigator.userAgent) ? 'iPhone' : /iPad|Macintosh/.test(navigator.userAgent) ? 'Apple device' : /Android/.test(navigator.userAgent) ? 'Android' : 'browser');

const norm = (col, v) => { const s = String(v ?? '').replace(/\r\n/g, '\n').trim(); return col === 'done' ? String(s.toUpperCase() === 'TRUE') : col === 'progress' ? s.replace(/\s*%$/, '') : col === 'Date applied' && readDate(s).kind === 'date' ? String(readDate(s).day) : s; };
const same = (col, a, b) => norm(col, a) === norm(col, b);

function parse(tab, grid) {
  const T = TABS[tab], head = (grid[0] || []).map(x => String(x).trim()), miss = T.cols.filter(c => !head.includes(c));
  if (miss.length) throw new g.Trouble('bad', `The "${tab}" tab is missing: ${miss.join(', ')}. Your saved copy is unchanged.`);
  if (new Set(head.filter(Boolean)).size !== head.filter(Boolean).length) throw new g.Trouble('bad', `The "${tab}" tab has two columns with the same name.`);
  const rows = [], seen = {};
  grid.forEach((r, i) => {
    if (!i || !r.some(x => String(x).trim())) return;
    const v = {}; head.forEach((h, c) => { if (h) v[h] = String(r[c] ?? ''); });
    const key = (v[T.key] || '').trim(); seen[key] = (seen[key] || 0) + 1;
    rows.push({ key, n: i, v });
  });
  rows.forEach(r => { if (!r.key || seen[r.key] > 1) r.locked = true; }); // cannot tell rows apart, so never write to them
  return { head, rows };
}

async function pull(file) {
  const names = Object.keys(TABS).filter(t => TABS[t].file === file && (!TABS[t].optional || t in state.files[file].tabs));
  const grids = await g.read(state.files[file].id, names.map(t => `'${t}'!A:Z`));
  const out = {}; names.forEach((t, i) => { out[t] = parse(t, grids[i]); });
  for (const t of names) if (!out[t].rows.length && state.data[t].length) throw new g.Trouble('bad', `The "${t}" tab came back empty, so Jarvis kept your saved copy.`);
  return out;
}
async function keep(out) {
  let changed = false; const next = { ...state.data };
  for (const t in out) { if (JSON.stringify(next[t]) !== JSON.stringify(out[t].rows)) changed = true; next[t] = out[t].rows; }
  if (changed) { await store.put('data', next); state.data = next; }
}

function cell(col, value) {
  const v = String(value ?? '');
  if (col === 'done') return { userEnteredValue: { boolValue: norm(col, v) === 'true' } };
  if (!v) return {};
  if (col === 'progress' && /^\d+$/.test(v)) return { userEnteredValue: { numberValue: +v } };
  if (col === 'Date applied') { const d = readDate(v); if (d.kind === 'date') return { userEnteredValue: { numberValue: serial(d.day) }, userEnteredFormat: { numberFormat: { type: 'DATE', pattern: 'd mmm yyyy' } } }; }
  return { userEnteredValue: { stringValue: v } }; // always plain text, so "=..." never becomes a formula
}
const setCell = (sheetId, row, column, col, value) => ({ updateCells: { start: { sheetId, rowIndex: row, columnIndex: column }, rows: [{ values: [cell(col, value)] }], fields: col === 'Date applied' && value ? 'userEnteredValue,userEnteredFormat.numberFormat' : 'userEnteredValue' } });
const addRow = (sheetId, values) => ({ appendCells: { sheetId, rows: [{ values }], fields: 'userEnteredValue' } });
const logRow = (id, at, text) => addRow(state.files.hub.tabs.Activity, [id, at, who(), text].map(v => cell('', v)));

async function send(op) {
  const T = TABS[op.tab], f = state.files[T.file];
  if (T.file === 'hub') {
    const [log] = await g.read(f.id, ["'Activity'!A:D"]);
    if (LOG.some((c, i) => String(log[0]?.[i] || '').trim() !== c)) throw new g.Trouble('bad', 'The "Activity" tab columns have changed.');
    if (log.some(r => r[0] === op.id)) return store.finishOp(op.seq); // this change was already saved earlier
  }
  if (op.kind === 'log') { await g.write(f.id, { requests: [logRow(op.id, op.at, op.text)] }); return store.finishOp(op.seq); }
  const fresh = (await pull(T.file))[op.tab], row = fresh.rows.find(r => r.key === op.key), at = c => fresh.head.indexOf(c);
  if (op.kind === 'add' && !row) {
    const v = { ...op.set, 'updated at': op.at };
    await g.write(f.id, { requests: [addRow(f.tabs[op.tab], fresh.head.map(h => cell(h, v[h]))), ...(op.quiet ? [] : [logRow(op.id, op.at, op.text)])] });
    return store.finishOp(op.seq);
  }
  const clash = (why, theirs = {}) => store.putOp({ ...op, state: 'conflict', why, theirs });
  if (!row) return clash('gone');
  if (row.locked) return clash('locked');
  const todo = Object.keys(op.set).filter(c => !same(c, row.v[c], op.set[c]));
  const clashes = T.newest ? [] : todo.filter(c => !same(c, row.v[c], op.base?.[c]));
  if (clashes.length) return clash('both', Object.fromEntries(clashes.map(c => [c, row.v[c] ?? ''])));
  if (T.may && todo.some(c => !T.may.includes(c))) throw new g.Trouble('bad', 'Jarvis may not change that column.');
  const note = op.quiet ? [] : [logRow(op.id, op.at, op.text)];
  const extra = T.file === 'tracker' ? [{ kind: 'log', tab: 'Projects', key: '', id: op.id + '-log', at: op.at, text: op.text }] : [];
  if (todo.length) {
    const requests = todo.map(c => setCell(f.tabs[op.tab], row.n, at(c), c, op.set[c]));
    if (T.file === 'hub') requests.push(setCell(f.tabs[op.tab], row.n, at('updated at'), 'updated at', op.at), ...note);
    // Ask Google to send the row's id back with the save, to prove the right row was changed.
    const name = `'${op.tab}'!${String.fromCharCode(65 + at(T.key))}${row.n + 1}`;
    const r = await g.write(f.id, { requests, includeSpreadsheetInResponse: true, responseIncludeGridData: true, responseRanges: [name] });
    const back = r.updatedSpreadsheet?.sheets?.find(s => s.properties?.sheetId === f.tabs[op.tab])?.data?.[0]?.rowData?.[0]?.values?.[0]?.formattedValue;
    if (back !== undefined && back.trim() !== op.key) return clash('moved');
  }
  return store.finishOp(op.seq, extra);
}

const reload = async () => { state.ops = await store.ops(); };
let looked = false, running = null, again = false, wait = 15000, timer;
export function sync() {
  if (running) { again = true; return running; }
  const go = async () => { do { again = false; await round(); } while (again && state.status === 'idle'); };
  running = (navigator.locks ? navigator.locks.request('jarvis-sync', go) : go()).finally(() => { running = null; schedule(); tell(); });
  return running;
}
async function round() {
  if (!navigator.onLine) { await reload(); state.status = 'offline'; return; }
  if (!g.token()) { state.status = 'signin'; return; }
  await reload();
  state.status = state.ops.some(o => !o.state) ? 'saving' : 'checking'; tell();
  try {
    let fresh = false;
    for (const [k, name] of [['hub', HUB_NAME], ['tracker', TRACKER_NAME]]) if (!state.files[k] || (k === 'hub' && !looked && missing().length)) { if (k === 'hub') looked = true; const f = await g.find(name); if (f) { state.files[k] = { ...f, name }; fresh = true; } }
    if (fresh) await store.put('files', state.files);
    g.rememberEmail().catch(() => {});
    const problems = [], blocked = new Set(state.ops.filter(o => o.state).map(o => o.tab + o.key));
    const tried = new Set(); let op;
    while ((op = state.ops.find(o => !tried.has(o.seq)))) { // sending one change can add another, such as its Activity note
      tried.add(op.seq);
      const where = op.tab + op.key;
      if (op.state || blocked.has(where) || !state.files[TABS[op.tab].file] || !(op.tab in state.files[TABS[op.tab].file].tabs)) continue;
      await send(op); await reload(); tell();
      if (state.ops.some(o => o.seq === op.seq)) blocked.add(where);
    }
    for (const k of ['hub', 'tracker']) if (state.files[k]) {
      try { await keep(await pull(k)); } catch (e) { if (e.kind !== 'bad') throw e; problems.push(e.message); }
    }
    await reload();
    for (const t of missing()) if (state.ops.some(o => o.tab === t)) problems.push(`Your project Sheet has no "${t}" tab, so those changes are kept on this device for now.`);
    state.problem = problems.join(' '); state.status = problems.length ? 'problem' : 'idle'; state.last = Date.now(); state.loaded = true; wait = 15000;
  } catch (e) {
    if (e.kind === 'missing') { state.files = {}; await store.put('files', {}); }
    state.status = { signin: 'signin', offline: 'offline', slow: 'slow' }[e.kind] || 'problem';
    state.problem = e.message || 'Something went wrong.';
    wait = Math.min(wait * 2, 240000);
  }
}
function schedule() {
  clearTimeout(timer);
  if (!document.hidden && g.token()) timer = setTimeout(sync, wait + Math.random() * 1500);
}
export function start() {
  document.addEventListener('visibilitychange', () => (document.hidden ? clearTimeout(timer) : (wait = 15000, sync())));
  addEventListener('online', () => { wait = 15000; sync(); });
  addEventListener('offline', () => { state.status = 'offline'; tell(); });
  return sync();
}
export async function load() {
  const d = await store.get('data'); if (d) { state.data = { ...state.data, ...d }; state.loaded = true; }
  state.files = await store.get('files') || {};
  if (state.files.tracker && state.files.tracker.name !== TRACKER_NAME) { // the app now uses another tracker, so forget the old one
    delete state.files.tracker; state.data = { ...state.data, Shortlist: [] }; await store.put('data', state.data); await store.put('files', state.files);
  }
  await reload();
}

// What you see: the saved copy with your waiting changes on top.
export function view(tab) {
  const rows = new Map(state.data[tab].map((r, i) => [r.locked ? 'locked' + i : r.key, { ...r, v: { ...r.v } }]));
  for (const op of state.ops) {
    if (op.tab !== tab || op.kind === 'log') continue;
    const r = rows.get(op.key);
    if (r) { Object.assign(r.v, op.set); r.waiting = true; } else if (op.kind === 'add') rows.set(op.key, { key: op.key, v: { ...op.set }, waiting: true });
  }
  return [...rows.values()];
}
// Record changes on this device first, then send them.
export async function change(list) {
  const at = stamp();
  const made = list.map(({ kind = 'edit', tab, key, set, text, quiet }) => {
    const v = view(tab).find(r => r.key === key)?.v || {};
    const real = kind === 'add' ? set : Object.fromEntries(Object.entries(set).filter(([c, x]) => !same(c, v[c], x)));
    return Object.keys(real).length ? { kind, tab, key, set: real, base: Object.fromEntries(Object.keys(real).map(c => [c, v[c] ?? ''])), text, quiet, at, id: crypto.randomUUID() } : null;
  }).filter(Boolean);
  if (!made.length) return;
  await store.addOps(made); await reload(); tell(); sync();
}
export async function resolve(op, mine) {
  if (mine) { const { state: _, why, theirs, ...rest } = op; await store.putOp({ ...rest, base: { ...op.base, ...theirs } }); }
  else await store.finishOp(op.seq);
  await reload(); tell(); sync();
}
export async function clear() {
  clearTimeout(timer); await running?.catch(() => {}); clearTimeout(timer);
  g.forget(); await store.wipe();
  Object.assign(state, { data: empty(), ops: [], files: {}, status: 'signin', problem: '', loaded: false, last: 0 });
}
