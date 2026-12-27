// Spectrum, through the same official service the Moodle phone app uses. Your password never passes through Jarvis.
import * as store from './store.js';
export const SITE = 'https://spectrum.um.edu.my';
const KEY = 'jarvis-spectrum';
const token = () => localStorage.getItem(KEY);
export const connected = () => !!token();
export const disconnect = () => { localStorage.removeItem(KEY); return store.put('moodle', null); };
export const signInPage = () => `${SITE}/admin/tool/mobile/launch.php?${new URLSearchParams({ service: 'moodle_mobile_app', passport: crypto.randomUUID(), urlscheme: 'jarvis', confirmed: 1 })}`;
export class MoodleError extends Error { constructor(m, code) { super(m); this.code = code; } }

function flat(out, name, v) { if (v !== null && typeof v === 'object') for (const [k, x] of Object.entries(v)) flat(out, name ? `${name}[${k}]` : k, x); else out.append(name, typeof v === 'boolean' ? +v : v); return out; }
async function post(path, body, wait = 30000) {
  let r; try { r = await fetch(SITE + path, { method: 'POST', body, signal: AbortSignal.timeout(wait) }); } catch { throw new MoodleError(navigator.onLine ? 'Spectrum did not answer. Try again.' : 'You are offline.', 'network'); }
  const b = await r.json().catch(() => undefined);
  if (b === undefined) throw new MoodleError('Spectrum sent an answer Jarvis could not read. Try again later.', 'network');
  if (b?.exception || b?.errorcode || b?.error) {
    if (b.errorcode === 'invalidtoken') { localStorage.removeItem(KEY); throw new MoodleError('Your Spectrum connection has ended. Connect again.', 'signin'); }
    throw new MoodleError('Spectrum said: ' + (b.message || b.error), b.errorcode);
  }
  return b;
}
export const call = (name, args = {}, key = token()) => post('/webservice/rest/server.php', flat(new URLSearchParams({ wstoken: key, wsfunction: name, moodlewsrestformat: 'json' }), '', args));

// Finds the app link inside a copied piece of the Spectrum page. Copied text keeps its links in a hidden part.
export const findLink = html => /[a-z][a-z0-9.+-]*:\/\/token=[A-Za-z0-9+/=%]+/i.exec(html || '')?.[0] || '';

// Takes the link (or only its code) copied from Spectrum and checks that it works before keeping it.
export async function connect(text) {
  if (/^\s*https?:/i.test(text) && !/token=/.test(text)) throw new MoodleError('That is the address of the page, not the link on it. Select the blue words, choose Copy (not Copy Link with Highlight), then paste here.', 'paste');
  if (/click here if the app/i.test(text)) throw new MoodleError('The words came without the link behind them. Tap the Paste button below instead, or copy the blue words again.', 'paste');
  const code = String(text).trim().replace(/^.*token=/s, '').replace(/[^A-Za-z0-9+/=_%-]/g, ''); let key = '';
  if (/^[a-f0-9]{32}$/i.test(code)) key = code; else try { key = atob(decodeURIComponent(code)).split(':::')[1] || ''; } catch { /* not a code */ }
  if (!/^[a-f0-9]{32}$/i.test(key)) throw new MoodleError('That does not look like the Spectrum link. Hold the link on the Spectrum page and choose Copy.', 'paste');
  const site = await call('core_webservice_get_site_info', {}, key); localStorage.setItem(KEY, key); return site;
}
export async function overview() {
  const site = await call('core_webservice_get_site_info'), can = new Set((site.functions || []).map(f => f.name)), from = Math.floor(Date.now() / 1000);
  const [courses, due, news] = await Promise.all([call('core_enrol_get_users_courses', { userid: site.userid }), call('core_calendar_get_action_events_by_timesort', { timesortfrom: from - 14 * 86400, limitnum: 50 }), can.has('message_popup_get_popup_notifications') ? call('message_popup_get_popup_notifications', { useridto: site.userid, newestfirst: 1, limit: 10 }).catch(() => null) : null]);
  const o = { user: site.userid, courses: courses.filter(c => !c.hidden).map(c => ({ id: c.id, name: c.fullname, code: c.shortname, end: c.enddate || 0, seen: c.lastaccess || 0 })).sort((a, b) => b.seen - a.seen),
    due: due.events.map(e => ({ id: e.id, name: e.activityname || e.name, at: e.timesort, course: e.course?.fullname || '', courseId: e.course?.id, kind: e.modulename, cm: e.url ? Number(new URL(e.url).searchParams.get('id')) : 0, url: e.url, late: !!e.overdue })),
    news: (news?.notifications || []).map(x => ({ id: x.id, title: x.subject, text: plain(x.smallmessage || x.fullmessage || ''), at: x.timecreated })), at: Date.now() };
  if (can.has('mod_forum_get_forums_by_courses')) { // what lecturers posted in the last 30 days
    const live = courses.filter(c => !c.hidden && (!c.enddate || c.enddate > from)).map(c => c.id), forums = live.length ? await call('mod_forum_get_forums_by_courses', { courseids: live }).catch(() => []) : [], name = new Map(o.courses.map(c => [c.id, c.name]));
    const posts = await Promise.all(forums.filter(f => f.type === 'news').map(f => discussions(f.id).then(l => l.filter(d => d.at > from - 30 * 86400).slice(0, 6).map((d, i) => ({ id: `${f.id}-${i}`, title: d.title, text: d.text, by: d.by, course: name.get(f.course) || '', at: d.at }))).catch(() => [])));
    o.news = [...posts.flat(), ...o.news].sort((a, b) => b.at - a.at);
  }
  await store.put('moodle', o); return o;
}
export const saved = () => store.get('moodle');
export const contents = id => call('core_course_get_contents', { courseid: id });
export const discussions = id => call('mod_forum_get_forum_discussions', { forumid: id, perpage: 15 }).then(r => r.discussions.map(d => ({ title: d.name || d.subject, by: d.userfullname, at: d.created || d.timemodified, text: plain(d.message) })));
export const grades = (course, user) => call('gradereport_user_get_grade_items', { courseid: course, userid: user }).then(r => (r.usergrades[0]?.gradeitems || []).map(g => ({ name: g.itemname || (g.itemtype === 'course' ? 'Course total' : 'Category total'), grade: plain(g.gradeformatted || '-'), max: g.grademax, words: plain(g.feedback || '') })));
export async function assignment(course, cm) {
  const r = await call('mod_assign_get_assignments', { courseids: [course] }), a = r.courses.flatMap(c => c.assignments).find(x => x.cmid === cm);
  if (!a) throw new MoodleError('Spectrum did not share this assignment. Open it in Spectrum.', 'none');
  const set = (plugin, name) => a.configs?.find(c => c.subtype === 'assignsubmission' && c.plugin === plugin && c.name === name)?.value;
  return { id: a.id, cm, course, name: a.name, due: a.duedate, cutoff: a.cutoffdate, text: plain(a.intro || ''), links: linksIn(a.intro || ''), files: [...(a.introattachments || []), ...(a.introfiles || [])].map(file), takesFiles: set('file', 'enabled') === '1' && set('onlinetext', 'enabled') !== '1', takesText: set('onlinetext', 'enabled') === '1' && set('file', 'enabled') !== '1', mixed: set('file', 'enabled') === '1' && set('onlinetext', 'enabled') === '1', maxSize: Number(set('file', 'maxsubmissionsizebytes')) || 0, max: Number(set('file', 'maxfilesubmissions')) || 1, types: set('file', 'filetypeslist') || '', drafts: !!a.submissiondrafts, statement: a.requiresubmissionstatement ? plain(a.submissionstatement || '') || 'This is my own work, except where I have acknowledged the work of others.' : '', team: !!a.teamsubmission, ...(await handedIn(a.id)) };
}
export async function handedIn(id) {
  const s = await call('mod_assign_get_submission_status', { assignid: id }), l = s.lastattempt || {}, sub = l.teamsubmission || l.submission;
  return { status: sub?.status || 'new', mine: (sub?.plugins || []).filter(p => p.type === 'file').flatMap(p => p.fileareas || []).flatMap(f => f.files || []).map(file), written: (sub?.plugins || []).find(p => p.type === 'onlinetext')?.editorfields?.[0]?.text || '', canEdit: !!l.canedit, canSubmit: !!l.cansubmit, locked: !!l.locked, grade: plain(s.feedback?.gradefordisplay || ''), changed: sub?.timemodified || 0 };
}
export async function handIn(id, files) {
  let item = 0;
  for (const f of files) { const d = new FormData(); d.append('token', token()); d.append('filearea', 'draft'); d.append('itemid', item); d.append('file', f, f.name); const r = await post('/webservice/upload.php', d, 180000); if (!r[0]?.itemid) throw new MoodleError('The file did not upload. Nothing was handed in.', 'upload'); item = r[0].itemid; }
  const w = await call('mod_assign_save_submission', { assignmentid: id, plugindata: { files_filemanager: item } });
  if (w.length) throw new MoodleError('Spectrum did not accept it: ' + w.map(x => plain(x.item && !/^\d+$/.test(x.item) ? x.item : x.message || '')).join(' '), 'refused');
  const s = await handedIn(id), there = new Set(s.mine.map(f => f.name)), gone = files.filter(f => !there.has(f.name)); // look again, never assume
  if (gone.length) throw new MoodleError(`Spectrum does not show ${gone.map(f => f.name).join(', ')}. Check in Spectrum before the deadline.`, 'missing');
}
const safe = t => t.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
export async function writeAnswer(id, text) {
  const html = text.trim().split(/\n{2,}/).map(p => `<p>${safe(p).replace(/\n/g, '<br>')}</p>`).join('');
  const w = await call('mod_assign_save_submission', { assignmentid: id, plugindata: { onlinetext_editor: { text: html, format: 1, itemid: 0 } } });
  if (w.length) throw new MoodleError('Spectrum did not accept it: ' + w.map(x => plain(x.item && !/^\d+$/.test(x.item) ? x.item : x.message || '')).join(' '), 'refused');
  const s = await handedIn(id), bare = t => t.replace(/\s+/g, ''); if (bare(plain(s.written)) !== bare(text)) throw new MoodleError('Spectrum does not show your answer. Check in Spectrum before the deadline.', 'missing');
}
export async function submitFinal(id, agreed) { const w = await call('mod_assign_submit_for_grading', { assignmentid: id, acceptsubmissionstatement: agreed }); if (w.length) throw new MoodleError('Spectrum did not accept it: ' + w.map(x => plain(x.message || '')).join(' '), 'refused'); }
export const file = f => ({ name: f.filename, url: f.fileurl, type: f.mimetype || '', size: f.filesize || 0, at: f.timemodified || 0 });
export async function download(f) {
  const u = new URL(f.url); if (u.origin !== SITE) throw new MoodleError('This file is not on Spectrum.', 'link');
  if (!u.pathname.startsWith('/webservice/')) u.pathname = u.pathname.replace('/pluginfile.php', '/webservice/pluginfile.php');
  const d = new FormData(); d.append('token', token()); [...u.searchParams].forEach(([k, v]) => d.append(k, v)); u.search = '';
  let r; try { r = await fetch(u, { method: 'POST', body: d, signal: AbortSignal.timeout(180000) }); } catch { throw new MoodleError('The file did not download. Try again.', 'network'); }
  const b = await r.blob(); if (!r.ok || (/json/.test(b.type) && !/json$/i.test(f.name))) throw new MoodleError('Spectrum did not give Jarvis this file. Open it in Spectrum.', 'file');
  return new File([b], f.name, { type: f.type || b.type });
}
// Spectrum sends web page code. Only its words are used, so nothing in it can run.
export function linksIn(html) { // web links in the instructions, without Spectrum's own files
  const d = new DOMParser().parseFromString(String(html), 'text/html'), out = new Map();
  for (const a of d.querySelectorAll('a[href]')) { const u = a.getAttribute('href').trim(); if (/^https?:\/\//i.test(u) && !/pluginfile\.php/.test(u)) out.set(u, a.textContent.replace(/\s+/g, ' ').trim() || u); }
  return [...out].map(([url, name]) => ({ url, name }));
}
export function plain(html) {
  const d = new DOMParser().parseFromString(String(html).replace(/<(br|\/p|\/div|\/li|\/h\d|\/tr)\b[^>]*>/gi, '$&\n').replace(/<li\b[^>]*>/gi, '$&- '), 'text/html');
  d.querySelectorAll('script,style').forEach(e => e.remove()); return d.body.textContent.replace(/[ \t\u00a0]+/g, ' ').replace(/ *\n */g, '\n').replace(/\n{3,}/g, '\n\n').trim();
}
