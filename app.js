import { CLIENT_ID } from './config.js';

const SCOPE = 'https://www.googleapis.com/auth/drive.file';
const SHEET_TITLE = 'Jarvis Test Sheet';
const HEADER = ['id', 'note', 'count', 'changed by', 'updated at'];
const ROW_ID = 'test-1';
const HOME = new URL('./', location.href).href.split(/[?#]/)[0];
const $ = id => document.getElementById(id);
const store = {
  get: k => { try { return JSON.parse(localStorage.getItem('jarvis-test-' + k)); } catch { return null; } },
  set: (k, v) => localStorage.setItem('jarvis-test-' + k, JSON.stringify(v)),
  del: k => localStorage.removeItem('jarvis-test-' + k),
};
const say = text => { $('message').textContent = text; };
const token = () => { const t = store.get('token'); return t && t.until > Date.now() ? t.value : null; };

function keepToken(value, seconds, method) {
  store.set('token', { value, until: Date.now() + (Number(seconds) - 60) * 1000 });
  store.set('method', method);
}

// Method A: the whole page goes to Google and comes back.
function goToGoogle(pick) {
  const state = crypto.randomUUID();
  store.set('state', state);
  const q = new URLSearchParams({ client_id: CLIENT_ID, redirect_uri: HOME, response_type: 'token', scope: SCOPE, state });
  if (pick) {
    q.set('prompt', 'consent');
    q.set('trigger_onepick', 'true');
    q.set('mimetypes', 'application/vnd.google-apps.spreadsheet');
  }
  location.assign('https://accounts.google.com/o/oauth2/v2/auth?' + q);
}

function comeBackFromGoogle() {
  const p = new URLSearchParams(location.search.slice(1) + '&' + location.hash.slice(1));
  if (!p.has('access_token') && !p.has('error')) return null;
  history.replaceState(null, '', HOME); // take the token out of the address bar straight away
  const expected = store.get('state');
  store.del('state');
  if (!expected || p.get('state') !== expected) return 'Sign-in came back, but the safety check did not match. Nothing was saved. Please tell Claude: "state mismatch".';
  if (p.has('error')) return 'Google said: ' + p.get('error');
  if (!(p.get('scope') || '').split(' ').includes(SCOPE)) return 'The file permission was not ticked. Sign in again and allow it.';
  keepToken(p.get('access_token'), p.get('expires_in'), 'A');
  return p.has('picked_file_ids') ? 'Signed in, and Google returned your picked file.' : 'Signed in.';
}

// Method B: Google opens a small window.
let popupClient;
function loadPopup() {
  const s = document.createElement('script');
  s.src = 'https://accounts.google.com/gsi/client';
  s.onload = () => {
    popupClient = google.accounts.oauth2.initTokenClient({
      client_id: CLIENT_ID, scope: SCOPE,
      callback: r => {
        if (r.error) return say('Method B failed: ' + r.error);
        keepToken(r.access_token, r.expires_in, 'B');
        checks();
        run(read, 'Signed in with method B. Reading…');
      },
      error_callback: e => say('Method B failed: ' + e.type),
    });
    checks();
  };
  document.head.append(s);
}

async function api(url, options = {}) {
  const value = token();
  if (!value) throw new Error('Please sign in again. Your typed note is safe.');
  const r = await fetch(url, { ...options, headers: { Authorization: 'Bearer ' + value, 'Content-Type': 'application/json' } });
  if (r.status === 401) { store.del('token'); checks(); throw new Error('Google sign-in ended. Sign in again. Your typed note is safe.'); }
  const body = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error('Google error ' + r.status + ': ' + (body.error?.message || 'no details'));
  return body;
}

// Under drive.file, Google lists only files this app may open.
async function findSheet() {
  const q = new URLSearchParams({
    q: `name = '${SHEET_TITLE}' and mimeType = 'application/vnd.google-apps.spreadsheet' and trashed = false`,
    fields: 'files(id,name)',
  });
  const { files = [] } = await api('https://www.googleapis.com/drive/v3/files?' + q);
  if (files.length === 0) throw new Error(`The app cannot see "${SHEET_TITLE}". Use the first button and pick it.`);
  if (files.length > 1) throw new Error(`There is more than one "${SHEET_TITLE}". Nothing was changed.`);
  return 'https://sheets.googleapis.com/v4/spreadsheets/' + encodeURIComponent(files[0].id) + '/values/';
}

async function getRow(base) {
  const { values = [] } = await api(base + 'A:E');
  if (JSON.stringify(values[0]) !== JSON.stringify(HEADER)) throw new Error('The column names are not what I expected. Nothing was changed.');
  const at = values.flatMap((r, i) => (i && r[0] === ROW_ID ? [i] : []));
  if (at.length !== 1) throw new Error(`Expected one row with id "${ROW_ID}", found ${at.length}. Nothing was changed.`);
  return { number: at[0] + 1, cells: values[at[0]] };
}

const show = c => `Note: ${c[1] ?? ''}\nCount: ${c[2] ?? ''}\nChanged by: ${c[3] ?? ''}\nAt: ${c[4] ?? ''}`;

async function read() {
  const { cells } = await getRow(await findSheet());
  $('after').textContent = show(cells);
  say('Read the Sheet.');
}

async function save() {
  const note = $('note').value.trim();
  if (!note) throw new Error('Type a note first.');
  const base = await findSheet();
  const row = await getRow(base);
  $('before').textContent = show(row.cells);
  const when = new Date().toLocaleString('en-GB', { timeZone: 'Asia/Kuala_Lumpur' });
  const next = [note, Number(row.cells[2] || 0) + 1, 'Jarvis', when];
  await api(`${base}B${row.number}:E${row.number}?valueInputOption=RAW`, { method: 'PUT', body: JSON.stringify({ values: [next] }) });
  const now = await getRow(base); // read again so the screen shows what the Sheet really holds
  $('after').textContent = show(now.cells);
  if (now.cells[1] !== note) throw new Error('The Sheet does not show the new note.');
  store.del('note');
  $('note').value = '';
  say('Saved. The Sheet now has your note.');
}

let busy = false;
async function run(job, text) {
  if (busy) return;
  busy = true; checks(); say(text);
  try { await job(); } catch (e) { say(navigator.onLine ? e.message : 'You are offline. Your typed note is safe.'); }
  busy = false; checks();
}

function checks() {
  const full = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
  const t = store.get('token');
  const list = [
    'Opened from the Home Screen: ' + (full ? 'yes' : 'no'),
    'Signed in: ' + (token() ? 'yes, until ' + new Date(t.until).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' }) : 'no'),
    'Last sign-in method: ' + (store.get('method') || 'none'),
  ];
  $('checks').replaceChildren(...list.map(x => Object.assign(document.createElement('li'), { textContent: x })));
  $('pick').disabled = $('signin').disabled = !CLIENT_ID || busy;
  $('popup').disabled = !popupClient || busy;
  $('read').disabled = $('save').disabled = !token() || busy;
}

$('note').value = store.get('note') || '';
$('note').addEventListener('input', e => store.set('note', e.target.value));
$('pick').addEventListener('click', () => goToGoogle(true));
$('signin').addEventListener('click', () => goToGoogle(false));
$('popup').addEventListener('click', () => popupClient.requestAccessToken({ prompt: '' }));
$('read').addEventListener('click', () => run(read, 'Reading…'));
$('save').addEventListener('click', () => run(save, 'Saving…'));
$('signout').addEventListener('click', () => {
  if (store.get('note') && !confirm('You have a note that is not saved. Sign out and delete it?')) return;
  ['token', 'method', 'state', 'note'].forEach(store.del);
  $('note').value = ''; $('before').textContent = $('after').textContent = 'Nothing yet';
  checks(); say('Signed out on this device.');
});
document.addEventListener('visibilitychange', () => { if (!document.hidden) checks(); });

const back = comeBackFromGoogle();
if (!CLIENT_ID) say('The page works. Google sign-in is not set up yet.');
else { say(back || (token() ? 'Signed in.' : 'Ready. Please sign in.')); loadPopup(); }
checks();
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js');
