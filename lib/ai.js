// Free AI models through OpenRouter. Only models that cost nothing are ever listed or called.
import { HOME } from './google.js';
const API = 'https://openrouter.ai/api/v1/', KEY = 'jarvis-ai-key', WAIT = 'jarvis-ai-wait';
const b64 = bytes => btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
export const connected = () => !!localStorage.getItem(KEY);
export const disconnect = () => localStorage.removeItem(KEY);

export async function connect() {
  const verifier = b64(crypto.getRandomValues(new Uint8Array(48))), state = crypto.randomUUID();
  const challenge = b64(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier)));
  localStorage.setItem(WAIT, JSON.stringify({ verifier, state }));
  location.assign('https://openrouter.ai/auth?' + new URLSearchParams({ callback_url: HOME, code_challenge: challenge, code_challenge_method: 'S256', key_label: 'Jarvis', state }));
}
// Called first when the app opens. Returns null, or a promise of a message to show.
export function returned() {
  const q = new URLSearchParams(location.search), code = q.get('code');
  if (!code) return null;
  let saved = null; try { saved = JSON.parse(localStorage.getItem(WAIT)); } catch { /* treated as missing */ }
  localStorage.removeItem(WAIT); history.replaceState(null, '', HOME + '#ask');
  if (!saved || (q.has('state') && q.get('state') !== saved.state)) return Promise.resolve('The AI sign-in could not be checked, so it was ignored. Please try again.');
  return fetch(API + 'auth/keys', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ code, code_verifier: saved.verifier, code_challenge_method: 'S256' }) })
    .then(async r => { const b = await r.json().catch(() => null); if (!r.ok || !b?.key) throw 0; localStorage.setItem(KEY, b.key); return 'AI is connected.'; })
    .catch(() => 'The AI sign-in did not finish. Please try again.');
}

const LIKED = ['nvidia/nemotron-3.5-super', 'z-ai/glm', 'google/gemma-4-31b', 'prime-intellect/', 'google/', 'nvidia/'];
const rank = id => { const i = LIKED.findIndex(x => id.startsWith(x)); return i < 0 ? LIKED.length : i; };
export const isFree = m => /:free$/.test(m.id) && !m.id.startsWith('~') && !!m.pricing && Object.values(m.pricing).every(p => Number(p) === 0) && !/toolcall/.test(m.id);
export async function models() {
  const r = await fetch(API + 'models?max_price=0', { signal: AbortSignal.timeout(20000) }); if (!r.ok) throw new Error('list');
  return (await r.json()).data.filter(isFree).map(m => ({ id: m.id, name: m.name.replace(/^[^:]*:\s*/, '').replace(/\s*\(free\)\s*$/i, ''), by: m.name.includes(':') ? m.name.split(':')[0] : '' })).sort((a, b) => rank(a.id) - rank(b.id) || a.name.localeCompare(b.name));
}

const why = (code, text = '') =>
  code === 401 ? 'The AI connection has ended. Connect it again.' :
  code === 402 ? 'This would cost money, so it was stopped. Nothing was spent.' :
  /data policy|privacy|training/i.test(text) ? 'Your OpenRouter privacy settings block this free model.' :
  code === 429 ? 'This model is busy, or today\'s free messages are used up. Try another model or wait a while.' :
  code === 403 ? 'OpenRouter refused this message.' :
  code === 404 ? 'This free model is not available any more. Pick another one.' : 'This model had a problem. Try again or pick another one.';
export class AiError extends Error { constructor(code, text) { super(why(code, text)); this.code = code; this.privacy = /data policy|privacy|training/i.test(text || ''); } }

// Sends the messages and calls onText with each new piece as it arrives.
export async function ask(model, messages, onText, signal) {
  if (!/:free$/.test(model)) throw new AiError(402); // never call a model that could cost money
  let r;
  try {
    r = await fetch(API + 'chat/completions', { method: 'POST', signal, headers: { Authorization: 'Bearer ' + localStorage.getItem(KEY), 'Content-Type': 'application/json' }, body: JSON.stringify({ model, messages, stream: true, max_tokens: 4000, provider: { max_price: { prompt: 0, completion: 0 } } }) });
  } catch (e) { if (e.name === 'AbortError') throw e; throw new Error(navigator.onLine ? 'Could not reach the AI. Try again.' : 'You are offline.'); }
  if (!r.ok) { const b = await r.json().catch(() => null); if (r.status === 401) disconnect(); throw new AiError(r.status, b?.error?.message); }
  const reader = r.body.getReader(), dec = new TextDecoder(); let buf = '', any = false, end = false;
  for (;;) {
    const { done, value } = await reader.read(); buf += done ? '\n' : dec.decode(value, { stream: true });
    const lines = buf.split('\n'); buf = lines.pop();
    for (const line of lines) {
      if (!line.startsWith('data:')) continue;
      const d = line.slice(5).trim(); if (d === '[DONE]') { end = true; continue; }
      let j; try { j = JSON.parse(d); } catch { continue; }
      if (j.error) throw new AiError(Number(j.error.code), j.error.message);
      const c = j.choices?.[0], t = c?.delta?.content; if (t) { any = true; onText(t); } if (c?.finish_reason) end = c.finish_reason;
    }
    if (done) break;
  }
  if (!any) throw new Error('This model sent back an empty answer. Try again or pick another one.');
  if (!end) throw new Error('The connection dropped before the answer finished.');
  if (end === 'length') throw new Error('The answer was too long and got cut off. Ask it to continue.');
}
