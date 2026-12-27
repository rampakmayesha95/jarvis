import { CLIENT_ID } from '../config.js';
const SCOPE = 'https://www.googleapis.com/auth/drive.file'; // only files this app made or you picked
export const HOME = new URL('../', import.meta.url).href;
const ls = { get: k => { try { return JSON.parse(localStorage.getItem('jarvis-' + k)); } catch { return null; } }, set: (k, v) => localStorage.setItem('jarvis-' + k, JSON.stringify(v)), del: k => localStorage.removeItem('jarvis-' + k) };

export class Trouble extends Error { constructor(kind, message) { super(message); this.kind = kind; } }
export const token = () => { const t = ls.get('token'); return t && t.until > Date.now() ? t.value : null; };
export const forget = () => ['token', 'state', 'email'].forEach(ls.del);

export function signIn(pick = false, types = 'application/vnd.google-apps.spreadsheet') {
  const state = crypto.randomUUID();
  ls.set('state', { state, back: location.hash });
  const q = new URLSearchParams({ client_id: CLIENT_ID, redirect_uri: HOME, response_type: 'token', scope: SCOPE, state });
  const email = ls.get('email'); if (email) q.set('login_hint', email);
  if (pick) { q.set('prompt', 'consent'); q.set('trigger_onepick', 'true'); q.set('allow_multiple', 'true'); q.set('mimetypes', types); }
  location.assign('https://accounts.google.com/o/oauth2/v2/auth?' + q);
}
// Called first when the app opens. Returns a message if Google sent us back with a problem.
export function returned() {
  const p = new URLSearchParams(location.search.slice(1) + '&' + location.hash.slice(1));
  if (!p.has('access_token') && !p.has('error')) return '';
  const saved = ls.get('state'); ls.del('state');
  history.replaceState(null, '', HOME + (saved?.back || ''));
  if (!saved || p.get('state') !== saved.state) return 'Sign-in could not be checked, so it was ignored. Please try again.';
  if (p.has('error')) return p.get('error') === 'access_denied' ? 'You cancelled the Google sign-in.' : 'Google sign-in did not work: ' + p.get('error');
  if (!(p.get('scope') || '').split(' ').includes(SCOPE)) return 'Jarvis needs the file permission. Sign in again and allow it.';
  ls.set('token', { value: p.get('access_token'), until: Date.now() + (Number(p.get('expires_in')) - 60) * 1000 });
  return '';
}

export async function api(url, options = {}) {
  const value = token();
  if (!value) throw new Trouble('signin', 'Sign in to sync.');
  let r;
  try {
    r = await fetch(url, { ...options, signal: AbortSignal.timeout(options.wait || 25000), headers: { Authorization: 'Bearer ' + value, ...(options.body ? { 'Content-Type': options.type || 'application/json' } : {}) } });
  } catch { throw new Trouble('offline', 'Cannot reach Google right now.'); }
  if (r.status === 401) { ls.del('token'); throw new Trouble('signin', 'Sign in to sync.'); }
  if (r.ok && options.blob) return r.blob();
  const body = await r.json().catch(() => null);
  if (r.ok && body) return body;
  const why = body?.error?.message || '', reason = body?.error?.errors?.[0]?.reason || body?.error?.status || '';
  if (r.status === 429 || r.status >= 500 || /rate|quota|exhausted/i.test(reason)) throw new Trouble('slow', 'Google asked Jarvis to slow down. It will try again soon.');
  if (r.status === 404 || r.status === 403) throw new Trouble('missing', 'Jarvis cannot open this file. ' + why);
  throw new Trouble('bad', `Google error ${r.status}. ${why}`);
}
const S = 'https://sheets.googleapis.com/v4/spreadsheets/';
export async function find(name) {
  const q = new URLSearchParams({ q: `name = '${name.replace(/['\\]/g, '\\$&')}' and mimeType = 'application/vnd.google-apps.spreadsheet' and trashed = false`, fields: 'files(id,name)' });
  const { files = [] } = await api('https://www.googleapis.com/drive/v3/files?' + q);
  if (files.length > 1) throw new Trouble('bad', `There are two Sheets called "${name}". Jarvis will not guess which one to use.`);
  if (!files.length) return null;
  const meta = await api(S + encodeURIComponent(files[0].id) + '?fields=sheets.properties(sheetId,title)');
  return { id: files[0].id, tabs: Object.fromEntries(meta.sheets.map(s => [s.properties.title, s.properties.sheetId])) };
}
export async function rememberEmail() {
  if (ls.get('email')) return;
  const a = await api('https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)');
  if (a.user?.emailAddress) ls.set('email', a.user.emailAddress);
}
export async function read(id, ranges) {
  const q = new URLSearchParams(ranges.map(r => ['ranges', r]));
  const b = await api(`${S}${encodeURIComponent(id)}/values:batchGet?${q}`);
  if (b.valueRanges?.length !== ranges.length) throw new Trouble('bad', 'Google sent an incomplete answer. Your saved copy is unchanged.');
  return b.valueRanges.map(v => v.values || []);
}
export const write = (id, body) => api(`${S}${encodeURIComponent(id)}:batchUpdate`, { method: 'POST', body: JSON.stringify(body) });
