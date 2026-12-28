import * as g from './lib/google.js';
import * as S from './lib/sync.js';
import * as ai from './lib/ai.js';
import { makeChat, pretty } from './lib/chat.js';
import { makeLearn } from './lib/learn.js';
import { makeSpectrum } from './lib/spectrum.js';
import * as F from './lib/files.js';
import { TRACKER_NAME } from './config.js';
import { now, readDate, passed, iso, nice, short, weekday, long, clock, stamp, quickAdd } from './lib/dates.js';

const { state } = S;
const $ = id => document.getElementById(id);
const PROJECT_STATUS = ['Not started', 'Active', 'Waiting', 'Done'], PRIORITY = ['High', 'Normal', 'Low'];

// Builds page parts. Text from the Sheets is always added as plain text, never as code.
function h(tag, props, ...kids) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === false || v == null) continue;
    if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
    else if (k === 'value') e.value = v;
    else e.setAttribute(k, v === true ? '' : v);
  }
  e.append(...kids.flat(9).filter(x => x !== null && x !== undefined && x !== false && x !== ''));
  return e;
}
const ICONS = { mic: 'M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3', bell: 'M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7zM10 20.5h4', timer: 'M12 6a7.5 7.5 0 1 0 0 15 7.5 7.5 0 0 0 0-15zM12 10v4M9.5 3h5', eye: 'M4 8h3l2-3h6l2 3h3v11H4zM12 10a3 3 0 1 0 0 6 3 3 0 0 0 0-6z', tools: 'M4 7h9M17 7h3M4 17h3M11 17h9M15 4.5v5M9 14.5v5', fall: 'M12 5v14M6 13l6 6 6-6', go: 'M9 6l6 6-6 6', grid: 'M4 5h16v14H4zM4 10h16M4 14.5h16M10 5v14', cap: 'M2 9l10-5 10 5-10 5zM6 11.5V16c3 3 9 3 12 0v-4.5', more: 'M5 5h5v5H5zM14 5h5v5h-5zM5 14h5v5H5zM14 14h5v5h-5z', idea: 'M9 18h6M10 21h4M12 3a6 6 0 0 0-4 10.5c.7.7 1 1.5 1 2.5h6c0-1 .3-1.8 1-2.5A6 6 0 0 0 12 3z', note: 'M6 3h9l4 4v14H6zM9 12h7M9 16h5', learn: 'M4 5h5a3 3 0 0 1 3 3v12a2 2 0 0 0-2-2H4zM20 5h-5a3 3 0 0 0-3 3v12a2 2 0 0 1 2-2h6z', up: 'M12 19V5M6 11l6-6 6 6', down: 'M7 10l5 5 5-5', stop: 'M7 7h10v10H7z', chat: 'M4 5h16v11H10l-5 4v-4H4z', today: 'M5 12l4 4 10-10', projects: 'M4 6h16M4 12h16M4 18h10', work: 'M5 8h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2zM9 8V5h6v3', add: 'M12 5v14M5 12h14', close: 'M6 6l12 12M18 6L6 18', out: 'M8 16L17 7M9 7h8v8', sync: 'M20 11a8 8 0 1 0-2 6M20 5v6h-6' };
function icon(name) {
  const ns = 'http://www.w3.org/2000/svg', s = document.createElementNS(ns, 'svg'), p = document.createElementNS(ns, 'path');
  s.setAttribute('viewBox', '0 0 24 24'); s.setAttribute('aria-hidden', 'true'); p.setAttribute('d', ICONS[name]); s.append(p); return s;
}
const safeLink = u => { try { const x = new URL(String(u).trim()); return x.protocol === 'https:' || x.protocol === 'http:' ? x.href : null; } catch { return null; } };
const linkOut = (u, text, cls = 'btn') => { const s = safeLink(u); return s && h('a', { class: cls, href: s, target: '_blank', rel: 'noopener noreferrer' }, text); };
const local = { get: k => { try { return JSON.parse(localStorage.getItem('jarvis-' + k)); } catch { return null; } }, set: (k, v) => localStorage.setItem('jarvis-' + k, JSON.stringify(v)) };

const projects = () => S.view('Projects').filter(p => !p.v['deleted at']);
const tasks = () => { const live = new Map(projects().map(p => [p.key, p])); return S.view('Tasks').filter(t => !t.v['deleted at'] && (!t.v['project id'] || live.has(t.v['project id']))).map(t => ({ ...t, project: live.get(t.v['project id'])?.v.name || 'No project', done: t.v.done.toUpperCase() === 'TRUE', due: readDate(t.v['due date']) })); };
const jobs = () => S.view('Shortlist').map(j => ({ ...j, closes: readDate(j.v.Closes), status: S.STATUSES.find(s => s.toLowerCase() === j.v.Status.trim().toLowerCase()) || 'Other' }));
const byDue = (a, b) => (a.kind === 'date' ? a.day * 1440 + (a.min ?? 1439) : 1e12) - (b.kind === 'date' ? b.day * 1440 + (b.min ?? 1439) : 1e12);
const dayWord = (day, n) => (day === n.day ? 'today' : day === n.day + 1 ? 'tomorrow' : day > n.day && day < n.day + 7 ? 'on ' + weekday(day) : 'on ' + short(day));
const when = (d, n) => (d.kind === 'none' ? '' : d.kind === 'unknown' ? d.raw : (d.day === n.day ? (d.min === null ? 'Today' : '') : d.day > n.day && d.day <= n.day + 6 ? weekday(d.day).slice(0, 3) : short(d.day)) + (d.min === null ? '' : ' ' + clock(d.min))).trim();

const theme = () => local.get('theme') || 'core';
const paint = () => { // the phone's top bar follows the theme
  const c = document.documentElement.dataset.color = theme(), [light, dark] = document.querySelectorAll('meta[name=theme-color]');
  light.content = c === 'core' ? '#f1f5f8' : '#f5f5f4'; dark.content = c === 'core' ? '#080e13' : '#0f0f0f';
}; paint();
const colours = () => { const e = h('div', { class: 'colours', role: 'radiogroup', 'aria-label': 'Colour' }, [['core', 'Core'], ['green', 'Green'], ['blue', 'Blue'], ['plum', 'Plum'], ['clay', 'Clay'], ['mono', 'Black']].map(([k, t]) => h('button', { type: 'button', role: 'radio', 'data-color': k, 'aria-checked': String(k === theme()), onclick: () => { local.set('theme', k); paint(); e.replaceWith(colours()); } }, h('i'), t))); return e; };

/* ---------- saving ---------- */
const logged = (kind, tab, key, set, text) => ({ kind, tab, key, set, text });
function tick(t) {
  const done = !t.done;
  S.change([logged('edit', 'Tasks', t.key, { done: done ? 'TRUE' : 'FALSE' }, `${done ? 'Ticked off' : 'Unticked'} task: ${t.v.title}`)]);
  if (done) toast(`Done: ${t.v.title}`, () => S.change([logged('edit', 'Tasks', t.key, { done: 'FALSE' }, `Unticked task: ${t.v.title}`)]));
}
function remove(tab, row, name) {
  const what = { Tasks: 'task', Notes: 'note' }[tab] || 'project';
  S.change([logged('edit', tab, row.key, { 'deleted at': new Date().toISOString() }, `Deleted ${what}: ${name}`)]);
  toast(`Deleted: ${name}`, () => S.change([logged('edit', tab, row.key, { 'deleted at': '' }, `Restored ${what}: ${name}`)]));
}
let toastTimer;
function toast(text, undo, label = 'Undo') {
  const t = $('toast'); clearTimeout(toastTimer);
  t.replaceChildren(h('span', {}, text), undo ? h('button', { onclick: () => { t.classList.remove('open'); undo(); } }, label) : '');
  t.classList.add('open'); toastTimer = setTimeout(() => t.classList.remove('open'), undo ? 8000 : 4000);
}

/* ---------- bottom sheets (forms) ---------- */
const sheet = $('sheet'); let guard = null;
function openSheet(title, body, changed = null) {
  guard = changed;
  sheet.replaceChildren(h('div', { class: 'sheet-in' }, h('header', {}, h('h2', { id: 'sheet-title' }, title), h('button', { class: 'close', 'aria-label': 'Close', onclick: closeSheet }, icon('close'))), body));
  sheet.setAttribute('aria-labelledby', 'sheet-title');
  if (!sheet.open) sheet.showModal();
}
function closeSheet(e) { if (guard?.() && e !== true && !confirm('Close without saving your changes?')) return; guard = null; sheet.close(); }
sheet.addEventListener('cancel', e => { e.preventDefault(); closeSheet(); });
sheet.addEventListener('click', e => { if (e.target === sheet) closeSheet(); });
let ids = 0;
function field(label, el, hint) { const id = 'f' + ++ids; el.id = id; return h('div', { class: 'field' }, h('label', { for: id }, label), el, hint && h('small', {}, hint)); }
const input = (value = '', p = {}) => h('input', { value, autocomplete: 'off', ...p });
const select = (list, value) => { const s = h('select', {}, list.map(o => { const [v, t] = Array.isArray(o) ? o : [o, o]; return h('option', { value: v }, t); })); s.value = value; if (s.selectedIndex < 0) { s.prepend(h('option', { value }, value || 'Not set')); s.value = value; } return s; };
const dirty = els => { const was = els.map(e => e.value); return () => els.some((e, i) => e.value !== was[i]); };
function form(rows, save, button, more) {
  const err = h('p', { class: 'error', role: 'alert' });
  const f = h('form', { onsubmit: async e => { e.preventDefault(); const bad = save(); if (typeof bad === 'string') { err.textContent = bad; return; } try { await bad; closeSheet(true); } catch { err.textContent = 'This device could not store the change. Nothing was saved.'; } } }, rows, err, h('button', { class: 'btn main', type: 'submit' }, button), more);
  return f;
}
function dueFields(text) {
  const d = readDate(text), date = input(d.kind === 'date' ? iso(d.day) : '', { type: 'date' }), time = input(d.kind === 'date' && d.min !== null ? clock(d.min) : '', { type: 'time' });
  const odd = d.kind === 'unknown' ? `The Sheet says "${d.raw}", which Jarvis cannot read as a date.` : '';
  const was = date.value + time.value;
  return { date, time, row: [h('div', { class: 'two' }, field('Due date', date, odd), field('Time, if any', time))], read: () => (date.value + time.value === was ? text || '' : date.value + (date.value && time.value ? ' ' + time.value : '')) };
}
const projectList = () => [['', 'No project'], ...projects().map(p => [p.key, p.v.name])];

function editTask(t, preset = {}) {
  const v = t?.v || { title: '', 'project id': '', 'due date': '', priority: 'Normal', ...preset };
  const title = input(v.title, { maxlength: 300, required: true }), proj = select(projectList(), v['project id']), due = dueFields(v['due date']), pr = select(PRIORITY, v.priority || 'Normal');
  openSheet(t ? 'Edit task' : 'New task', form([field('Task', title), field('Project', proj), due.row, field('Priority', pr)], () => {
    if (!title.value.trim()) return 'Type what the task is.';
    if (due.time.value && !due.date.value) return 'Choose a date for that time.';
    const set = { title: title.value.trim(), 'project id': proj.value, 'due date': due.read(), priority: pr.value };
    if (t) return S.change([logged('edit', 'Tasks', t.key, set, `Edited task: ${set.title}`)]);
    const id = 't-' + crypto.randomUUID(); return S.change([logged('add', 'Tasks', id, { id, ...set, done: 'FALSE' }, `Added task: ${set.title}`)]);
  }, t ? 'Save task' : 'Add task', t && h('button', { type: 'button', class: 'btn quiet', onclick: () => { closeSheet(true); remove('Tasks', t, t.v.title); } }, 'Delete task')), dirty([title, proj, due.date, due.time, pr]));
}
const KINDS = ['Note', 'Cover letter', 'Email'];
const notes = about => S.view('Notes').filter(x => !x.v['deleted at'] && (about === undefined || x.v.about === about));
// Writing is kept on this device while you type, so closing the app never loses it.
function editNote(x, preset = {}) {
  const v = x?.v || { about: '', kind: 'Note', title: '', text: '', ...preset }, slot = 'note-' + (x ? x.key : 'new-' + v.about), old = local.get(slot), kept = preset.text ? null : old;
  if (preset.text && old?.text.trim()) v.text = old.text.includes(preset.text) ? old.text : `${old.text}\n\n${preset.text}`; // add to an unsaved note, never replace it
  const about = [['', 'Nothing'], ...projects().map(p => [p.key, p.v.name]), ...jobs().filter(j => j.key).map(j => [j.key, j.v.Company])];
  const title = input(kept?.title ?? v.title, { maxlength: 200, placeholder: 'Leave blank to use the first line' }), kind = select(KINDS, kept?.kind ?? v.kind), on = select(about, kept?.about ?? v.about), text = h('textarea', { rows: 12, maxlength: 30000, class: 'write', value: kept?.text ?? v.text });
  const hold = () => local.set(slot, { title: title.value, kind: kind.value, about: on.value, text: text.value }); [title, kind, on, text].forEach(e => e.addEventListener('input', hold)); if (preset.text) hold();
  const forget = () => localStorage.removeItem('jarvis-' + slot), copy = () => navigator.clipboard.writeText(text.value).then(() => toast('Copied'), () => toast('Could not copy'));
  openSheet(x ? 'Edit note' : 'New note', form([kept && h('p', { class: 'lead' }, 'This has changes you have not saved yet.'), field('Text', text), field('Title', title), h('div', { class: 'two' }, field('Kind', kind), field('About', on)),
    h('div', { class: 'two' }, h('button', { type: 'button', class: 'btn', onclick: copy }, 'Copy'), h('button', { type: 'button', class: 'btn', onclick: () => { if (!text.value.trim()) return toast('Write something first.'); hold(); closeSheet(true); chat.about({ id: on.value, kind: kind.value, label: title.value.trim() || kind.value, text: text.value }, 'Improve this. Keep my meaning and my facts, and do not add new facts. Show the new version, then list what you changed.'); } }, 'Improve with AI'))], () => {
    if (!text.value.trim()) return 'Write something first.';
    const set = { about: on.value, kind: kind.value, title: title.value.trim() || text.value.trim().split('\n')[0].slice(0, 80), text: text.value }, id = x?.key || 'n-' + crypto.randomUUID();
    return S.change([logged(x ? 'edit' : 'add', 'Notes', id, x ? set : { id, ...set }, `${x ? 'Edited' : 'Added'} ${set.kind.toLowerCase()}: ${set.title}`)]).then(() => { forget(); toast('Note saved'); });
  }, 'Save', [kept && h('button', { type: 'button', class: 'btn quiet', onclick: () => { if (confirm('Throw away the changes you have not saved?')) { forget(); closeSheet(true); } } }, 'Throw away unsaved changes'), x && h('button', { type: 'button', class: 'btn quiet', onclick: () => { forget(); closeSheet(true); remove('Notes', x, x.v.title); } }, 'Delete note')]));
}
const noteRow = x => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon('note')), h('button', { class: 'open', id: 'n-' + x.key, onclick: () => { closeSheet(); if (!sheet.open) editNote(x); } }, h('span', { class: 'what' }, h('b', {}, x.v.title), h('small', {}, [x.v.kind, local.get('note-' + x.key) && 'Unsaved changes', x.waiting && 'Waiting to save'].filter(Boolean).join(', ')))));
// A short pause before something big.
const bismillah = (when, next) => openSheet(`Say Bismillah ${when}`, [h('p', { class: 'ar', lang: 'ar', dir: 'rtl' }, '\u0628\u0650\u0633\u0652\u0645\u0650 \u0627\u0644\u0644\u0651\u064e\u0647\u0650'), h('p', { class: 'lead mid' }, 'In the name of Allah'), next]);
const goOn = (words, act) => h('button', { class: 'btn main', id: 'bismillah', onclick: act }, words);
function editProject(p) {
  const v = p?.v || { name: '', status: 'Active', progress: '', 'next step': '', 'Drive link': '', 'chat link': '' };
  const name = input(v.name, { maxlength: 200, required: true }), st = select(PROJECT_STATUS, v.status), pg = input(v.progress.replace('%', ''), { type: 'number', min: 0, max: 100, inputmode: 'numeric' }), nx = input(v['next step'], { maxlength: 500 }), dl = input(v['Drive link'], { type: 'url', placeholder: 'https://' }), cl = input(v['chat link'], { type: 'url', placeholder: 'https://' });
  openSheet(p ? 'Edit project' : 'New project', form([field('Name', name), h('div', { class: 'two' }, field('Status', st), field('Progress %', pg)), field('Next step', nx), field('Google Drive link', dl), field('AI chat link', cl, 'A saved chat from Claude, ChatGPT, Gemini or Copilot')], () => {
    if (!name.value.trim()) return 'Type a project name.';
    for (const x of [dl, cl]) if (x.value.trim() && !safeLink(x.value)) return 'Links must start with https://';
    const set = { name: name.value.trim(), status: st.value, progress: pg.value, 'next step': nx.value.trim(), 'Drive link': dl.value.trim(), 'chat link': cl.value.trim() };
    if (p) return S.change([logged('edit', 'Projects', p.key, set, `Edited project: ${set.name}`)]);
    const id = 'p-' + crypto.randomUUID(); return S.change([logged('add', 'Projects', id, { id, ...set }, `Added project: ${set.name}`)]);
  }, p ? 'Save project' : 'Add project', p && h('button', { type: 'button', class: 'btn quiet', onclick: () => { closeSheet(true); location.hash = '#projects'; remove('Projects', p, p.v.name); } }, 'Delete project')), dirty([name, st, pg, nx, dl, cl]));
}
function editJob(j) {
  const n = now(), applied = readDate(j.v['Date applied']);
  const st = select(S.STATUSES, S.STATUSES.includes(j.status) ? j.status : j.v.Status), da = input(applied.kind === 'date' ? iso(applied.day) : '', { type: 'date' }), no = h('textarea', { rows: 4, maxlength: 5000, value: j.v.Notes });
  const wasDate = da.value;
  st.addEventListener('change', () => { if (st.value === 'Applied' && !da.value) da.value = iso(now().day); });
  const facts = [['Closes', j.v.Closes + (passed(j.closes, n) ? ' (closed)' : '')], ['Type', j.v.Type], ['Office', j.v['Office area']], ['From home', j.v['From home (Pantai)'] ?? j.v['From home']], ['How to apply', j.v['How to apply']], ['Cover letter ready', j.v['Cover letter ready']]];
  openSheet(j.v.Company, [h('p', { class: 'lead' }, j.v.Role), jobLink(j), h('div', { class: 'two' }, h('button', { class: 'btn', onclick: () => { closeSheet(); if (!sheet.open) chat.about(shareJob(j), 'Help me prepare for this role: what they probably want, what to show, and 5 questions to practise.'); } }, 'Ask AI'), h('button', { class: 'btn', onclick: () => { closeSheet(); if (!sheet.open) editNote(null, { about: j.key, kind: 'Cover letter' }); } }, 'Write a letter')), h('button', { class: 'btn', onclick: () => { closeSheet(); if (!sheet.open) chat.about(shareJob(j), 'Write a short cover letter for this role, under 250 words. You do not know me yet, so put [brackets] wherever you need a fact about me. Do not make anything up. Give only the letter.'); } }, 'Draft a letter with AI'), notes(j.key).length ? h('div', { class: 'panel' }, notes(j.key).map(noteRow)) : null, h('dl', {}, facts.filter(f => f[1]).map(([a, b]) => [h('dt', {}, a), h('dd', {}, b)])),
    j.locked ? h('p', { class: 'error' }, 'This row has no link, or the same link as another row, so Jarvis cannot safely change it. Edit it in the Sheet.') :
    form([field('Status', st), field('Date applied', da, applied.kind === 'unknown' ? `The Sheet says "${applied.raw}".` : ''), field('Notes', no)], () => {
      const set = { Status: st.value, Notes: no.value };
      if (da.value !== wasDate) set['Date applied'] = da.value ? nice(readDate(da.value).day) : '';
      return S.change([logged('edit', 'Shortlist', j.key, set, `Updated internship: ${j.v.Company}${st.value !== j.status ? `, status ${st.value}` : ''}`)]);
    }, 'Save changes')], dirty([st, da, no]));
}
function quick() {
  const text = input(local.get('draft') || '', { maxlength: 300, placeholder: 'ERD due Friday', enterkeyhint: 'next' });
  text.addEventListener('input', () => local.set('draft', text.value));
  openSheet('Quick add', h('form', { onsubmit: e => {
    e.preventDefault(); if (!text.value.trim()) return;
    const q = quickAdd(text.value, projects().map(p => ({ id: p.key, name: p.v.name })));
    const title = input(q.title, { maxlength: 300 }), proj = select(projectList(), q.projectId), due = dueFields(q.due), pr = select(PRIORITY, q.priority), d = readDate(q.due);
    openSheet('Is this right?', form([h('p', { class: 'lead' }, d.kind === 'date' ? `Due ${long(d.day)}${d.min === null ? '' : ' at ' + clock(d.min)}` : 'No due date found'), field('Task', title), field('Project', proj), due.row, field('Priority', pr)], () => {
      if (!title.value.trim()) return 'Type what the task is.';
      if (due.time.value && !due.date.value) return 'Choose a date for that time.';
      const id = 't-' + crypto.randomUUID(); local.set('draft', '');
      return S.change([logged('add', 'Tasks', id, { id, 'project id': proj.value, title: title.value.trim(), 'due date': due.read(), priority: pr.value, done: 'FALSE' }, `Added task: ${title.value.trim()}`)]);
    }, 'Add task'));
  } }, field('What do you need to do?', text, 'Add a day if you like: tomorrow, Friday, 5 Jan, in 3 days, 3pm'), h('button', { class: 'btn main' }, 'Next')));
  text.focus();
}
function conflict(op) {
  const both = op.why === 'both', why = { gone: 'This row is no longer in the Sheet.', locked: 'Another row in the Sheet has the same id, so Jarvis cannot tell them apart.', moved: 'The Sheet was being rearranged while Jarvis saved. Please check this row in the Sheet.' }[op.why];
  openSheet('Changed in two places', [h('p', { class: 'lead' }, op.text), both ? h('dl', {}, Object.keys(op.theirs).map(c => [h('dt', {}, c), h('dd', {}, `Yours: ${op.set[c] || 'empty'}`), h('dd', {}, `In the Sheet: ${op.theirs[c] || 'empty'}`)])) : h('p', {}, why),
    both && h('button', { class: 'btn main', onclick: () => { closeSheet(true); S.resolve(op, true); } }, 'Use mine'), h('button', { class: 'btn quiet', onclick: () => { closeSheet(true); S.resolve(op, false); } }, both ? 'Keep the Sheet version' : 'Remove my waiting change')]);
}
function account() {
  const waiting = state.ops.length;
  openSheet('Jarvis', [h('p', {}, statusText()[1]), h('p', {}, waiting ? `${waiting} change${waiting > 1 ? 's' : ''} waiting to be saved.` : 'Everything on this device is saved.'), h('h2', {}, 'Colour'), colours(),
    h('button', { class: 'btn main', onclick: () => { closeSheet(true); refresh(); } }, 'Refresh'), h('button', { class: 'btn quiet', onclick: () => g.signIn(true) }, 'Pick Sheets again'),
    h('button', { class: 'btn quiet', onclick: async () => {
      const n = state.ops.length + Object.keys(localStorage).filter(k => /^jarvis-(doc|cell|note)-/.test(k)).length;
      if (!confirm(n ? `${n} change${n > 1 ? 's are' : ' is'} not saved yet. Sign out and lose ${n > 1 ? 'them' : 'it'}?` : `Sign out and clear the copy on this device?${chat.count ? ' Your AI chats on this device will be deleted too.' : ''} Your Sheets are not affected.`)) return;
      closeSheet(true); chat.reset(); spectrum.reset(); files.reset(); await S.clear(); Object.keys(localStorage).filter(k => k.startsWith('jarvis-')).forEach(k => localStorage.removeItem(k)); chat.reset(); paint(); render(); toast('Signed out. The copy on this device is gone.');
    } }, 'Sign out')]);
}

/* ---------- AI ---------- */
const due = t => (t.v['due date'] ? `, due ${t.v['due date']}` : '');
const shareProject = p => { const open = tasks().filter(t => t.v['project id'] === p.key && !t.done); return { id: p.key, kind: 'Project', label: p.v.name, text: [`Project: ${p.v.name}`, p.v.status && `Status: ${p.v.status}`, p.v.progress && `Progress: ${p.v.progress}%`, p.v['next step'] && `Next step: ${p.v['next step']}`, open.length && 'Open tasks:', ...open.map(t => `- ${t.v.title}${due(t)}`)].filter(Boolean).join('\n') }; };
const shareJob = j => ({ id: j.key, kind: 'Internship', label: j.v.Company, text: [`Company: ${j.v.Company}`, `Role: ${j.v.Role}`, `Type: ${j.v.Type}`, `Closes: ${j.v.Closes || 'Not stated'}`, `My status: ${j.v.Status}`].join('\n') });
const shareWeek = () => { const n = now(), l = [...tasks().filter(t => !t.done && t.due.kind === 'date' && t.due.day <= n.day + 7).map(t => ({ d: t.due, s: `- ${t.v.title} (${t.project})${due(t)}${t.v.priority === 'High' ? ', high priority' : ''}` })), ...jobs().filter(j => j.status === 'Not applied' && j.closes.kind === 'date' && !passed(j.closes, n) && j.closes.day <= n.day + 7).map(j => ({ d: j.closes, s: `- Apply to ${j.v.Company}, closes ${j.v.Closes}` }))].sort((a, b) => byDue(a.d, b.d)); return { id: '', kind: 'Due in the next 7 days', label: 'My week', text: `Today is ${long(n.day)} ${iso(n.day).slice(0, 4)}.\n${l.map(x => x.s).join('\n') || 'Nothing is due.'}` }; };
const shares = kind => [...(kind === 'week' || kind === 'all' ? [shareWeek()] : []), ...(kind === 'project' || kind === 'all' ? projects().map(shareProject) : []), ...(kind === 'job' || kind === 'all' ? jobs().filter(j => !passed(j.closes, now())).sort((a, b) => byDue(a.closes, b.closes)).map(shareJob) : [])];
function makeTasks(items, about) {
  if (!state.files.hub && !state.loaded) return toast('Sign in and pick your project Sheet first.');
  const list = items.map(x => ({ ...quickAdd(x, []), on: true })).filter(x => x.title), proj = select(projectList(), projects().some(p => p.key === about) ? about : '');
  const go = h('button', { class: 'btn main', type: 'submit' }), name = () => { const c = list.filter(x => x.on).length; go.textContent = `Add ${c} task${c === 1 ? '' : 's'}`; go.disabled = !c; }; name();
  openSheet('Make tasks', h('form', { onsubmit: async e => { e.preventDefault(); go.disabled = true; const add = list.filter(x => x.on).map(x => { const id = 't-' + crypto.randomUUID(); return logged('add', 'Tasks', id, { id, 'project id': proj.value, title: x.title, 'due date': x.due, priority: x.priority, done: 'FALSE' }, `Added task: ${x.title}`); });
    try { await S.change(add); closeSheet(true); toast(`Added ${add.length} task${add.length === 1 ? '' : 's'}`); } catch { go.disabled = false; toast('This device could not store the tasks.'); } } },
    field('Project', proj), h('div', { class: 'panel pad' }, list.map(x => { const b = h('button', { type: 'button', class: 'row pick', role: 'checkbox', 'aria-checked': 'true', onclick: () => { x.on = !x.on; b.setAttribute('aria-checked', String(x.on)); name(); } }, h('span', { class: 'what' }, h('b', {}, x.title), x.due && h('small', {}, `Due ${x.due}`)), icon('today')); return b; })), go));
}
const chat = makeChat({ h, icon, openSheet, closeSheet, toast, shares, makeTasks, keepNote: (text, about) => editNote(null, { text, about: about || '', kind: jobs().some(j => j.key && j.key === about) ? 'Cover letter' : 'Note' }), decide: act => bismillah('before you decide', goOn('Bismillah, continue', act)) });

/* ---------- suggestions: an AI proposes, you decide ---------- */
const suggestions = () => S.view('Suggestions').filter(x => !x.v['deleted at'] && !x.v.answer.trim());
const answerTo = (x, answer) => logged('edit', 'Suggestions', x.key, { answer }, `${answer === 'Accepted' ? 'Accepted' : 'Dismissed'} suggestion: ${x.v.title}`);
function dismiss(x) { closeSheet(true); S.change([answerTo(x, 'Dismissed')]); toast('Dismissed', () => S.change([{ ...answerTo(x, ''), text: `Brought back suggestion: ${x.v.title}` }])); }
function openIdea(x) {
  const v = x.v, note = v.kind === 'Note', d = readDate(v['due date']), known = projects().some(p => p.key === v.about), about = projects().find(p => p.key === v.about)?.v.name || jobs().find(j => j.key && j.key === v.about)?.v.Company;
  // The new id comes from the suggestion's id, so accepting on two devices still adds it once.
  const accept = () => { const id = (note ? 'n-' : 't-') + x.key; closeSheet(true);
    S.change([answerTo(x, 'Accepted'), note ? logged('add', 'Notes', id, { id, about: v.about, kind: 'Note', title: v.title, text: v.text }, `Added note: ${v.title}`) : logged('add', 'Tasks', id, { id, 'project id': known ? v.about : '', title: v.title, 'due date': v['due date'], priority: 'Normal', done: 'FALSE' }, `Added task: ${v.title}`)]).then(() => toast(note ? 'Note saved' : 'Task added'), () => toast('This device could not store the change.')); };
  openSheet(v.title, [h('p', { class: 'lead' }, [`From ${v.from || 'an AI'}`, about, d.kind === 'date' ? `due ${long(d.day)}${d.min === null ? '' : ' at ' + clock(d.min)}` : d.kind === 'unknown' && `due "${d.raw}"`].filter(Boolean).join(', ')), h('div', { class: 'text' }, pretty(h, v.text)), h('button', { class: 'btn main', onclick: accept }, note ? 'Save this note' : 'Add to my tasks'), h('button', { class: 'btn', onclick: () => dismiss(x) }, 'No thanks')]);
}
const ideaRow = x => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon('idea')), h('button', { class: 'open', id: 's-' + x.key, onclick: () => openIdea(x) }, h('span', { class: 'what' }, h('b', {}, x.v.title), h('small', {}, `${x.v.kind === 'Note' ? 'Note' : 'Task'} from ${x.v.from || 'an AI'}`))));
function ideas(n) {
  const all = suggestions(), brief = all.filter(x => x.v.kind === 'Brief' && x.v.day === iso(n.day)).at(-1), rest = all.filter(x => x.v.kind !== 'Brief');
  return [brief && h('section', { class: 'brief' }, h('h2', {}, 'Your morning brief'), h('div', { class: 'panel answer' }, h('header', {}, `From ${brief.v.from || 'an AI'}`), h('div', { class: 'text' }, pretty(h, brief.v.text)), h('button', { class: 'btn small', id: 'brief-done', onclick: () => dismiss(brief) }, 'Got it'))), rest.length ? group('Suggested for you', rest.map(ideaRow)) : null];
}

/* ---------- screens ---------- */
function statusText() {
  const waiting = state.ops.some(o => !o.state);
  if (state.ops.some(o => o.state)) return ['Needs you', 'One of your changes needs a decision.'];
  if (state.status === 'offline') return ['Offline', 'You are offline. This is your saved copy.'];
  if (state.status === 'signin') return [waiting ? 'Not saved' : 'Sign in', 'Google sign-in has ended.'];
  if (state.status === 'slow') return [waiting ? 'Not saved, try again' : 'Slowed down', state.problem];
  if (state.status === 'problem') return [waiting ? 'Not saved, try again' : 'Problem', state.problem];
  if (waiting) return ['Saving', 'Saving your changes.'];
  return [state.loaded && state.last ? 'Saved' : 'Checking', 'Up to date with your Sheets.'];
}
const refresh = () => (g.token() ? S.sync() : navigator.onLine ? g.signIn() : toast('You are offline.'));
const syncBar = () => h('div', { class: 'sync glass' }, h('button', { class: 'plain', id: 'status', onclick: account }, statusText()[0]), h('button', { class: 'plain round', id: 'refresh', 'aria-label': 'Refresh', onclick: refresh }, icon('sync')));
function notices() {
  const out = [], n = state.ops.filter(o => !o.state).length;
  for (const op of state.ops.filter(o => o.state)) out.push(h('div', { class: 'notice' }, h('p', {}, op.text), h('button', { class: 'btn', onclick: () => conflict(op) }, 'Decide')));
  if (state.status === 'offline') out.push(h('div', { class: 'notice' }, h('p', {}, `You are offline. This is your saved copy.${n ? ` ${n} waiting to be saved.` : ''}`)));
  else if (state.status === 'signin') out.push(h('div', { class: 'notice' }, h('p', {}, n ? `Sign in to save ${n} change${n > 1 ? 's' : ''}. ${n > 1 ? 'They are' : 'It is'} safe on this device.` : state.loaded ? 'Sign in to sync with your Sheets.' : 'Sign in to load your projects.'), h('button', { class: 'btn main', id: 'signin', onclick: () => g.signIn() }, 'Sign in with Google')));
  else if (state.status === 'problem' || state.status === 'slow') out.push(h('div', { class: 'notice' }, h('p', {}, state.problem), h('button', { class: 'btn', onclick: refresh }, 'Try again')));
  else if (state.last && (!state.files.hub || !state.files.tracker)) out.push(h('div', { class: 'notice' }, h('p', {}, `Jarvis cannot see ${[!state.files.hub && 'your project Sheet', !state.files.tracker && 'your internship Sheet'].filter(Boolean).join(' or ')} yet. Pick ${!state.files.hub && !state.files.tracker ? 'both' : 'it'} once.`), h('button', { class: 'btn main', id: 'pick', onclick: () => g.signIn(true) }, 'Pick Sheets')));
  return out;
}
const check = t => h('button', { class: 't-check', role: 'checkbox', 'aria-checked': String(t.done), 'aria-label': `Done: ${t.v.title}`, id: 'c-' + t.key, onclick: () => tick(t) }, (() => { const s = icon('today'); s.setAttribute('viewBox', '0 0 24 24'); return s; })());
const taskRow = (t, n, sub = t.project) => h('div', { class: 'row' }, check(t), h('button', { class: 'open' + (t.done ? ' done' : ''), id: 'o-' + t.key, onclick: () => editTask(t) }, h('span', { class: 'what' }, h('b', {}, t.v.title), h('small', {}, [sub, t.v.priority === 'High' && 'High priority', t.waiting && 'Waiting to save'].filter(Boolean).join(', '))), h('time', {}, when(t.due, n))));
const jobRow = (j, n, today) => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon('work')), h('button', { class: 'open', id: 'j-' + j.key, onclick: () => editJob(j) }, h('span', { class: 'what' }, h('b', {}, j.v.Company), h('small', {}, [today ? 'Closes, not applied' : j.v.Role, j.v.Type, j.waiting && 'Waiting to save'].filter(Boolean).join(', '))), h('time', { class: passed(j.closes, n) ? 'gone' : '' }, j.closes.kind === 'none' ? (today ? '' : 'No date') : passed(j.closes, n) ? 'Closed' : when(j.closes, n))));

const openJob = j => { const a = linkOut(j.v.Link, 'Bismillah, open job page', 'btn main'); a.append(icon('out')); a.addEventListener('click', () => closeSheet(true)); return a; };
const jobLink = j => {
  if (!safeLink(j.v.Link)) return null;
  if (j.status === 'Not applied') return h('button', { class: 'btn main', onclick: () => { closeSheet(); if (!sheet.open) bismillah('before you apply', openJob(j)); } }, 'Open job page', icon('out'));
  const a = linkOut(j.v.Link, 'Open job page', 'btn main'); a.append(icon('out')); return a;
};
const skipped = n => { const s = local.get('skip'); return s?.day === n.day ? s.keys : []; };
let dealt = false, dragging = false, missed = false;
const calm = () => matchMedia('(prefers-reduced-motion: reduce)').matches;
// "Later": the top card flies off and the next one comes up.
function throwCard(card, item, side) {
  const done = () => { const n = now(); dragging = false; dealt = true; local.set('skip', { day: n.day, keys: [...skipped(n), item.key] }); render(); };
  if (calm()) return done();
  dragging = true; card.classList.add('out'); card.style.translate = `${side * 120}vw 20px`; card.style.rotate = `${side * 14}deg`; setTimeout(done, 260);
}
function swipe(card, item) {
  let x0 = null, y0 = 0, dx = 0, moved = false;
  card.addEventListener('pointerdown', e => { if (!dragging && e.isPrimary) { x0 = e.clientX; y0 = e.clientY; dx = 0; moved = false; } });
  card.addEventListener('pointermove', e => {
    if (x0 === null) return; dx = e.clientX - x0;
    if (!moved) { if (Math.abs(dx) < 10 || Math.abs(dx) < Math.abs(e.clientY - y0)) return; moved = dragging = true; card.classList.remove('back', 'deal'); try { card.setPointerCapture(e.pointerId); } catch { /* the finger already left */ } }
    card.style.translate = `${dx}px 0`; card.style.rotate = `${dx / 26}deg`;
  });
  const end = e => {
    if (x0 === null) return; x0 = null; if (!moved) return;
    if (e.type === 'pointerup' && Math.abs(dx) > 100) return throwCard(card, item, Math.sign(dx));
    dragging = false; card.classList.add('back'); card.style.translate = card.style.rotate = ''; if (missed) render();
  };
  card.addEventListener('pointerup', end); card.addEventListener('pointercancel', end);
  card.addEventListener('click', e => { if (moved) { e.preventDefault(); e.stopPropagation(); moved = false; } }, true);
  card.addEventListener('dragstart', e => e.preventDefault());
}
function first(list, n) {
  const hidden = skipped(n);
  const c = list.filter(x => !hidden.includes(x.key)), high = x => (x.v.priority === 'High' ? 0 : 1);
  const at = x => x.day * 1440 + (x.min ?? 1439), soon = c.filter(x => x.job && at(x.d) - (n.day * 1440 + n.min) <= 48 * 60);
  if (soon.length) return soon[0]; // a closed application cannot be done late, so these come first
  return [...c].sort((a, b) => Math.max(a.d.day, n.day) - Math.max(b.d.day, n.day) || high(a) - high(b) || byDue(a.d, b.d))[0];
}
function today() {
  const n = now();
  const list = [...tasks().filter(t => !t.done && t.due.kind === 'date').map(t => ({ ...t, d: t.due })), ...jobs().filter(j => j.status === 'Not applied' && j.closes.kind === 'date' && !passed(j.closes, n)).map(j => ({ ...j, d: j.closes, job: true }))].filter(x => x.d.day <= n.day + 7).sort((a, b) => byDue(a.d, b.d));
  const late = x => !x.job && passed(x.d, n), f = first(list, n);
  const groups = [['Late', list.filter(late), 'late'], ['Today', list.filter(x => !late(x) && x.d.day === n.day)], ['Next 7 days', list.filter(x => x.d.day > n.day)]];
  const time = f && (f.d.min !== null ? ` at ${clock(f.d.min)}` : '');
  const all = jobs(), sent = all.filter(j => !['Not applied', 'Other'].includes(j.status)).length;
  const hero = f ? [h('div', { class: 'tag' }, h('span', {}, `${f.job ? 'Closes' : late(f) ? 'Was due' : 'Due'} ${dayWord(f.d.day, n)}${time}`), icon(f.job ? 'work' : 'today')),
    h('h1', {}, f.job ? `Apply to ${f.v.Company}` : f.v.title), h('p', {}, f.job ? (/^yes/i.test(f.v['Cover letter ready']) ? 'Your cover letter is ready' : f.v.Role) : f.project),
    (f.job || f.v.priority === 'High') && h('p', { class: 'bis' }, 'Say Bismillah before you start'),
    h('div', { class: 'acts' }, f.job ? jobLink(f) || h('button', { class: 'btn main', onclick: () => editJob(f) }, 'See details') : h('button', { class: 'btn main', onclick: () => tick(f) }, 'Mark as done'), h('button', { class: 'btn later', onclick: e => throwCard(e.target.closest('.hero'), f, -1) }, 'Later'))]
    : [h('h1', {}, state.loaded ? (list.length ? 'That is all for now' : 'Nothing due this week') : 'Welcome to Jarvis'), h('p', {}, state.loaded ? (list.length ? 'You put the rest off until tomorrow. It is still in your list.' : 'Enjoy it, or add something new.') : 'Sign in, then pick your two Sheets once.')];
  const card = h('section', { class: 'hero' + (dealt ? ' deal' : '') }, hero); dealt = false; if (f) swipe(card, f);
  const left = f ? list.filter(x => !skipped(n).includes(x.key)).length : 0;
  return h('div', { class: 'today' }, h('div', { class: 'top' }, h('div', { class: 'date' }, `${weekday(n.day)}, ${short(n.day)}`, state.loaded && h('small', {}, list.length ? `${list.length} to clear this week` : 'All clear')), syncBar()),
    h('div', { class: 'focus' }, notices(), state.loaded && h('ul', { class: 'week', 'aria-label': 'This week' }, Array.from({ length: 7 }, (_, i) => { const d = n.day + i, c = list.filter(x => x.d.day === d).length; return h('li', { class: (i ? '' : 'now ') + (c ? 'd' + Math.min(c, 3) : ''), 'aria-label': `${weekday(d)}, ${c} due` }, weekday(d).slice(0, 3), h('b', {}, short(d).split(' ')[0]), h('i', {})); })), h('div', { class: 'deck' + (left > 2 ? ' more' : left > 1 ? ' two' : '') }, card),
      state.loaded && all.length > 0 && h('div', { class: 'tiles' }, h('a', { class: 'tile panel gauge', href: '#internships' }, core(sent / all.length, sent), h('span', { class: 'what' }, h('b', {}, 'Internships applied'), h('small', {}, `${sent} of ${all.length}`)), icon('go')))),
    h('div', { class: 'lists' }, state.loaded && ideas(n), state.loaded && groups.map(([t, l, c]) => (c && !l.length ? null : group(t, l.map(x => (x.job ? jobRow(x, n, true) : taskRow(x, n))), 'Nothing here', c)))));
}
// The power core as a meter: ten parts light up as the share grows.
const core = (part, words) => {
  const ns = 'http://www.w3.org/2000/svg', s = document.createElementNS(ns, 'svg'), P = (q, a) => [100 + q * Math.sin(a * Math.PI / 180), 100 - q * Math.cos(a * Math.PI / 180)].map(x => x.toFixed(1)).join(' ');
  s.setAttribute('viewBox', '0 0 200 200'); s.setAttribute('class', 'core'); s.setAttribute('aria-hidden', 'true');
  for (let i = 0; i < 10; i++) { const p = document.createElementNS(ns, 'path'), a = i * 36 + 4, b = a + 28; p.setAttribute('d', `M${P(94, a)}A94 94 0 0 1 ${P(94, b)}L${P(68, b)}A68 68 0 0 0 ${P(68, a)}Z`); if (i < Math.round(part * 10) || (part > 0 && !i)) p.setAttribute('class', 'on'); s.append(p); }
  if (words !== undefined) { const t = document.createElementNS(ns, 'text'); t.setAttribute('x', 100); t.setAttribute('y', 118); t.setAttribute('font-size', 52); t.textContent = words; s.append(t); } else { const c = document.createElementNS(ns, 'circle'); c.setAttribute('cx', 100); c.setAttribute('cy', 100); c.setAttribute('r', 34); s.append(c); }
  return s;
};
const page = (title, act, ...body) => h('div', { class: 'page' }, h('div', { class: 'top' }, h('h1', {}, title), syncBar()), notices(), act, ...body);
const segs = (part, count, label) => h('div', { class: 'seg', role: 'img', 'aria-label': label }, Array.from({ length: count }, (_, i) => h('i', { class: i < Math.round(part * count) || (part > 0 && !i) ? 'on' : '' })));
const bar = v => { const m = /^\s*(\d+(?:\.\d+)?)\s*%?\s*$/.exec(v); return m && h('div', { class: 'prog' }, segs(Math.min(100, +m[1]) / 100, 16, 'Progress'), h('span', {}, `${m[1]}%`)); };
const group = (title, rows, empty, cls = '') => h('section', { class: cls }, h('h2', {}, title, h('span', {}, rows.length)), h('div', { class: 'panel' }, rows.length ? rows : h('p', { class: 'none' }, empty)));
function projectsPage() {
  const all = tasks(), list = projects(), loose = all.filter(t => !t.v['project id'] && !t.done), n = now();
  return page('Projects', h('button', { class: 'btn main', id: 'newp', onclick: () => bismillah('before you start', goOn('Bismillah, start', () => editProject())) }, 'New project'),
    h('div', { class: 'cards' }, list.map(p => { const mine = all.filter(t => t.v['project id'] === p.key && !t.done); return h('a', { class: 'card', href: '#project/' + encodeURIComponent(p.key), id: 'p-' + p.key }, h('b', {}, p.v.name), h('small', {}, [p.v.status, `${mine.length} open task${mine.length === 1 ? '' : 's'}`, p.waiting && 'Waiting to save'].filter(Boolean).join(', ')), bar(p.v.progress), p.v['next step'] && h('p', {}, 'Next: ' + p.v['next step'])); })),
    !list.length && state.loaded && h('p', { class: 'none' }, 'No projects yet. Add your first one.'),
    loose.length ? group('Tasks with no project', loose.sort((a, b) => byDue(a.due, b.due)).map(t => taskRow(t, n, ''))) : null,
    notes('').length ? group('Other notes', notes('').map(noteRow)) : null);
}
function projectPage(id) {
  const p = projects().find(x => x.key === id); if (!p) return page('Project not found', h('a', { class: 'btn', href: '#projects' }, 'All projects'));
  const mine = tasks().filter(t => t.v['project id'] === id).sort((a, b) => byDue(a.due, b.due)), open = mine.filter(t => !t.done), done = mine.filter(t => t.done), n = now();
  return page(p.v.name, h('div', { class: 'acts' }, h('button', { class: 'btn main', id: 'newt', onclick: () => editTask(null, { 'project id': id }) }, 'Add task'), h('button', { class: 'btn', id: 'newn', onclick: () => editNote(null, { about: id }) }, 'Add note'), h('button', { class: 'btn', id: 'editp', onclick: () => editProject(p) }, 'Edit project'), h('button', { class: 'btn', id: 'askp', onclick: () => chat.about(shareProject(p), 'What should I do next on this project, and why?') }, 'Ask AI'), linkOut(p.v['Drive link'], 'Open Drive'), linkOut(p.v['chat link'], 'Open chat')),
    h('p', { class: 'lead' }, [p.v.status, p.v['next step'] && 'Next: ' + p.v['next step']].filter(Boolean).join('. ')), bar(p.v.progress),
    group('To do', open.map(t => taskRow(t, n, '')), 'No open tasks'),
    notes(id).length ? group('Notes', notes(id).map(noteRow)) : null,
    done.length ? group('Done', done.map(t => taskRow(t, n, ''))) : null);
}
let find = '', type = 'All';
function jobsPage() {
  const n = now(), q = find.trim().toLowerCase(), list = jobs().filter(j => (type === 'All' || j.v.Type.trim().toLowerCase() === type.toLowerCase()) && (!q || ['Company', 'Role', 'Office area', 'Notes', 'Type'].some(c => (j.v[c] || '').toLowerCase().includes(q))));
  const sort = (a, b) => passed(a.closes, n) - passed(b.closes, n) || byDue(a.closes, b.closes) || a.v.Company.localeCompare(b.v.Company);
  const groups = [...S.STATUSES, 'Other'].map(s => [s, list.filter(j => j.status === s).sort(sort)]), empty = groups.filter(([s, l]) => s !== 'Other' && !l.length).map(([s]) => s);
  return page('Internships', h('div', { class: 'filters' }, h('input', { type: 'search', id: 'find', value: find, placeholder: 'Search', 'aria-label': 'Search internships', oninput: e => { find = e.target.value; render(); } }), h('div', { class: 'chips glass', role: 'group', 'aria-label': 'Type' }, ['All', 'BA', 'Backup'].map(t => h('button', { id: 'type-' + t, 'aria-pressed': String(type === t), onclick: () => { type = t; render(); } }, t)))),
    h('div', { class: 'board' }, groups.filter(([, l]) => l.length).map(([s, l]) => group(s, l.map(j => jobRow(j, n))))), empty.length ? h('p', { class: 'none' }, `Empty: ${empty.join(', ')}`) : null);
}

const learn = makeLearn({ h, icon, segs, group, rows: () => S.view('Learn'), ask: (s, words) => chat.about(s, words),
  save: (l, set, fresh) => S.change([logged(fresh ? 'add' : 'edit', 'Learn', l.id, fresh ? { id: l.id, lesson: l.title, ...set } : set, `Finished lesson: ${l.title}, score ${set.score}`)]).catch(() => toast('This device could not store your score.')) });

const files = F.makeFiles({ h, icon, page, group, openSheet, closeSheet, toast, field, redraw: () => render(), ask: (s, words) => chat.about(s, words), hidden: [S.HUB_NAME, TRACKER_NAME], handIn: (w, f) => spectrum.handInFile(w, f) });
// Keeps the latest Spectrum news in the hub Sheet, so Claude can read it without your Spectrum sign-in.
const feed = async o => {
  const cut = (t, n) => (t.length > n ? t.slice(0, n) + '...' : t), at = s => stamp(s * 1000), line = t => t.replace(/\s+/g, ' ').trim(), old = new Map(S.view('Spectrum').map(r => [r.key, r.v]));
  const now2 = o ? { deadlines: o.due.map(e => `${at(e.at)} | ${line(e.course)} | ${line(e.name)}`).join('\n') || 'None', news: o.news.map(x => `${at(x.at)} | ${line(x.course || 'Spectrum')} | ${line(x.title)}${x.by ? ` | ${line(x.by)}` : ''}\n${cut(x.text, 900)}`).join('\n\n') || 'None', courses: o.courses.filter(c => !c.end || c.end * 1000 > Date.now()).map(c => `${line(c.code)} | ${line(c.name)}`).join('\n') || 'None' } : { deadlines: '', news: '', courses: '' };
  await S.change(Object.entries(now2).map(([id, t]) => [id, cut(t, 20000).trim()]).filter(([id, t]) => (old.get(id)?.text ?? '').trim() !== t || (o && Date.now() - Date.parse((old.get(id)?.['checked at'] || '2000-01-01 00:00').replace(' ', 'T') + ':00+08:00') > 36e5)).map(([id, t]) => ({ kind: 'add', tab: 'Spectrum', key: id, set: { id, text: t, 'checked at': stamp() }, quiet: true })));
};
const spectrum = makeSpectrum({ feed, h, icon, group, page, openSheet, closeSheet, toast, bismillah, redraw: () => render(), ask: (s, words) => chat.about(s, words), hasTask: id => S.view('Tasks').some(t => t.key === id), myFiles: F.list, exportAs: F.exportAs, linkFile: F.link, keepFor: F.keepFor, startDoc: async (name, kind, work) => { const f = await F.create(name, kind, work); closeSheet(true); location.hash = `#${kind}/${f.id}`; },
  addTasks: list => S.change(list.map(t => logged('add', 'Tasks', t.id, { id: t.id, 'project id': '', title: t.title, 'due date': t.due, priority: 'Normal', done: 'FALSE' }, `Added task from Spectrum: ${t.title}`))).then(() => toast(`Added ${list.length} task${list.length > 1 ? 's' : ''}`), () => toast('This device could not store the tasks.')),
  toDrive: async (file, kind, work) => { const r = await F.upload(file, kind, work); if (kind) { closeSheet(true); location.hash = `#${kind === 'document' ? 'doc' : 'sheet'}/${r.id}`; } } });
// Every page, and the ones you chose for the bottom bar. More always stays, so nothing can get lost.
const VERSION = 20; // the same number as in sw.js
const PAGES = [['today', 'Today', 'today', 'What is due'], ['projects', 'Projects', 'projects', 'Tasks and notes'], ['internships', 'Jobs', 'work', 'Your internship list'], ['ask', 'Ask', 'chat', 'Free AI chat'], ['spectrum', 'Spectrum', 'cap', 'Courses, deadlines and handing in'], ['files', 'Files', 'grid', 'Write and edit Docs and Sheets'], ['learn', 'Learn', 'learn', 'Short lessons']], MOST = 4;
const inBar = () => { const l = local.get('bar'), ok = Array.isArray(l) ? [...new Set(l)].filter(k => PAGES.some(p => p[0] === k)).slice(0, MOST) : []; return ok.length ? ok : ['today', 'projects', 'internships', 'ask']; };
const ordered = () => { const b = inBar(); return [...b.map(k => PAGES.find(p => p[0] === k)), ...PAGES.filter(p => !b.includes(p[0]))]; };
const setBar = l => { local.set('bar', l); render(); };
const move = (k, by) => { const b = inBar(), i = b.indexOf(k); [b[i], b[i + by]] = [b[i + by], b[i]]; setBar(b); };
const swap = k => { const b = inBar(), on = b.includes(k); if (on && b.length === 1) return toast('Keep at least one page in the bar.'); if (!on && b.length === MOST) return toast(`The bar holds ${MOST} pages. Take one out first.`); setBar(on ? b.filter(x => x !== k) : [...b, k]); };
const barSettings = () => { const b = inBar(); return h('section', { class: 'bar-set' }, h('h2', {}, 'Bottom bar'), h('div', { class: 'panel' }, ordered().map(([k, t, i]) => { const at = b.indexOf(k), on = at >= 0; return h('div', { class: 'row' },
  h('button', { class: 't-check', role: 'checkbox', 'aria-checked': String(on), 'aria-label': `${t} in the bar`, id: 'bar-' + k, onclick: () => swap(k) }, icon('today')), h('span', { class: 'set' }, icon(i), t),
  on && h('button', { class: 'arrow', id: 'bar-up-' + k, 'aria-label': `Move ${t} earlier`, disabled: !at, onclick: () => move(k, -1) }, icon('up')), on && h('button', { class: 'arrow', id: 'bar-down-' + k, 'aria-label': `Move ${t} later`, disabled: at === b.length - 1, onclick: () => move(k, 1) }, icon('fall'))); })),
  h('p', { class: 'note' }, `Tick up to ${MOST} pages and use the arrows to change their order. More always stays. This is saved on this device only.`)); };
// Things only the Android app can do. The app opens the hub with ?app, and these links go back to it.
if (new URLSearchParams(location.search).has('app')) { sessionStorage.setItem('tablet', '1'); history.replaceState(null, '', location.pathname + location.hash); }
const TOOLS = [['talk', 'Talk to Jarvis', 'mic', 'Or just say Jarvis'], ['reminders', 'Reminders', 'bell', 'What Jarvis will remind you of'], ['focus', 'Focus timer', 'timer', 'Closes the apps that distract you'], ['camera', 'Camera', 'eye', 'Point at something and ask about it'], ['home', 'Tablet tools', 'tools', 'Work mode, Spectrum alerts and settings']];
if (sessionStorage.getItem('tablet')) local.set('tablet', true); // signing out clears one, coming back from Google keeps the other
const tools = () => (sessionStorage.getItem('tablet') || local.get('tablet') ? TOOLS : []);
const morePage = () => page('More', null, tools().length ? h('section', {}, h('h2', {}, 'On this tablet'), h('div', { class: 'panel' }, tools().map(([k, t, i, d]) => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon(i)), h('a', { class: 'open', href: 'jarvis-app://' + k, id: 'tool-' + k }, h('span', { class: 'what' }, h('b', {}, t), h('small', {}, d)), icon('go')))))) : null, h('section', {}, h('div', { class: 'panel' }, PAGES.filter(p => !inBar().includes(p[0])).map(([k, t, i, d]) => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon(i)), h('a', { class: 'open', href: '#' + k, id: 'more-' + k }, h('span', { class: 'what' }, h('b', {}, t), h('small', {}, d)), icon('go')))))), barSettings(), h('section', {}, h('h2', {}, 'Colour'), colours()), h('section', {}, h('h2', {}, 'App'), h('div', { class: 'panel' }, h('div', { class: 'row' }, h('span', { class: 'mark' }, icon('sync')), h('button', { class: 'open', id: 'update', onclick: update }, h('span', { class: 'what' }, h('b', {}, 'Check for updates'), h('small', {}, `Version ${VERSION}`)))))));
// Asks the website which version is newest, then moves to it.
async function update() {
  toast('Checking');
  try {
    const r = await fetch('sw.js', { cache: 'no-store' }), now = Number(/jarvis-shell-(\d+)/.exec(r.ok ? await r.text() : '')?.[1]); if (!now) throw 0;
    if (now === VERSION) return toast('You have the newest version.');
    const reg = await navigator.serviceWorker?.getRegistration(); await reg?.update(); toast(`Version ${now} is ready.`, () => location.reload(), 'Reload');
  } catch { toast(navigator.onLine ? 'Could not check. Try again.' : 'You are offline.'); }
}

// The Android app opens #add/title/date with a task filled in. Nothing is saved until you press Add task.
function fromApp() {
  if (state.status === 'signin' || sheet.open || !(projects().length || state.status === 'idle')) return; // signing in comes back to the same link
  const [title, due] = location.hash.slice(5).split('/').map(x => { try { return decodeURIComponent(x); } catch { return ''; } });
  history.replaceState(null, '', '#today');
  setTimeout(() => editTask(null, { title: (title || '').slice(0, 300), 'due date': /^\d{4}-\d\d-\d\d( \d\d:\d\d)?$/.test(due || '') ? due : '' }));
}

let lastView = '';
function render() {
  if (dragging) { missed = true; return; } // never pull a card away from under a finger
  missed = false;
  if (location.hash.startsWith('#add/')) fromApp();
  const [view, id, extra] = (location.hash.slice(1) || 'today').split('/'), at = document.activeElement?.id, sel = at === 'find' ? $('find').selectionStart : null;
  const tab = { project: 'projects', lesson: 'learn', course: 'spectrum', assign: 'spectrum', doc: 'files', sheet: 'files' }[view] || view;
  $('nav').replaceChildren(h('b', { class: 'logo' }, core(1), 'Jarvis'), ...[...ordered(), ['more', 'More', 'more']].map(([k, t, i]) => h('a', { href: '#' + k, id: 'nav-' + k, class: k === 'more' ? 'phone' : inBar().includes(k) ? '' : 'wide', 'aria-label': t, 'aria-current': (tab === k || (k === 'more' && !inBar().includes(tab))) && 'page' }, icon(i), h('span', {}, t))), tools().length ? h('div', { class: 'tools', role: 'group', 'aria-label': 'On this tablet' }, tools().map(([k, t, i]) => h('a', { href: 'jarvis-app://' + k, id: 'nav-tool-' + k }, icon(i), h('span', {}, t)))) : '');
  if (!$('nav-add')) $('nav').after(h('button', { id: 'nav-add', 'aria-label': 'Quick add', onclick: quick }, icon('add'), h('span', {}, 'Quick add')));
  const y = scrollY;
  if (view !== 'doc' && view !== 'sheet') files.close();
  if (view === 'ask') { if ($('main').firstChild !== chat.el) { $('main').replaceChildren(chat.el); chat.show(); } } else if (view === 'doc' || view === 'sheet') { const e = files.editor(view, id); if ($('main').firstChild !== e) $('main').replaceChildren(e); } else if (view === 'lesson') { const e = learn.lesson(id); if ($('main').firstChild !== e) $('main').replaceChildren(e); } else $('main').replaceChildren(view === 'projects' ? projectsPage() : view === 'project' ? projectPage(decodeURIComponent(id || '')) : view === 'internships' ? jobsPage() : view === 'more' ? morePage() : view === 'spectrum' ? spectrum.home() : view === 'course' ? spectrum.course(id) : view === 'assign' ? spectrum.assign(id, extra) : view === 'files' ? files.home() : view === 'learn' ? page('Learn', null, ...learn.home()) : today());
  document.body.dataset.view = view;
  if (at && !sheet.open) { const e = $(at); e?.focus({ preventScroll: true }); if (sel !== null) e?.setSelectionRange(sel, sel); }
  scrollTo(0, location.hash === lastView ? y : 0); lastView = location.hash;
}

const aiBack = ai.returned(), back = g.returned();
await S.load().catch(() => { state.problem = 'This device could not open its saved copy.'; });
S.onChange(render);
addEventListener('hashchange', () => (document.startViewTransition && !calm() ? document.startViewTransition(render).ready.catch(() => {}) : render()));
if (!g.token()) state.status = navigator.onLine ? 'signin' : 'offline';
await chat.load(); render(); if (back) toast(back);
aiBack?.then(m => { chat.show(); toast(m); });
S.start(); spectrum.wake(); document.addEventListener('visibilitychange', () => { if (!document.hidden) spectrum.wake(); });
navigator.storage?.persist?.();
setInterval(() => { if (!document.hidden && !sheet.open && !g.token() && state.status === 'idle') { state.status = 'signin'; render(); } }, 5000);
// Tablets keep the app open for days, so look for a new version each time you come back, and switch to it when nothing is in the middle.
if ('serviceWorker' in navigator) {
  let had = !!navigator.serviceWorker.controller, fresh = false, touched = Date.now();
  const sw = navigator.serviceWorker.register('sw.js', { updateViaCache: 'none' }).catch(() => null), look = () => sw.then(r => r?.update()).catch(() => {});
  const free = () => ['', 'today', 'projects', 'project', 'internships', 'more', 'spectrum', 'files', 'learn'].includes(location.hash.slice(1).split('/')[0]) && !sheet.open && !dragging && !/^(INPUT|TEXTAREA|SELECT)$/.test(document.activeElement?.tagName) && (document.hidden || Date.now() - touched > 4000);
  const turnOver = () => { if (fresh && free()) { fresh = false; location.reload(); } };
  for (const e of ['pointerdown', 'keydown', 'scroll']) addEventListener(e, () => { touched = Date.now(); }, { passive: true, capture: true });
  navigator.serviceWorker.addEventListener('controllerchange', () => { if (!had) { had = true; return; } fresh = true; if (!free()) toast('A new version is ready.', () => location.reload(), 'Reload'); turnOver(); });
  document.addEventListener('visibilitychange', () => { turnOver(); if (!document.hidden) look(); });
  setInterval(turnOver, 3000); setInterval(look, 18e5);
}
