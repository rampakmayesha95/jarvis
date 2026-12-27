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

// Reads an answer that arrives in pieces. onData gets each piece as it comes.
async function pieces(r, onData) {
  const reader = r.body.getReader(), dec = new TextDecoder(); let buf = '';
  for (;;) {
    const { done, value } = await reader.read(); buf += done ? '\n' : dec.decode(value, { stream: true });
    const lines = buf.split('\n'); buf = lines.pop();
    for (const line of lines) { if (!line.startsWith('data:')) continue; const d = line.slice(5).trim(); let j; try { j = d === '[DONE]' ? d : JSON.parse(d); } catch { continue; } onData(j); }
    if (done) return;
  }
}
const finish = (any, end) => {
  if (!any) throw new Error('This model sent back an empty answer. Try again or pick another one.');
  if (!end) throw new Error('The connection dropped before the answer finished.');
  if (end === 'length') throw new Error('The answer was too long and got cut off. Ask it to continue.');
};
const post = async (url, headers, body, signal) => {
  try { return await fetch(url, { method: 'POST', signal, headers: { 'Content-Type': 'application/json', ...headers }, body: JSON.stringify(body) }); } catch (e) { if (e.name === 'AbortError') throw e; throw new Error(navigator.onLine ? 'Could not reach the AI. Try again.' : 'You are offline.'); }
};

// Sends the messages and calls onText with each new piece as it arrives.
export async function ask(model, messages, onText, signal) {
  if (model.startsWith('gemini:')) return gemini.ask(model.slice(7), messages, onText, signal);
  if (!/:free$/.test(model)) throw new AiError(402); // never call a model that could cost money
  const r = await post(API + 'chat/completions', { Authorization: 'Bearer ' + localStorage.getItem(KEY) }, { model, messages, stream: true, max_tokens: 4000, provider: { max_price: { prompt: 0, completion: 0 } } }, signal);
  if (!r.ok) { const b = await r.json().catch(() => null); if (r.status === 401) disconnect(); throw new AiError(r.status, b?.error?.message); }
  let any = false, end = false;
  await pieces(r, j => {
    if (j === '[DONE]') { end = end || true; return; }
    if (j.error) throw new AiError(Number(j.error.code), j.error.message);
    const c = j.choices?.[0], t = c?.delta?.content; if (t) { any = true; onText(t); } if (c?.finish_reason) end = c.finish_reason;
  });
  finish(any, end);
}

// Gemini, straight from Google, with your own free key. The key stays on this device and is never put in an address.
const G = 'https://generativelanguage.googleapis.com/v1beta/', GKEY = 'jarvis-gemini-key';
const gWhy = (code, text = '') =>
  /api.?key|API_KEY/i.test(text) || code === 401 ? 'Google did not accept the Gemini key. Add it again.' :
  /location/i.test(text) ? 'Google does not offer the free Gemini key where you are.' :
  code === 429 ? 'Gemini\'s free messages are used up for now. Wait a while or pick another model.' :
  code === 403 ? 'Google refused this. Check the key in Google AI Studio.' :
  code === 404 ? 'This Gemini model is not available any more. Pick another one.' :
  code >= 500 ? 'Gemini is busy. Try again in a minute.' : 'Gemini had a problem. Try again or pick another model.';
const gError = async r => { const b = await r.json().catch(() => null), e = new AiError(r.status, ''); e.message = gWhy(r.status, b?.error?.message); return e; };
// Only the small Flash models are ever used. They are the ones Google gives away, and Pro models are left out.
export function pickGemini(list) {
  const names = list.filter(m => m.supportedGenerationMethods?.includes('generateContent')).map(m => m.name.replace(/^models\//, ''));
  return [['Gemini Flash', 'flash'], ['Gemini Flash-Lite', 'flash-lite']].flatMap(([name, k]) => {
    const alias = `gemini-${k}-latest`, best = names.filter(n => new RegExp(`^gemini-[\\d.]+-${k}$`).test(n)).sort((a, b) => parseFloat(b.slice(7)) - parseFloat(a.slice(7)))[0], id = names.includes(alias) ? alias : best;
    return id ? [{ id: 'gemini:' + id, name, by: 'Google, your own key' }] : [];
  });
}
export const gemini = {
  connected: () => !!localStorage.getItem(GKEY),
  disconnect: () => localStorage.removeItem(GKEY),
  async models(key = localStorage.getItem(GKEY)) {
    let r; try { r = await fetch(G + 'models?pageSize=1000', { headers: { 'x-goog-api-key': key }, signal: AbortSignal.timeout(20000) }); } catch { throw new Error(navigator.onLine ? 'Could not reach Google. Try again.' : 'You are offline.'); }
    if (!r.ok) throw await gError(r);
    return pickGemini((await r.json()).models || []);
  },
  async connect(key) { const l = await gemini.models(key); if (!l.length) throw new Error('This key has no free Gemini chat model.'); localStorage.setItem(GKEY, key); return l; },
  async ask(model, messages, onText, signal) {
    if (!/^gemini-[\d.]*-?flash(-lite)?(-latest)?$/.test(model)) throw new AiError(402);
    const sys = messages.filter(m => m.role === 'system').map(m => m.content).join('\n');
    const r = await post(`${G}models/${model}:streamGenerateContent?alt=sse`, { 'x-goog-api-key': localStorage.getItem(GKEY) }, { systemInstruction: { parts: [{ text: sys }] }, contents: messages.filter(m => m.role !== 'system').map(m => ({ role: m.role === 'assistant' ? 'model' : 'user', parts: [{ text: m.content }] })), generationConfig: { maxOutputTokens: 8192 } }, signal);
    if (!r.ok) throw await gError(r);
    let any = false, end = false, refused = false;
    await pieces(r, j => {
      if (j.error) { const e = new AiError(Number(j.error.code), ''); e.message = gWhy(Number(j.error.code), j.error.message); throw e; }
      if (j.promptFeedback?.blockReason) refused = true;
      const c = j.candidates?.[0]; for (const p of c?.content?.parts || []) if (p.text && !p.thought) { any = true; onText(p.text); }
      if (c?.finishReason) { end = c.finishReason === 'MAX_TOKENS' ? 'length' : c.finishReason; if (!['STOP', 'MAX_TOKENS'].includes(c.finishReason)) refused = true; }
    });
    if (refused) throw new Error(any ? 'Gemini stopped before it finished.' : 'Gemini would not answer this one. Try other words.');
    finish(any, end);
  },
};
export const ready = () => connected() || gemini.connected();
// Every model you can use now. If one service is down, the other still shows.
export async function all() {
  const l = await Promise.allSettled([gemini.connected() ? gemini.models() : [], connected() ? models() : []]);
  const got = l.flatMap(x => x.value || []); if (!got.length) throw l.find(x => x.reason)?.reason || new Error('none');
  return got;
}
// Your own accounts. These open outside Jarvis, and you bring the answer back.
export const APPS = [{ id: 'app:chatgpt', name: 'ChatGPT', url: 'https://chatgpt.com/', q: true }, { id: 'app:gemini', name: 'Gemini app', url: 'https://gemini.google.com/app' }, { id: 'app:copilot', name: 'Copilot', url: 'https://copilot.microsoft.com/' }, { id: 'app:claude', name: 'Claude', url: 'https://claude.ai/new', q: true }].map(a => ({ ...a, app: true, by: 'Your own account, opens outside Jarvis' }));
export const appLink = (a, text) => { const q = encodeURIComponent(text); return a.q && q.length <= 6000 ? `${a.url}?q=${q}` : a.url; };
