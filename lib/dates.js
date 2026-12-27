// All dates here are Malaysia time (UTC+8, no daylight saving).
// A "day" is a whole number: days since 1 Jan 1970 in Malaysia.
const MON = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
const DOW = ['sunday', 'monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday'];
const cap = s => s[0].toUpperCase() + s.slice(1);
const pad = n => String(n).padStart(2, '0');

export function now(ms = Date.now()) {
  const t = ms + 8 * 3600e3;
  return { day: Math.floor(t / 864e5), min: Math.floor((t % 864e5) / 6e4) };
}
export function toDay(y, m, d) {
  const t = Date.UTC(y, m - 1, d), x = new Date(t);
  return x.getUTCFullYear() === y && x.getUTCMonth() === m - 1 && x.getUTCDate() === d ? t / 864e5 : null;
}
export const parts = day => { const x = new Date(day * 864e5); return { y: x.getUTCFullYear(), m: x.getUTCMonth() + 1, d: x.getUTCDate(), w: x.getUTCDay() }; };
export const iso = day => { const p = parts(day); return `${p.y}-${pad(p.m)}-${pad(p.d)}`; };
export const nice = day => { const p = parts(day); return `${p.d} ${cap(MON[p.m - 1])} ${p.y}`; };
export const short = day => { const p = parts(day); return `${p.d} ${cap(MON[p.m - 1])}`; };
export const weekday = day => cap(DOW[parts(day).w]);
export const long = day => { const p = parts(day); return `${weekday(day)}, ${p.d} ${['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'][p.m - 1]}`; };
export const clock = min => `${pad(Math.floor(min / 60))}:${pad(min % 60)}`;
export const serial = day => day + 25569; // the number Google Sheets uses for a date
export const stamp = (ms = Date.now()) => { const n = now(ms); return `${iso(n.day)} ${clock(n.min)}`; };

function time(s) {
  let m = /^(\d{1,2})(?::|\.)(\d{2})\s*(am|pm)?$/i.exec(s) || /^(\d{1,2})()\s*(am|pm)$/i.exec(s);
  if (!m) return null;
  let h = +m[1]; const mi = +(m[2] || 0), ap = (m[3] || '').toLowerCase();
  if (ap && (h < 1 || h > 12)) return null;
  if (ap === 'pm' && h < 12) h += 12;
  if (ap === 'am' && h === 12) h = 0;
  return h < 24 && mi < 60 ? h * 60 + mi : null;
}

// Reads a date written in a Sheet. Never guesses.
// kind: "none" (no date given), "date", or "unknown" (text we cannot read safely).
export function readDate(text) {
  const raw = String(text ?? '').trim();
  if (!raw || /^(not stated|none|n\/a|-)\b/i.test(raw) || raw === '-') return { kind: 'none', raw };
  const m = /^(\d{1,2})\s+([a-z]{3,9})\.?\s+(\d{4})(.*)$/i.exec(raw), i = /^(\d{4})-(\d{1,2})-(\d{1,2})(.*)$/.exec(raw), s = /^(\d{1,2})\/(\d{1,2})\/(\d{4})(.*)$/.exec(raw);
  let day = null, rest = '';
  if (m) {
    const at = MON.indexOf(m[2].slice(0, 3).toLowerCase());
    const full = ['january', 'february', 'march', 'april', 'may', 'june', 'july', 'august', 'september', 'october', 'november', 'december'][at] || '';
    if (at >= 0 && (full.startsWith(m[2].toLowerCase()) || m[2].toLowerCase() === 'sept')) day = toDay(+m[3], at + 1, +m[1]);
    rest = m[4];
  } else if (i) { day = toDay(+i[1], +i[2], +i[3]); rest = i[4]; }
  else if (s) { day = toDay(+s[3], +s[2], +s[1]); rest = s[4]; }
  if (day === null) return { kind: 'unknown', raw };
  rest = rest.replace(/^[,\s]+/, '').trim();
  if (!rest) return { kind: 'date', day, min: null, raw };
  if (/^end of (the )?day$/i.test(rest)) return { kind: 'date', day, min: null, end: true, raw };
  const t = time(rest.replace(/^at\s+/i, '').replace(/^(\d{1,2}:\d{2}):\d{2}$/, '$1'));
  return t === null ? { kind: 'unknown', raw } : { kind: 'date', day, min: t, raw };
}
export const passed = (d, n) => d.kind === 'date' && (d.day < n.day || (d.day === n.day && d.min !== null && d.min < n.min));

// Turns "ERD due Friday 3pm" into a task. No AI: only these simple patterns.
export function quickAdd(text, projects, n = now()) {
  let s = ' ' + text.trim().replace(/\s+/g, ' ') + ' ', day = null, min = null, priority = 'Normal';
  const lead = '(?:\\s(?:is )?(?:due|by|on|before|for))?\\s';
  const take = (re, fn) => {
    const m = new RegExp(lead + '(?:' + re + ')(?=[\\s,.!])', 'i').exec(s);
    if (!m) return false;
    const r = fn(m); if (r === null) return false;
    s = s.slice(0, m.index) + ' ' + s.slice(m.index + m[0].length); return true;
  };
  const p = parts(n.day), mon = '(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*';
  const set = d => (d === null ? null : (day = d));
  const near = (m, d) => { const a = toDay(p.y, m, d); return a !== null && a >= n.day ? a : toDay(p.y + 1, m, d); };
  const idx = x => MON.indexOf(x.slice(0, 3).toLowerCase()) + 1;
  take('(\\d{4})-(\\d{1,2})-(\\d{1,2})', m => set(toDay(+m[1], +m[2], +m[3]))) ||
  take('(\\d{1,2})/(\\d{1,2})/(\\d{4})', m => set(toDay(+m[3], +m[2], +m[1]))) ||
  take('(\\d{1,2})(?:st|nd|rd|th)? ' + mon + '(?:,? (\\d{4}))?', m => set(m[3] ? toDay(+m[3], idx(m[2]), +m[1]) : near(idx(m[2]), +m[1]))) ||
  take(mon + ' (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?', m => set(m[3] ? toDay(+m[3], idx(m[1]), +m[2]) : near(idx(m[1]), +m[2]))) ||
  take('(\\d{1,2})/(\\d{1,2})', m => set(near(+m[2], +m[1]))) ||
  take('in (\\d{1,3}) (day|week)s?', m => set(n.day + m[1] * (m[2].toLowerCase() === 'week' ? 7 : 1))) ||
  take('(?:today|tonight)', () => set(n.day)) ||
  take('(?:tomorrow|tmrw?|tmr)', () => set(n.day + 1)) ||
  take('(next |this )?(sun|mon|tue|wed|thu|fri|sat)(?:day|s|sday|nesday|r|rs|rsday|urday)?', m => {
    const w = DOW.findIndex(x => x.startsWith(m[2].toLowerCase()));
    if (/next/i.test(m[1] || '')) return set(n.day - ((p.w + 6) % 7) + 7 + ((w + 6) % 7)); // weeks start on Monday
    return set(n.day + ((w - p.w + 7) % 7));
  });
  const at = /\s(?:(?:at|by|before) )?(\d{1,2}(?::\d{2})?\s?(?:am|pm)|\d{1,2}:\d{2})(?=[\s,.!])/i.exec(s);
  if (at && time(at[1]) !== null) { min = time(at[1]); s = s.slice(0, at.index) + ' ' + s.slice(at.index + at[0].length); if (day === null) day = min > n.min ? n.day : n.day + 1; }
  s = s.replace(/\s(urgent|high priority|!high)(?=[\s,.!])/i, () => { priority = 'High'; return ' '; })
       .replace(/\s(low priority|!low)(?=[\s,.!])/i, () => { priority = 'Low'; return ' '; });
  let title = s.replace(/\s+/g, ' ').trim().replace(/\s(due|by|on)$/i, '').replace(/^[,.\s]+|[,.\s]+$/g, '');
  const words = x => x.toLowerCase().match(/[a-z0-9]{3,}/g) || [];
  const skip = new Set(['the', 'and', 'for', 'with', 'project', 'due']);
  const has = new Set(words(text)); let best = null, score = 0, tie = false;
  for (const pr of projects) {
    const c = words(pr.name).filter(w => !skip.has(w) && (has.has(w) || has.has(w + 's') || has.has(w.replace(/s$/, '')))).length;
    if (c > score) { best = pr; score = c; tie = false; } else if (c && c === score) tie = true;
  }
  return { title: title ? cap(title) : '', due: day === null ? '' : iso(day) + (min === null ? '' : ' ' + clock(min)), priority, projectId: best && !tie ? best.id : '' };
}
