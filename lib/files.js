// Edit Google Docs and Sheets inside Jarvis. It only sees files you picked or made here.
import * as g from './google.js';
const DRIVE = 'https://www.googleapis.com/drive/v3/files', DOCS = 'https://docs.googleapis.com/v1/documents/', SHEETS = 'https://sheets.googleapis.com/v4/spreadsheets/', TYPE = 'application/vnd.google-apps.';
const local = { get: k => { try { return JSON.parse(localStorage.getItem('jarvis-' + k)); } catch { return null; } }, set: (k, v) => localStorage.setItem('jarvis-' + k, JSON.stringify(v)), del: k => localStorage.removeItem('jarvis-' + k) };
const post = (url, body, method = 'POST') => g.api(url, { method, body: JSON.stringify(body) });
export const letter = n => (n > 25 ? letter(Math.floor(n / 26) - 1) : '') + String.fromCharCode(65 + (n % 26));

// Which assignment a file is for. It is stored on the file in Drive, so both devices know, and only Jarvis can see it.
const workOf = f => (f.appProperties?.jarvisAssign ? { course: f.appProperties.jarvisCourse, cm: f.appProperties.jarvisAssign } : null);
const tag = w => (w ? { appProperties: { jarvisCourse: String(w.course), jarvisAssign: String(w.cm) } } : {});
export const link = (id, w) => post(`${DRIVE}/${encodeURIComponent(id)}?fields=id`, w ? tag(w) : { appProperties: { jarvisCourse: null, jarvisAssign: null } }, 'PATCH');
export async function list() {
  const q = new URLSearchParams({ q: `trashed = false and (mimeType = '${TYPE}document' or mimeType = '${TYPE}spreadsheet')`, orderBy: 'modifiedTime desc', pageSize: 100, fields: 'files(id,name,mimeType,modifiedTime,appProperties)' });
  return (await g.api(`${DRIVE}?${q}`)).files.map(f => ({ id: f.id, name: f.name, kind: f.mimeType.endsWith('document') ? 'doc' : 'sheet', at: f.modifiedTime, work: workOf(f) }));
}
export const create = (name, kind, work) => post(`${DRIVE}?fields=id`, { name, ...tag(work), mimeType: TYPE + (kind === 'doc' ? 'document' : 'spreadsheet') });
export function upload(file, kind, work, more = {}) { // kind turns an Office file into a Google Doc or Sheet
  const edge = 'jarvis' + crypto.randomUUID(), meta = { name: kind ? file.name.replace(/\.[^.]+$/, '') : file.name, ...(kind ? { mimeType: TYPE + kind } : {}), ...tag(work), ...more };
  return g.api('https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id', { method: 'POST', wait: 180000, type: `multipart/related; boundary=${edge}`, body: new Blob([`--${edge}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify(meta)}\r\n--${edge}\r\nContent-Type: ${file.type || 'application/octet-stream'}\r\n\r\n`, file, `\r\n--${edge}--`]) });
}
// Keeps an assignment's files in one Drive folder and saves each file only once. Every item has a key and a way to load it.
export async function keepFor(work, items) {
  const look = async q => (await g.api(`${DRIVE}?${new URLSearchParams({ q: q + ' and trashed = false', pageSize: 100, fields: 'files(id,name,appProperties)' })}`)).files || [], old = await look(`appProperties has { key='jarvisAssign' and value='${Number(work.cm)}' }`);
  let folder; return Promise.all(items.map(async x => {
    const have = old.find(f => f.appProperties?.jarvisFrom === x.key); if (have) return { ok: true, id: have.id, name: x.name };
    try {
      const file = await x.load(); folder ??= look("appProperties has { key='jarvisFolder' and value='assignments' }").then(l => l[0] || post(`${DRIVE}?fields=id`, { name: 'Jarvis assignment files', mimeType: TYPE + 'folder', appProperties: { jarvisFolder: 'assignments' } }));
      return { ok: true, name: x.name, id: (await upload(file, null, null, { parents: [(await folder).id], appProperties: { ...tag(work).appProperties, jarvisFrom: x.key } })).id };
    } catch (e) { return { ok: false, name: x.name, why: e.message }; }
  }));
}
const OUT = { pdf: 'application/pdf', docx: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', xlsx: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' };
export const exportAs = async (id, name, ext) => new File([await g.api(`${DRIVE}/${encodeURIComponent(id)}/export?mimeType=${encodeURIComponent(OUT[ext])}`, { blob: true, wait: 60000 })], `${name.replace(/[\\/:*?"<>|]/g, ' ').trim()}.${ext}`, { type: OUT[ext] });

// Turns a Google Doc into a simple list of paragraphs, each with its exact place in the document.
export function readDoc(doc) {
  const out = [];
  const walk = (content, cell, frozen) => content.forEach((c, i) => {
    if (c.paragraph) {
      const p = c.paragraph, runs = p.elements.map(e => ({ text: e.textRun ? e.textRun.content : '\u25a1', style: e.textRun?.textStyle || {}, odd: !e.textRun || !!(e.textRun.suggestedInsertionIds || e.textRun.suggestedDeletionIds) }));
      if (runs.length) runs.at(-1).text = runs.at(-1).text.replace(/\n$/, '');
      out.push({ start: c.startIndex || 0, end: c.endIndex, text: runs.map(r => r.text).join(''), runs, style: p.paragraphStyle?.namedStyleType || 'NORMAL_TEXT', bullet: !!p.bullet, cell, locked: frozen || runs.some(r => r.odd), canGo: !!content[i + 1]?.paragraph });
    } else if (c.table) c.table.tableRows.forEach(r => r.tableCells.forEach(x => walk(x.content, true, frozen))); else if (c.tableOfContents) walk(c.tableOfContents.content, cell, true);
  });
  walk(doc.body.content, false, false); return out;
}
// The smallest change that turns the old words into the new ones, so the formatting around it stays.
export function smallest(p, text) {
  const a = p.text, half = (s, i) => i > 0 && i < s.length && /[\udc00-\udfff]/.test(s[i]); let s = 0, e = 0;
  while (s < a.length && s < text.length && a[s] === text[s]) s++; if (half(a, s) || half(text, s)) s--;
  while (e < a.length - s && e < text.length - s && a[a.length - 1 - e] === text[text.length - 1 - e]) e++; if (e && (half(a, a.length - e) || half(text, text.length - e))) e--;
  const out = []; if (a.length - e > s) out.push({ deleteContentRange: { range: { startIndex: p.start + s, endIndex: p.start + a.length - e } } }); if (text.length - e > s) out.push({ insertText: { location: { index: p.start + s }, text: text.slice(s, text.length - e) } }); return out;
}

export function makeFiles({ h, icon, page, group, openSheet, closeSheet, toast, redraw, ask, hidden, field, handIn }) {
  let files = null, problem = '', busy = false, el = null, open = '', leave = null;
  const help = m => (/has not been used|is disabled|SERVICE_DISABLED/i.test(m) ? h('div', { class: 'notice' }, h('p', {}, 'Google needs one switch turned on before Jarvis can edit Docs. Open the page below, sign in, and tap Enable. Then wait a minute and try again.'), h('a', { class: 'btn main', href: 'https://console.cloud.google.com/apis/library/docs.googleapis.com', target: '_blank', rel: 'noopener noreferrer' }, 'Turn on Google Docs')) : h('div', { class: 'notice' }, h('p', {}, m)));
  async function refresh() { if (busy) return; busy = true; try { files = (await list()).filter(f => !hidden.includes(f.name)); problem = ''; } catch (e) { problem = e.message; } busy = false; redraw(); }
  const go = f => { location.hash = `#${f.kind}/${f.id}`; };
  function make(kind) { const name = h('input', { autocomplete: 'off', maxlength: 200 }), err = h('p', { class: 'error', role: 'alert' }), b = h('button', { class: 'btn main' }, 'Create'); openSheet(kind === 'doc' ? 'New doc' : 'New sheet', h('form', { onsubmit: async e => { e.preventDefault(); if (!name.value.trim()) return name.focus(); b.disabled = true; try { const f = await create(name.value.trim(), kind); files = null; closeSheet(true); go({ ...f, kind }); } catch (x) { err.textContent = x.message; b.disabled = false; } } }, field('Name', name), err, b)); name.focus(); }
  const office = h('input', { type: 'file', hidden: true, accept: '.doc,.docx,.odt,.rtf,.xls,.xlsx,.ods,.csv', onchange: async () => { const f = office.files[0]; office.value = ''; if (!f) return; toast('Uploading'); try { const kind = /\.(xlsx?|ods|csv)$/i.test(f.name) ? 'spreadsheet' : 'document', r = await upload(f, kind); files = null; go({ id: r.id, kind: kind === 'document' ? 'doc' : 'sheet' }); } catch (e) { toast(e.message); } } });
  function home() {
    if (!files && !busy && !problem) setTimeout(refresh);
    return page('Files', h('div', { class: 'acts' }, h('button', { class: 'btn main', id: 'new-doc', onclick: () => make('doc') }, 'New doc'), h('button', { class: 'btn main', id: 'new-sheet', onclick: () => make('sheet') }, 'New sheet'), h('button', { class: 'btn', id: 'from-drive', onclick: () => g.signIn(true, `${TYPE}document,${TYPE}spreadsheet`) }, 'Pick from Drive'), h('button', { class: 'btn', onclick: () => office.click() }, 'Open Word or Excel file'), office),
      problem && [help(problem), h('button', { class: 'btn', onclick: refresh }, 'Try again')], group('Docs and Sheets', (files || []).map(f => h('div', { class: 'row' }, h('span', { class: 'mark' }, icon(f.kind === 'doc' ? 'note' : 'grid')), h('a', { class: 'open', href: `#${f.kind}/${f.id}` }, h('span', { class: 'what' }, h('b', {}, f.name), h('small', {}, `${f.kind === 'doc' ? 'Doc' : 'Sheet'}${f.work ? ', for an assignment' : ''}`))))), files ? 'Nothing here yet. Make a new file or pick one from Drive.' : 'Loading'));
  }
  const shell = (title, bar, ...body) => h('div', { class: 'page editor' }, h('div', { class: 'top' }, title, bar), ...body);
  // Shown above a file that belongs to a Spectrum assignment.
  function workBar(id, kind, name, flush) {
    const e = h('div', { class: 'acts work' });
    g.api(`${DRIVE}/${encodeURIComponent(id)}?fields=appProperties`).then(f => { const w = workOf(f); if (w) e.append(h('button', { class: 'btn main', id: 'work-in', onclick: async ev => { const b = ev.currentTarget; b.disabled = true; const ok = await flush(); b.disabled = false; if (ok) handIn(w, { id, kind, name: name() }); else toast('Not saved yet, so it was not sent. Try again.'); } }, 'Hand in'), h('a', { class: 'btn', href: `#assign/${w.course}/${w.cm}` }, 'See the assignment')); }).catch(() => {});
    return e;
  }
  const back = () => h('a', { class: 'glass pill round', href: '#files', 'aria-label': 'All files' }, icon('close'));
  function editor(kind, id) { if (open !== kind + id || !el) { leave?.(); open = kind + id; el = kind === 'doc' ? docPage(id) : sheetPage(id); } return el; }
  const close = () => { if (open) { leave?.(); leave = null; open = ''; el = null; files = null; } };

  /* ---------- Docs ---------- */
  function docPage(id) {
    const url = DOCS + encodeURIComponent(id), slot = 'doc-' + id; let doc = null, rows = [], timer, saving = null, active = null, alive = true;
    const title = h('h1', {}, 'Opening'), mark = h('span', { class: 'glass pill', id: 'doc-status', role: 'status' }, 'Opening'), paper = h('div', { class: 'paper panel' }), msg = h('div', {}), bar = h('div', { class: 'tools-bar glass', role: 'toolbar', 'aria-label': 'Formatting' }, [['Title', 'TITLE'], ['Heading', 'HEADING_1'], ['Small heading', 'HEADING_2'], ['Normal', 'NORMAL_TEXT']].map(([t, s]) => h('button', { onpointerdown: e => e.preventDefault(), onclick: () => format('style', s) }, t)), h('button', { onpointerdown: e => e.preventDefault(), onclick: () => format('bullet'), }, 'List'), h('button', { onpointerdown: e => e.preventDefault(), onclick: () => format('bold') }, h('b', {}, 'Bold')), h('button', { onpointerdown: e => e.preventDefault(), onclick: () => format('italic') }, h('i', {}, 'Italic')), h('button', { onclick: () => ask({ id: '', kind: 'Doc', label: doc?.title || 'Doc', text: rows.filter(r => !r.gone).map(r => words(r)).join('\n').slice(0, 20000) }, 'Read this and tell me the 3 most useful improvements, with the exact sentence each one is about.') }, 'Ask AI'));
    const words = r => r.el.textContent;
    const groups = () => { const out = []; for (const r of rows) { if (r.p) out.push({ p: r.p, gone: r.gone, parts: r.gone ? [] : [words(r)] }); else if (out.length) { const x = out.at(-1); x.gone = false; x.parts.push(words(r)); } } return out; };
    const edits = () => groups().filter(x => (x.gone && x.p.canGo) || x.parts.join('\n') !== x.p.text).map(x => ({ p: x.p, old: x.p.text, start: x.p.start, text: x.gone ? null : x.parts.join('\n') }));
    const bare = e => ({ rev: doc.revisionId, list: e.map(({ old, start, text }) => ({ old, start, text })) });
    let stored = '';
    // Keeps unsaved words on this device. A closed page never touches what a newer page stored.
    const keep = () => { const e = edits(); if (!alive && JSON.stringify(local.get(slot)) !== stored) return e; if (e.length) { local.set(slot, bare(e)); stored = JSON.stringify(bare(e)); } else { local.del(slot); stored = 'null'; } return e; };
    const line = p => { const e = h('div', { class: `p ${p?.style || 'NORMAL_TEXT'}${p?.bullet ? ' bullet' : ''}${p?.cell ? ' cell' : ''}${p?.locked ? ' locked' : ''}`, role: 'textbox', 'aria-multiline': 'true' }, p ? p.runs.filter(r => r.text).map(r => (r.style.bold || r.style.italic || r.style.underline ? h('span', { class: `${r.style.bold ? 'b ' : ''}${r.style.italic ? 'i ' : ''}${r.style.underline ? 'u' : ''}` }, r.text) : r.text)) : ''); if (!p?.locked) e.setAttribute('contenteditable', 'plaintext-only'); if (!p?.locked && e.contentEditable !== 'plaintext-only') e.contentEditable = 'true'; return e; };
    const caret = (e, at) => { const s = getSelection(), w = document.createTreeWalker(e, NodeFilter.SHOW_TEXT); let n, left = at; e.focus(); while ((n = w.nextNode())) { if (left <= n.length) { s.collapse(n, left); return; } left -= n.length; } s.selectAllChildren(e); s.collapseToEnd(); };
    const spot = e => { const s = getSelection(); if (!s.rangeCount || !e.contains(s.anchorNode)) return null; const r = s.getRangeAt(0), a = document.createRange(); a.selectNodeContents(e); a.setEnd(r.startContainer, r.startOffset); const from = a.toString().length; return [from, from + r.toString().length]; };
    function build() { rows = readDoc(doc).map(p => ({ p, el: line(p) })); paper.replaceChildren(...rows.map(r => r.el)); title.textContent = doc.title; }
    // Puts unsaved words back onto a fresh copy. Returns the ones whose paragraph was changed by someone else.
    function reapply(kept) {
      const lost = [], same = kept?.rev === doc.revisionId, all = rows.map(r => r.p.text);
      for (const x of kept?.list || []) {
        const want = x.text?.split('\n');
        if (!same && !want) continue; // the doc changed since, so it is safer not to delete
        const there = !same && all.some((_, i) => want.every((t, k) => all[i + k] === t));
        const c = rows.filter(r => r.p && !r.p.locked && !r.used && r.p.text === x.old).sort((m, n) => Math.abs(m.p.start - x.start) - Math.abs(n.p.start - x.start))[0];
        if (!c) { if (x.text && !there) lost.push(x.text); continue; }
        if (there && want.length > 1) continue; // these lines were already saved
        c.used = true; if (!want) { c.gone = true; c.el.remove(); continue; }
        c.el.textContent = want[0]; let after = c; want.slice(1).forEach(t => { after = add(after, t, c.el.className); });
      }
      rows.forEach(r => { delete r.used; }); return lost;
    }
    function add(after, text, cls) { const n = { p: null, el: line(null) }; n.el.className = cls; n.el.textContent = text; after.el.after(n.el); rows.splice(rows.indexOf(after) + 1, 0, n); return n; }
    const shout = lost => { if (!lost.length) return; const text = lost.join('\n\n'); openSheet('Changed in two places', [h('p', { class: 'lead' }, 'Someone else changed the same part of this doc. Their version is in the doc. This is yours, so nothing is lost.'), h('pre', {}, text), h('button', { class: 'btn main', onclick: () => navigator.clipboard.writeText(text).then(() => toast('Copied'), () => toast('Could not copy')) }, 'Copy my version')]); };
    async function load(kept = local.get(slot)) { try { const fresh = await g.api(url); if (!alive) return; doc = fresh; build(); const lost = reapply(kept); msg.replaceChildren(); keep(); shout(lost); status(edits().length ? 'Not saved' : 'Saved'); if (edits().length) soon(); } catch (e) { fail(e); } }
    const status = t => { mark.textContent = t; };
    const fail = e => { status(doc ? 'Not saved' : 'Problem'); msg.replaceChildren(help(e.kind === 'signin' ? 'Sign in with Google to keep going. Your changes are safe on this device.' : e.message), h('button', { class: 'btn', onclick: () => (e.kind === 'signin' ? g.signIn() : doc ? save() : load()) }, e.kind === 'signin' ? 'Sign in with Google' : 'Try again')); };
    const soon = () => { clearTimeout(timer); timer = setTimeout(save, 1800); };
    function save() { clearTimeout(timer); return saving ??= work().finally(() => { saving = null; }); }
    async function work() {
      const list = keep(); if (!doc) return false; if (!list.length) { status('Saved'); return true; } status('Saving');
      const requests = [...list].sort((a, b) => b.p.start - a.p.start).flatMap(x => (x.text === null && x.p.canGo ? [{ deleteContentRange: { range: { startIndex: x.p.start, endIndex: x.p.end } } }] : smallest(x.p, x.text || '')));
      const sent = rows.filter(r => !r.gone || !r.p.canGo).map(r => ({ r, text: r.gone ? '' : words(r) })), was = bare(list);
      try { if (requests.length) await post(url + ':batchUpdate', { requests, writeControl: { requiredRevisionId: doc.revisionId } }); } catch (e) {
        if (/revision/i.test(e.message)) { await load(bare(edits())); return !edits().length; } // someone else edited it first
        if (e.kind === 'offline') { const now2 = await g.api(url).catch(() => null); if (now2 && now2.revisionId !== doc.revisionId) return settle(now2, sent, was); } // it may have been saved before the answer was lost
        fail(e); return false;
      }
      let fresh; try { fresh = await g.api(url); } catch (e) { doc.revisionId = 'old'; fail(e); return false; } // saved, but not checked: the next save looks again first
      return settle(fresh, sent, null);
    }
    // Matches the lines on screen to the saved doc without moving the cursor. Words typed meanwhile stay unsaved.
    function settle(fresh, sent, was) {
      const ps = readDoc(fresh); msg.replaceChildren();
      if (ps.length === sent.length && ps.every((p, i) => p.text === sent[i].text)) {
        doc = fresh; rows = rows.filter(r => !r.gone || sent.some(x => x.r === r)); let last = null;
        sent.forEach(({ r }, i) => { r.p = ps[i]; if (!rows.includes(r)) { r.gone = true; rows.splice(last ? rows.indexOf(last) + 1 : 0, 0, r); } last = r; });
      } else { const mine = was ? edits().map(({ old, start, text }) => ({ old, start, text })) : sent.filter(x => !x.r.gone && words(x.r) !== x.text).map(x => ({ old: x.text, start: x.r.p?.start ?? 0, text: words(x.r) })); if (!alive) return false; doc = fresh; build(); shout(reapply({ rev: was ? was.rev : fresh.revisionId, list: mine })); }
      const more = keep().length; status(more ? 'Not saved' : 'Saved'); if (more && alive) soon(); return !more;
    }
    async function format(what, value) {
      const r = active; if (!r || r.p?.locked) return toast('Tap a line first.'); const sel = spot(r.el) || [0, 0]; if (!(await save())) return; const p = r.p; if (!p || !rows.includes(r)) return toast('Tap the line again, then choose the format.');
      const range = { startIndex: p.start, endIndex: p.end }, all = sel[0] === sel[1], part = all ? { startIndex: p.start, endIndex: p.end - 1 } : { startIndex: p.start + sel[0], endIndex: p.start + sel[1] }; if ((what === 'bold' || what === 'italic') && part.endIndex <= part.startIndex) return toast('Write something first.');
      let at = p.start; const on = p.runs.filter(x => { const a = at; at += x.text.length; return x.text && a < part.endIndex && at > part.startIndex; }).every(x => x.style[what]);
      const req = what === 'style' ? { updateParagraphStyle: { range, paragraphStyle: { namedStyleType: value }, fields: 'namedStyleType' } } : what === 'bullet' ? (p.bullet ? { deleteParagraphBullets: { range } } : { createParagraphBullets: { range, bulletPreset: 'BULLET_DISC_CIRCLE_SQUARE' } }) : { updateTextStyle: { range: part, textStyle: { [what]: !on }, fields: what } };
      const n = rows.indexOf(r); status('Saving'); try { await post(url + ':batchUpdate', { requests: [req], writeControl: { requiredRevisionId: doc.revisionId } }); const kept = edits().map(({ old, start, text }) => ({ old, start, text })); doc.revisionId = 'old'; const fresh = await g.api(url); doc = fresh; build(); shout(reapply({ rev: fresh.revisionId, list: kept })); status(keep().length ? 'Not saved' : 'Saved'); if (edits().length) soon(); if (rows[n]) { active = rows[n]; caret(rows[n].el, sel[1]); } } catch (e) { fail(e); }
    }
    paper.addEventListener('focusin', e => { active = rows.find(r => r.el === e.target.closest('.p')) || active; });
    paper.addEventListener('beforeinput', e => {
      const r = rows.find(x => x.el === e.target.closest?.('.p')); if (!r) return; const i = rows.indexOf(r), s = spot(r.el);
      if (/^format/.test(e.inputType)) return e.preventDefault();
      if (e.inputType === 'insertParagraph' || e.inputType === 'insertLineBreak') { e.preventDefault(); const t = words(r), [a, b] = s || [t.length, t.length]; r.el.textContent = t.slice(0, a); caret(add(r, t.slice(b), r.el.className).el, 0); changed(); }
      else if (e.inputType === 'deleteContentBackward' && s && s[0] === 0 && s[1] === 0) { const up = rows.slice(0, i).reverse().find(x => !x.gone); if (!up || up.p?.locked) return; if (!r.p) { e.preventDefault(); const at = words(up).length; up.el.textContent = words(up) + words(r); r.el.remove(); rows.splice(i, 1); caret(up.el, at); changed(); } else if (!words(r) && r.p.canGo && !(rows[i + 1] && !rows[i + 1].p)) { e.preventDefault(); r.gone = true; r.el.remove(); caret(up.el, words(up).length); changed(); } }
    });
    paper.addEventListener('paste', e => { e.preventDefault(); const r = rows.find(x => x.el === e.target.closest?.('.p')); if (!r || r.p?.locked) return; const text = e.clipboardData.getData('text/plain').replace(/\r/g, '').split('\n'), t = words(r), [a, b] = spot(r.el) || [t.length, t.length]; r.el.textContent = t.slice(0, a) + text[0] + (text.length > 1 ? '' : t.slice(b)); let after = r; text.slice(1).forEach((x, k, all) => { after = add(after, x + (k === all.length - 1 ? t.slice(b) : ''), r.el.className); }); caret(after.el, text.length > 1 ? text.at(-1).length : a + text[0].length); changed(); });
    const changed = () => { keep(); status('Not saved'); soon(); };
    paper.addEventListener('input', e => { // some keyboards put a line break inside the line: make it a real new line
      const r = rows.find(x => x.el === e.target.closest?.('.p')); if (r && !e.isComposing && words(r).includes('\n')) { const [one, ...more] = words(r).split('\n'); r.el.textContent = one; let after = r; more.forEach(t => { after = add(after, t, r.el.className); }); caret(after.el, 0); }
      changed();
    }); paper.addEventListener('click', e => { if (e.target.closest('.locked')) toast('This line has a picture, link box or suggestion. Edit it in Google Docs.'); });
    const hide = () => { if (document.hidden && edits().length) save(); }; document.addEventListener('visibilitychange', hide);
    leave = () => { alive = false; document.removeEventListener('visibilitychange', hide); if (edits().length) save(); };
    const flush = async () => { for (let i = 0; i < 3 && doc && edits().length; i++) await save(); return !!doc && !edits().length; };
    load(); return shell(title, h('div', { class: 'tools' }, mark, back()), workBar(id, 'doc', () => doc.title, flush), msg, bar, paper);
  }

  /* ---------- Sheets ---------- */
  function sheetPage(id) {
    const url = SHEETS + encodeURIComponent(id); let tabs = [], tab = null, shown = [], raw = [], limit = 200, at = [0, 0];
    const title = h('h1', {}, 'Opening'), mark = h('span', { class: 'glass pill', id: 'sheet-status', role: 'status' }, 'Opening'), msg = h('div', {}), chips = h('div', { class: 'chips glass', role: 'group', 'aria-label': 'Tabs' }), grid = h('div', { class: 'grid-box panel', tabindex: 0 }), name = h('b', { class: 'cell-name' }), box = h('input', { autocomplete: 'off', id: 'cell-input', 'aria-label': 'Cell', enterkeyhint: 'done' }), more = h('button', { class: 'btn', onclick: () => { limit += 300; load(); } }, 'Show more rows');
    const ref = (r, c) => `'${tab.title.replace(/'/g, "''")}'!${letter(c)}${r + 1}`, value = (g2, r, c) => String(g2[r]?.[c] ?? ''), slot = () => `cell-${id}-${tab.sheetId}-${at.join('-')}`;
    const fail = e => { mark.textContent = 'Problem'; msg.replaceChildren(help(e.kind === 'signin' ? 'Sign in with Google to keep going. What you typed is safe.' : e.message), h('button', { class: 'btn', onclick: () => (e.kind === 'signin' ? g.signIn() : start()) }, e.kind === 'signin' ? 'Sign in with Google' : 'Try again')); };
    const fetchGrid = async kind => (await g.api(`${url}/values/${encodeURIComponent(`${ref(0, 0).replace(/!.*/, '')}!A1:${letter(Math.min(tab.cols, 52) - 1)}${Math.min(tab.rows, limit)}`)}?valueRenderOption=${kind}&dateTimeRenderOption=FORMATTED_STRING`)).values || [];
    async function start() { try { const m = await g.api(url + '?fields=properties.title,sheets.properties(sheetId,title,hidden,gridProperties(rowCount,columnCount))'); title.textContent = m.properties.title; tabs = m.sheets.map(s => s.properties).filter(s => !s.hidden && s.gridProperties).map(s => ({ sheetId: s.sheetId, title: s.title, rows: s.gridProperties.rowCount, cols: s.gridProperties.columnCount })); tab = tabs.find(t => t.sheetId === tab?.sheetId) || tabs[0]; await load(); } catch (e) { fail(e); } }
    async function load() { try { mark.textContent = 'Loading'; [shown, raw] = await Promise.all([fetchGrid('FORMATTED_VALUE'), fetchGrid('FORMULA')]); msg.replaceChildren(); draw(); mark.textContent = 'Saved'; } catch (e) { fail(e); } }
    function draw() {
      chips.replaceChildren(...tabs.map(t => h('button', { 'aria-pressed': String(t === tab), onclick: async () => { if (box.value !== value(raw, ...at) && !(await save())) return; tab = t; at = [0, 0]; limit = 200; load(); } }, t.title))); chips.hidden = tabs.length < 2;
      const rowsN = Math.min(tab.rows, Math.max(shown.length + 10, 20)), cols = Math.min(tab.cols, Math.max(6, ...shown.map(r => r.length + 1)));
      grid.replaceChildren(h('table', {}, h('thead', {}, h('tr', {}, h('th', {}), Array.from({ length: cols }, (_, c) => h('th', { scope: 'col' }, letter(c))))), h('tbody', {}, Array.from({ length: rowsN }, (_, r) => h('tr', {}, h('th', { scope: 'row' }, r + 1), Array.from({ length: cols }, (_, c) => h('td', { 'data-r': r, 'data-c': c }, value(shown, r, c)))))))); more.hidden = tab.rows <= limit || shown.length < limit - 5; choose(...at, false);
    }
    function choose(r, c, focus = true) { grid.querySelector('.on')?.classList.remove('on'); const td = grid.querySelector(`[data-r="${r}"][data-c="${c}"]`); if (!td) return; at = [r, c]; td.classList.add('on'); name.textContent = letter(c) + (r + 1); box.value = local.get(slot())?.text ?? value(raw, r, c); if (focus) { box.focus({ preventScroll: true }); td.scrollIntoView({ block: 'nearest', inline: 'nearest' }); } }
    grid.addEventListener('click', async e => { const td = e.target.closest('td'); if (!td) return; const to = [Number(td.dataset.r), Number(td.dataset.c)]; if (box.value !== value(raw, ...at) && !(await save())) return; choose(...to); });
    box.addEventListener('input', () => { local.set(slot(), { text: box.value, was: value(raw, ...at) }); mark.textContent = 'Not saved'; });
    async function save(force) {
      const [r, c] = at, text = box.value, key = slot(), was = local.get(key)?.was ?? value(raw, r, c); if (text === value(raw, r, c)) { local.del(key); mark.textContent = 'Saved'; return true; } mark.textContent = 'Saving';
      try {
        const [[now2] = []] = (await g.api(`${url}/values/${encodeURIComponent(ref(r, c))}?valueRenderOption=FORMULA&dateTimeRenderOption=FORMATTED_STRING`)).values || [], cur = String(now2 ?? '');
        if (!force && cur !== was && cur !== text) { mark.textContent = 'Needs you'; openSheet('Changed in two places', [h('dl', {}, h('dt', {}, 'Yours'), h('dd', {}, text || 'empty'), h('dt', {}, 'In the Sheet'), h('dd', {}, cur || 'empty')), h('button', { class: 'btn main', onclick: () => { closeSheet(true); save(true); } }, 'Use mine'), h('button', { class: 'btn', onclick: () => { local.del(key); closeSheet(true); load(); } }, 'Keep the Sheet version')]); return false; }
        if (cur !== text) await post(`${url}/values/${encodeURIComponent(ref(r, c))}?valueInputOption=USER_ENTERED`, { values: [[text]] }, 'PUT');
        local.del(key); await load(); return true;
      } catch (e) { fail(e); return false; }
    }
    const form = h('form', { class: 'cell-bar glass', onsubmit: async e => { e.preventDefault(); const [r, c] = at; if (await save()) choose(r + 1, c); } }, name, box, h('button', { class: 'send', 'aria-label': 'Save cell' }, icon('today')));
    leave = () => { if (tab && local.get(slot())) save(); }; start(); return shell(title, h('div', { class: 'tools' }, mark, back()), workBar(id, 'sheet', () => title.textContent, async () => !!tab && (!local.get(slot()) || !!(await save()))), msg, form, chips, grid, more);
  }
  return { home, editor, close, refresh, reset() { close(); files = null; problem = ''; } };
}
