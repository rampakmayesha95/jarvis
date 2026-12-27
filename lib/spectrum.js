// The Spectrum screens.
import * as M from './moodle.js';
import * as claude from './claude.js';
import { now, nice, clock, iso } from './dates.js';
const EDIT = { doc: 'document', docx: 'document', odt: 'document', rtf: 'document', xls: 'spreadsheet', xlsx: 'spreadsheet', ods: 'spreadsheet', csv: 'spreadsheet' };
export const editable = name => EDIT[name.split('.').pop().toLowerCase()];
const size = n => (n > 1048576 ? `${(n / 1048576).toFixed(1)} MB` : n ? `${Math.max(1, Math.round(n / 1024))} KB` : '');
const when = s => { if (!s) return ''; const n = now(s * 1000); return `${nice(n.day)}, ${clock(n.min)}`; };

export function makeSpectrum({ h, icon, group, page, openSheet, closeSheet, toast, redraw, ask, bismillah, addTasks, hasTask, toDrive, myFiles, exportAs, startDoc, linkFile, keepFor, feed }) {
  let o = null, busy = false, problem = '', tab = localStorage.getItem('jarvis-sp-tab') || 'deadlines'; const cache = new Map();
  const row = (name, sub, act, right, ic = 'note') => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon(ic)), h('button', { class: 'open', onclick: act }, h('span', { class: 'what' }, h('b', {}, name), sub && h('small', {}, sub)), right && h('time', {}, right)));
  const say = e => { problem = e.message; if (e.code === 'signin') cache.clear(); redraw(); };
  const sharing = () => localStorage.getItem('jarvis-sp-share') !== 'off';
  // Looks at Spectrum when Jarvis opens, so the news stays fresh without visiting this page.
  async function wake() { if (!M.connected() || busy || !navigator.onLine) return; o ||= await M.saved().catch(() => null); if (!o || Date.now() - o.at > 600000) refresh(); }
  async function refresh() { if (busy || !M.connected()) return; busy = true; problem = ''; try { o = await M.overview(); if (sharing()) feed(o).catch(() => {}); } catch (e) { say(e); } busy = false; redraw(); }
  const get = (key, load, again) => { const c = cache.get(key); if (!c || again) { const e = { value: c?.value, wait: true }; cache.set(key, e); load().then(v => { e.value = v; }, x => { e.error = x.message; if (x.code === 'signin') problem = x.message; }).finally(() => { e.wait = false; redraw(); }); return e; } return c; };
  const trouble = (text, again) => text && h('div', { class: 'notice' }, h('p', {}, text), h('button', { class: 'btn', onclick: again }, 'Try again'));

  function connect() {
    const box = h('input', { onpaste: e => { const l = M.findLink(e.clipboardData?.getData('text/html')); if (l) { e.preventDefault(); box.value = l; } }, autocomplete: 'off', placeholder: 'Paste the link here', 'aria-label': 'Spectrum link' }), err = h('p', { class: 'error', role: 'alert' }), go = h('button', { class: 'btn main', id: 'sp-go', type: 'submit' }, 'Connect');
    openSheet('Connect Spectrum', h('form', { onsubmit: async e => { e.preventDefault(); err.textContent = ''; go.disabled = true; try { await M.connect(box.value); box.value = ''; closeSheet(true); toast('Spectrum is connected'); refresh(); } catch (x) { err.textContent = x.message; } go.disabled = false; } },
      h('ol', { class: 'steps' }, h('li', {}, 'Open Spectrum below and sign in with Microsoft, as you always do.'), h('li', {}, 'If your phone says it cannot open the page, tap OK. That is normal.'), h('li', {}, 'Select the blue words "Click here if the app does not open automatically", then choose Copy.'), h('li', {}, 'Come back here, tap Paste, then Connect.')),
      h('a', { class: 'btn main', href: M.signInPage(), target: '_blank', rel: 'noopener noreferrer' }, 'Open Spectrum', icon('out')), h('p', { class: 'warn' }, 'The link works like a key to your Spectrum. Paste it only here, never in a chat.'), box, h('button', { type: 'button', class: 'btn', onclick: async () => { try { let html = '', words = ''; for (const i of await navigator.clipboard.read()) { if (i.types.includes('text/html')) html += await (await i.getType('text/html')).text(); if (i.types.includes('text/plain')) words = await (await i.getType('text/plain')).text(); } box.value = M.findLink(html) || words; if (!box.value) throw 0; } catch { box.focus(); toast('Hold the box and choose Paste.'); } } }, 'Paste'), err, go));
  }
  function home() {
    if (!M.connected()) return page('Spectrum', null, h('section', { class: 'hero learn' }, h('h1', {}, 'Your courses, inside Jarvis'), h('p', {}, 'Open notes, see deadlines and grades, and hand in work.'), h('div', { class: 'acts' }, h('button', { class: 'btn main', id: 'sp-connect', onclick: connect }, 'Connect Spectrum'))), problem && h('div', { class: 'notice' }, h('p', {}, problem)), h('div', { class: 'notice' }, h('p', {}, 'You sign in on the real Spectrum page. Jarvis never sees your password. It keeps an access key on this device only.')));
    if (!o && !busy && !problem) M.saved().then(s => { if (s) { o = s; redraw(); } refresh(); });
    if (!o) return page('Spectrum', null, trouble(problem, refresh) || h('p', { class: 'none' }, 'Loading your courses'));
    if (Date.now() - o.at > 600000 && !busy && !problem) setTimeout(refresh);
    const t = Date.now() / 1000, live = o.courses.filter(c => !c.end || c.end > t), old = o.courses.filter(c => c.end && c.end <= t), fresh = o.due.filter(e => e.at > t && !hasTask('t-sp-' + e.id));
    const courseRow = c => row(c.name, c.code, () => { location.hash = '#course/' + c.id; }, '', 'learn'), pick = k => () => { tab = k; localStorage.setItem('jarvis-sp-tab', k); redraw(); };
    const tabs = h('div', { class: 'chips glass sp-tabs', role: 'group', 'aria-label': 'Show' }, [['deadlines', 'Deadlines'], ['courses', 'Courses'], ['news', 'News']].map(([k, t]) => h('button', { id: 'sp-' + k, 'aria-pressed': String(tab === k), onclick: pick(k) }, t)));
    const add = tab === 'deadlines' && fresh.length > 0 && h('button', { class: 'btn main', id: 'sp-tasks', onclick: () => addTasks(fresh.map(e => { const n = now(e.at * 1000); return { id: 't-sp-' + e.id, title: `${e.name} (${e.course})`.slice(0, 300), due: `${iso(n.day)} ${clock(n.min)}` }; })) }, `Add ${fresh.length} deadline${fresh.length > 1 ? 's' : ''} to my tasks`);
    const shown = tab === 'courses' ? [group('Courses', live.map(courseRow), 'No courses'), old.length ? group('Finished courses', old.map(courseRow)) : null]
      : tab === 'news' ? [group('News', o.news.map(x => row(x.title, [x.course, when(x.at)].filter(Boolean).join(', '), () => openSheet(x.title, [x.by && h('p', { class: 'lead' }, `${x.by}, ${x.course}`), h('p', { class: 'text pre' }, x.text)]), '', 'chat')), 'No news'),
        h('div', { class: 'notice' }, h('p', {}, sharing() ? 'Claude can read your deadlines and news. Jarvis keeps a copy in your private Project Hub Data Sheet, never your access key.' : 'Claude cannot read your Spectrum news.'), h('button', { class: 'btn', id: 'sp-share', onclick: () => { const off = sharing(); localStorage.setItem('jarvis-sp-share', off ? 'off' : 'on'); feed(off ? null : o).catch(() => {}); redraw(); } }, sharing() ? 'Stop sharing' : 'Share with Claude'))]
        : group('Deadlines', o.due.map(e => row(e.name, e.course, () => (e.kind === 'assign' && e.cm ? (location.hash = `#assign/${e.courseId}/${e.cm}`) : outside(e.name, e.url)), when(e.at), 'today')), 'Nothing with a date');
    return page('Spectrum', tabs, trouble(problem, refresh), add && h('div', { class: 'acts' }, add), h('div', { class: 'board' }, shown), h('div', { class: 'acts' }, h('button', { class: 'btn', onclick: refresh }, busy ? 'Checking' : 'Check now'), h('button', { class: 'btn quiet', onclick: () => { if (confirm('Disconnect Spectrum on this device?')) { M.disconnect(); o = null; cache.clear(); redraw(); } } }, 'Disconnect')));
  }
  const outside = (title, url) => openSheet(title, [h('p', { class: 'lead' }, 'This part only works on the Spectrum website.'), url && new URL(url).origin === M.SITE ? h('a', { class: 'btn main', href: url, target: '_blank', rel: 'noopener noreferrer' }, 'Open in Spectrum', icon('out')) : null]);
  const give = async x => { if (navigator.canShare?.({ files: [x] })) { try { await navigator.share({ files: [x] }); } catch (e) { if (e.name === 'NotAllowedError') return 'Ready. Tap again to open it.'; if (e.name !== 'AbortError') throw e; } } else { const a = h('a', { download: x.name }); a.href = URL.createObjectURL(x); a.click(); } };
  function openFile(f, work) {
    const note = h('p', { class: 'lead' }, size(f.size)), kind = editable(f.name), run = act => async e => { const b = e.currentTarget; b.disabled = true; note.textContent = 'Working on it'; try { note.textContent = await act() || size(f.size); } catch (x) { note.textContent = x.message; } b.disabled = false; };
    let ready = null; const load = async () => (ready ??= await M.download(f));
    const show = h('div', {}); if (/^text\/plain|^image\/(png|jpe?g|gif|webp)$/.test(f.type) && f.size < 8e6) load().then(async x => { if (/^image/.test(f.type)) { const i = h('img', { alt: f.name, class: 'shot' }); i.src = URL.createObjectURL(x); show.append(i); } else show.append(h('pre', {}, await x.text())); }).catch(x => { note.textContent = x.message; });
    openSheet(f.name, [note, show, kind && h('button', { class: 'btn main', onclick: run(async () => { await toDrive(await load(), kind, work); if (work) cache.delete('w'); }) }, work ? 'Edit a copy for this assignment' : 'Make a copy and edit it here'),
      h('button', { class: 'btn' + (kind ? '' : ' main'), onclick: run(async () => give(await load())) }, 'Open or save'), h('button', { class: 'btn', onclick: run(async () => { await toDrive(await load(), null); return 'Saved to your Google Drive.'; }) }, 'Save to Google Drive')]);
  }
  function openModule(m, course) {
    if (m.modname === 'assign') return void (location.hash = `#assign/${course}/${m.id}`);
    const files = (m.contents || []).filter(c => c.type === 'file' && c.fileurl).map(M.file);
    if (m.modname === 'resource' && files.length === 1) return openFile(files[0]);
    if (m.modname === 'url' && m.contents?.[0]) { let ok = false; try { ok = /^https?:$/.test(new URL(m.contents[0].fileurl).protocol); } catch { /* not a link */ } return openSheet(m.name, ok ? h('a', { class: 'btn main', href: m.contents[0].fileurl, target: '_blank', rel: 'noopener noreferrer' }, 'Open link', icon('out')) : 'This link does not work.'); }
    if (m.modname === 'forum') { openSheet(m.name, h('p', { class: 'none' }, 'Loading')); return M.discussions(m.instance).then(l => openSheet(m.name, l.length ? l.map(d => h('details', {}, h('summary', {}, h('b', {}, d.title), h('small', {}, `${d.by}, ${when(d.at)}`)), h('p', { class: 'pre' }, d.text))) : h('p', { class: 'none' }, 'No posts yet')), e => openSheet(m.name, h('p', {}, e.message))); }
    if (m.modname === 'page' && files[0]) { openSheet(m.name, h('p', { class: 'none' }, 'Loading')); return M.download(files.find(f => /index\.html$/.test(f.name)) || files[0]).then(async f => openSheet(m.name, h('p', { class: 'pre' }, M.plain(await f.text()))), e => openSheet(m.name, h('p', {}, e.message))); }
    if (files.length) return openSheet(m.name, h('div', { class: 'panel' }, files.map(f => row(f.name, size(f.size), () => openFile(f)))));
    outside(m.name, m.url);
  }
  function course(id) {
    id = Number(id); const c = o?.courses.find(x => x.id === id), e = get('c' + id, () => M.contents(id)); if (!o && !busy && !problem) M.saved().then(s => { if (o) return; if (s) { o = s; redraw(); } else refresh(); });
    return page(c?.name || 'Course', h('div', { class: 'acts' }, h('a', { class: 'btn', href: '#spectrum' }, 'All courses'), o && h('button', { class: 'btn', onclick: () => { openSheet('Grades', h('p', { class: 'none' }, 'Loading')); M.grades(id, o.user).then(l => openSheet('Grades', l.length ? h('dl', {}, l.map(g => [h('dt', {}, g.name), h('dd', {}, `${g.grade}${g.grade !== '-' && g.max ? ` out of ${g.max}` : ''}${g.words ? '\n' + g.words : ''}`)])) : h('p', { class: 'none' }, 'No grades yet')), x => openSheet('Grades', h('p', {}, x.message))); } }, 'Grades'), h('button', { class: 'btn', onclick: () => { get('c' + id, () => M.contents(id), true); } }, 'Check now')), trouble(e.error, () => get('c' + id, () => M.contents(id), true)),
      e.value ? h('div', { class: 'board' }, e.value.filter(s => s.modules?.length).map(s => group(M.plain(s.name), s.modules.map(m => (m.modname === 'label' ? h('p', { class: 'none pre' }, M.plain(m.description || m.name)) : row(M.plain(m.name), { resource: 'File', folder: 'Folder', assign: 'Assignment', forum: 'Posts', quiz: 'Quiz', url: 'Link', page: 'Page' }[m.modname] || m.modplural || m.modname, () => openModule(m, id), '', { assign: 'today', forum: 'chat', folder: 'projects' }[m.modname] || 'note')))))) : !e.error && h('p', { class: 'none' }, 'Loading'));
  }
  function assign(cid, cm) {
    const key = `a${cid}/${cm}`, load = () => M.assignment(Number(cid), Number(cm)), e = get(key, load), a = e.value, web = `${M.SITE}/mod/assign/view.php?id=${Number(cm)}`;
    if (!a) return page('Assignment', null, trouble(e.error, () => get(key, load, true)) || h('p', { class: 'none' }, 'Loading'), e.error && h('a', { class: 'btn', href: web, target: '_blank', rel: 'noopener noreferrer' }, 'Open in Spectrum'));
    const work = { course: Number(cid), cm: Number(cm) }, edit = a.canEdit && (a.takesFiles || a.mixed), w = edit && get('w', myFiles), mineNow = (w?.value || []).filter(f => Number(f.work?.cm) === work.cm);
    const state = { new: 'Not handed in', draft: 'Saved as a draft, not submitted yet', submitted: 'Handed in', reopened: 'Reopened' }[a.status] || a.status;
    return page(a.name, h('div', { class: 'acts' }, a.takesFiles && a.canEdit ? h('button', { class: 'btn main', id: 'hand-in', onclick: () => choose(a, key, load) }, a.mine.length ? 'Send a different file' : 'Hand in a file') : null, a.takesText && a.canEdit ? h('button', { class: 'btn main', id: 'write', onclick: () => write(a, key, load) }, a.written ? 'Change my answer' : 'Write my answer') : null, a.status === 'draft' && a.canSubmit ? h('button', { class: 'btn main', id: 'final', onclick: () => final(a, key, load) }, 'Submit for marking') : null, h('button', { class: 'btn', onclick: () => ask({ id: '', kind: 'Assignment', label: a.name, text: `Assignment: ${a.name}\nDue: ${when(a.due) || 'not stated'}\n\n${a.text}` }, 'Explain what this assignment asks for in simple words. Then list the steps to do it, one action per line.') }, 'Ask AI'), h('button', { class: 'btn', id: 'to-claude', onclick: () => hand(a, work, web) }, 'Hand to Claude'), h('a', { class: 'btn', href: web, target: '_blank', rel: 'noopener noreferrer' }, 'Open in Spectrum')), trouble(e.error, () => get(key, load, true)),
      h('dl', {}, h('dt', {}, 'Status'), h('dd', {}, h('b', { id: 'sp-status' }, state), a.changed && a.status !== 'new' ? `, ${when(a.changed)}` : ''), h('dt', {}, 'Due'), h('dd', {}, when(a.due) || 'Not stated'), a.cutoff ? [h('dt', {}, 'Closes for good'), h('dd', {}, when(a.cutoff))] : '', a.team ? [h('dt', {}, 'Group work'), h('dd', {}, 'What you hand in counts for your whole group.')] : '', a.grade ? [h('dt', {}, 'Grade'), h('dd', {}, a.grade)] : ''),
      edit ? h('section', {}, h('h2', {}, 'My work'), h('div', { class: 'panel' }, mineNow.length ? mineNow.map(f => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon(f.kind === 'doc' ? 'note' : 'grid')), h('a', { class: 'open', href: `#${f.kind}/${f.id}` }, h('span', { class: 'what' }, h('b', {}, f.name), h('small', {}, 'Tap to edit'))), a.takesFiles ? h('button', { class: 'btn small', onclick: () => send(a, key, load, f) }, 'Hand in') : null)) : h('p', { class: 'none' }, w.error ? [w.error + ' ', h('button', { class: 'btn small', onclick: () => { get('w', myFiles, true); redraw(); } }, 'Try again')] : w.value ? 'Write it here in Jarvis, then hand it in from the same place.' : 'Loading')),
        h('div', { class: 'acts after-panel' }, h('button', { class: 'btn', id: 'start-doc', onclick: () => begin(a, work, 'doc') }, 'Start a doc'), h('button', { class: 'btn', onclick: () => begin(a, work, 'sheet') }, 'Start a sheet'), h('button', { class: 'btn', id: 'use-file', onclick: () => useMine(w, work) }, 'Use one I have'))) : null,
      a.written ? h('section', {}, h('h2', {}, 'My answer'), h('div', { class: 'panel answer pre' }, M.plain(a.written))) : null,
      a.mine.length ? group('What you handed in', a.mine.map(f => row(f.name, size(f.size), () => openFile(f, work)))) : null, a.text ? h('section', {}, h('h2', {}, 'Instructions'), h('div', { class: 'panel answer pre' }, a.text)) : null, a.links.length ? group('Links in the instructions', a.links.map(l => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon('out')), h('a', { class: 'open', href: l.url, target: '_blank', rel: 'noopener noreferrer' }, h('span', { class: 'what' }, h('b', {}, l.name)))))) : null, a.files.length ? group('Files from your lecturer', a.files.map(f => row(f.name, size(f.size), () => openFile(f, work)))) : null, !a.takesFiles && !a.takesText && a.canEdit ? h('p', { class: 'none' }, a.mixed ? 'This assignment wants typed text and files together. Use Open in Spectrum to hand it in.' : 'This assignment does not take files. Use Open in Spectrum to answer it.') : null);
  }
  const ends = a => { const l = a.types.split(/[\s,;]+/).filter(Boolean); return l.length && l.every(x => x.startsWith('.')) ? l.map(x => x.toLowerCase()) : null; };
  function fits(a, files) { // throws in plain words when Spectrum would refuse the files
    const ok = ends(a), big = a.maxSize && files.find(f => f.size > a.maxSize), odd = ok && files.find(f => !ok.some(x => f.name.toLowerCase().endsWith(x)));
    if (!files.length) throw new Error('Choose a file first.'); if (files.length > a.max) throw new Error(`This assignment takes ${a.max} file${a.max > 1 ? 's' : ''} at most.`);
    if (big) throw new Error(`${big.name} is too big. The limit is ${size(a.maxSize)}.`); if (odd) throw new Error(`${odd.name} is the wrong type. Allowed: ${ok.join(', ')}`); return files;
  }
  const facts = (a, more) => h('dl', {}, h('dt', {}, 'Assignment'), h('dd', {}, a.name), more, h('dt', {}, 'Due'), h('dd', {}, `${when(a.due) || 'Not stated'}${a.due && a.due < Date.now() / 1000 ? ' (this is late)' : ''}`));
  // The last step before anything reaches Spectrum.
  function confirmIt(a, key, load, more, act) {
    const bad = h('p', { class: 'error', role: 'alert' }), go = h('button', { class: 'btn main', id: 'sp-send', onclick: async () => {
      go.disabled = true; go.textContent = 'Handing in'; bad.textContent = '';
      try { await act(); closeSheet(true); toast(a.drafts ? 'Saved as a draft. Submit it for marking next.' : 'Handed in'); } catch (x) { bad.textContent = x.code === 'network' ? 'The connection dropped. Close this and check the status on the page before you try again.' : x.message; go.textContent = 'Try again'; go.disabled = false; }
      get(key, load, true); redraw();
    } }, a.drafts ? 'Bismillah, save my draft' : 'Bismillah, hand in');
    bismillah('before you hand in', [more, a.team ? h('p', { class: 'warn' }, 'This counts for your whole group.') : null, bad, go]);
  }
  function confirmFiles(a, key, load, files) {
    const note = h('p', { class: 'lead' });
    confirmIt(a, key, load, [facts(a, [h('dt', {}, files.length > 1 ? 'Files' : 'File'), h('dd', {}, files.map(f => `${f.name} (${size(f.size)})`).join('\n'))]), a.mine.length ? h('p', { class: 'warn' }, `This replaces ${a.mine.map(f => f.name).join(', ')}.`) : null, note, files.length === 1 ? h('button', { class: 'btn', id: 'sp-look', onclick: async () => { try { note.textContent = await give(files[0]) || ''; } catch (e) { note.textContent = e.message; } } }, 'Look at the file first') : null], () => M.handIn(a.id, files));
  }
  function choose(a, key, load) {
    const pick = h('input', { type: 'file', multiple: a.max > 1, id: 'sp-file' }), err = h('p', { class: 'error', role: 'alert' });
    openSheet(a.mine.length ? 'Send a different file' : 'Hand in a file', [h('p', { class: 'lead' }, `You can check everything before it is sent.${a.types ? ` Allowed: ${a.types}` : ''}`), h('div', { class: 'field' }, h('label', { for: 'sp-file' }, 'A file from this device'), pick), err, h('button', { class: 'btn main', id: 'sp-next', onclick: () => { try { confirmFiles(a, key, load, fits(a, [...pick.files])); } catch (x) { err.textContent = x.message; } } }, 'Next')]);
  }
  // Hands in a Google Doc or Sheet as a PDF, Word or Excel file.
  function send(a, key, load, f) {
    const ok = ends(a), all = f.kind === 'doc' ? [['pdf', 'PDF'], ['docx', 'Word']] : [['xlsx', 'Excel'], ['pdf', 'PDF']], can = all.filter(([x]) => !ok || ok.includes('.' + x));
    if (!can.length) return openSheet('Hand in', h('p', {}, `This assignment only takes ${ok.join(', ')}, and Jarvis cannot turn this file into that.`));
    const kind = h('select', { id: 'sp-kind' }, can.map(([x, t]) => h('option', { value: x }, t))), err = h('p', { class: 'error', role: 'alert' }), go = h('button', { class: 'btn main', id: 'sp-next', onclick: async () => { go.disabled = true; go.textContent = 'Making the file'; try { confirmFiles(a, key, load, fits(a, [await exportAs(f.id, f.name, kind.value)])); } catch (x) { err.textContent = x.message; } go.disabled = false; go.textContent = 'Next'; } }, 'Next');
    openSheet(`Hand in ${f.name}`, [h('p', { class: 'lead' }, 'Jarvis makes a file from your work. You can check it before it is sent.'), h('div', { class: 'field' }, h('label', { for: 'sp-kind' }, 'Send it as'), kind), err, go]);
  }
  async function handInFile(w, f) {
    location.hash = `#assign/${w.course}/${w.cm}`; if (!M.connected()) return openSheet('Hand in', h('p', {}, 'Connect Spectrum first. Your work is saved.')); openSheet('Hand in', h('p', { class: 'none' }, 'Checking the assignment'));
    const key = `a${w.course}/${w.cm}`, load = () => M.assignment(Number(w.course), Number(w.cm));
    try { const a = await load(); cache.set(key, { value: a }); redraw(); if (!a.canEdit) return openSheet('Hand in', h('p', {}, 'Spectrum does not allow changes to this assignment now.')); if (!a.takesFiles) return openSheet('Hand in', h('p', {}, 'This assignment cannot be handed in as a file from Jarvis. Use Open in Spectrum.')); send(a, key, load, f); } catch (e) { openSheet('Hand in', h('p', {}, e.message)); }
  }
  // Puts the assignment's files in Drive, then opens a new Claude chat with the task and every link.
  async function hand(a, work, web) {
    const note = h('p', { class: 'lead', role: 'status' }, 'Getting the files ready'), shown = h('div', { class: 'panel' }), slot = h('div', { class: 'acts' }), want = h('textarea', { id: 'cl-ask', rows: 7 }); want.value = claude.ASK;
    openSheet('Hand to Claude', [h('p', { class: 'bis' }, 'Say Bismillah before you start'), h('div', { class: 'field' }, h('label', { for: 'cl-ask' }, 'What should Claude do?'), want), note, shown, slot]);
    const id = async s => [...new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(s)))].slice(0, 16).map(b => b.toString(16).padStart(2, '0')).join('');
    const long = a.text.length > 3000, got = new Map(), load = f => { if (!got.has(f)) got.set(f, M.download(f).catch(e => { got.delete(f); throw e; })); return got.get(f); };
    const items = await Promise.all([...a.files.map(async f => ({ name: f.name, key: await id(`${new URL(f.url).pathname} ${f.size} ${f.at}`), load: () => load(f) })), ...(long ? [(async () => ({ name: 'Full instructions.txt', key: await id(a.text), load: async () => new File([a.text], 'Full instructions.txt', { type: 'text/plain' }) }))()] : [])]);
    let given, mine; try { [given, mine] = await Promise.all([items.length ? keepFor(work, items) : [], myFiles()]); } catch (e) { if (!note.isConnected) return; note.textContent = e.message; slot.replaceChildren(h('button', { class: 'btn main', onclick: () => hand(a, work, web) }, 'Try again')); return; }
    if (!note.isConnected) return; // closed while it was working
    mine = mine.filter(f => Number(f.work?.cm) === work.cm); const failed = given.filter(f => !f.ok), ready = given.filter(f => f.ok), all = [...ready, ...mine], answer = M.plain(a.written || '');
    const text = () => claude.message({ ask: want.value.trim() || claude.ASK, name: a.name, course: o?.courses.find(c => c.id === work.course)?.name, due: when(a.due), takes: a.takesText ? 'typed text' : a.types, team: a.team, web, text: long && ready.some(f => f.name === 'Full instructions.txt') ? a.text.slice(0, 3000) + '...\n(The rest is in Full instructions.txt below.)' : a.text.slice(0, 6000), given: ready, mine, links: a.links, failed: failed.map(f => f.name), answer: answer.length > 1500 ? answer.slice(0, 1500) + '... (cut short)' : answer });
    note.textContent = failed.length ? `${failed.length} file${failed.length > 1 ? 's' : ''} could not be added: ${failed.map(f => f.name).join(', ')}. ${failed[0].why}` : all.length || a.links.length ? 'Claude gets the instructions and these:' : 'This assignment has no files. Claude gets the instructions.';
    shown.replaceChildren(...[...all, ...a.links].map(f => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon(f.url ? 'out' : f.kind === 'sheet' ? 'grid' : 'note')), h('span', { class: 'what' }, h('b', {}, f.name), h('small', {}, f.url ? 'Link' : f.kind ? 'My work' : 'From your lecturer')))));
    const copy = () => navigator.clipboard.writeText(text()).then(() => { note.textContent = 'Copied. If the Claude chat is empty, hold the message box and choose Paste.'; }, () => { note.textContent = 'If the Claude chat is empty, come back and tap Copy the message.'; });
    const go = h('a', { class: 'btn main', id: 'cl-open', target: '_blank', rel: 'noopener noreferrer', onclick: () => { go.href = claude.newChat(text()); copy(); } }, 'Open a new Claude chat', icon('out')); go.href = claude.newChat(text());
    slot.replaceChildren(go, failed.length ? h('button', { class: 'btn', onclick: () => hand(a, work, web) }, 'Try again') : '', h('button', { class: 'btn', id: 'cl-copy', onclick: copy }, 'Copy the message'));
  }
  function begin(a, work, kind) {
    const name = h('input', { maxlength: 200, autocomplete: 'off', id: 'work-name', 'aria-label': 'Name' }), err = h('p', { class: 'error', role: 'alert' }), go = h('button', { class: 'btn main', id: 'work-go', onclick: async () => { if (!name.value.trim()) return name.focus(); go.disabled = true; try { await startDoc(name.value.trim(), kind, work); cache.delete('w'); } catch (x) { err.textContent = x.message; go.disabled = false; } } }, 'Bismillah, start');
    name.value = a.name; bismillah('before you start', [h('div', { class: 'field' }, h('label', { for: 'work-name' }, 'Name'), name), err, go]);
  }
  function useMine(w, work) {
    const l = (w.value || []).filter(f => !f.work), err = h('p', { class: 'error', role: 'alert' });
    openSheet('Use one I have', [h('div', { class: 'panel' }, l.length ? l.map(f => row(f.name, f.kind === 'doc' ? 'Doc' : 'Sheet', async () => { try { await linkFile(f.id, work); closeSheet(true); get('w', myFiles, true); redraw(); } catch (x) { err.textContent = x.message; } }, '', f.kind === 'doc' ? 'note' : 'grid')) : h('p', { class: 'none' }, 'No other files here yet')), err, h('p', { class: 'lead' }, 'Is it missing? Open Files, tap Pick from Drive, then come back here.'), h('a', { class: 'btn', href: '#files', onclick: () => closeSheet(true) }, 'Open Files')]);
  }
  function write(a, key, load) {
    const slot = 'jarvis-note-sp-' + a.id, old = M.plain(a.written), fancy = /<(?!\/?(p|br|div|span)\b)[a-z]/i.test(a.written), box = h('textarea', { id: 'sp-text', rows: 12, 'aria-label': 'My answer', oninput: () => { count(); if (box.value !== old) localStorage.setItem(slot, JSON.stringify(box.value)); else localStorage.removeItem(slot); } }), words = h('small', {}), err = h('p', { class: 'error', role: 'alert' });
    const count = () => { const n = box.value.trim().split(/\s+/).filter(Boolean).length; words.textContent = `${n} word${n === 1 ? '' : 's'}`; };
    try { box.value = JSON.parse(localStorage.getItem(slot)) ?? old; } catch { box.value = old; } count();
    openSheet('My answer', [fancy ? h('p', { class: 'warn' }, 'Your answer in Spectrum has formatting or pictures. Saving from here keeps only the words.') : null, h('div', { class: 'field' }, box, words), err, h('button', { class: 'btn main', id: 'sp-next', onclick: () => { const text = box.value.trim(); if (!text) { err.textContent = 'Write something first.'; return; } confirmIt(a, key, load, [facts(a, [h('dt', {}, 'Answer'), h('dd', {}, words.textContent)]), h('p', { class: 'pre' }, text.length > 400 ? text.slice(0, 400) + '...' : text), a.written ? h('p', { class: 'warn' }, 'This replaces your answer in Spectrum.') : null], async () => { await M.writeAnswer(a.id, text); localStorage.removeItem(slot); }); } }, 'Next')]);
  }
  function final(a, key, load) {
    const bad = h('p', { class: 'error', role: 'alert' }), agree = h('input', { type: 'checkbox', id: 'sp-agree' });
    bismillah('before you submit', [h('p', { class: 'warn' }, 'After this you may not be able to change your work.'), h('p', { class: 'pre' }, a.mine.map(f => f.name).join('\n') || M.plain(a.written).slice(0, 400)), a.statement ? h('label', { class: 'agree' }, agree, h('span', {}, a.statement)) : null, bad, h('button', { class: 'btn main', id: 'sp-final', onclick: async e => { if (a.statement && !agree.checked) { bad.textContent = 'Read the statement and tick it first.'; return; } const b = e.currentTarget; b.disabled = true; try { await M.submitFinal(a.id, !!a.statement); closeSheet(true); toast('Submitted for marking'); } catch (x) { bad.textContent = x.message; b.disabled = false; } get(key, load, true); redraw(); } }, 'Bismillah, submit')]);
  }
  return { home, course, assign, handInFile, wake, reset() { o = null; problem = ''; cache.clear(); localStorage.removeItem('jarvis-spectrum'); } };
}
