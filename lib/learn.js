// The Learn screens. Lessons are part of the app, so they work offline and use no AI messages.
import { LESSONS, TRACKS } from './lessons.js';
import { now, iso, readDate, short } from './dates.js';
import { pretty } from './chat.js';
const GAPS = [1, 3, 7, 21, 60]; // days until the next review, longer each time you know it
const mix = list => { const a = [...list]; for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
// One lesson from each track in turn.
const ORDER = LESSONS.map(l => ({ l, i: LESSONS.filter(x => x.track === l.track).indexOf(l) })).sort((a, b) => a.i - b.i || TRACKS.findIndex(t => t[0] === a.l.track) - TRACKS.findIndex(t => t[0] === b.l.track)).map(x => x.l);
const trackName = l => TRACKS.find(t => t[0] === l.track)[1];

export function makeLearn({ h, icon, rows, save, ask, segs, group }) {
  const done = () => new Map(rows().filter(r => !r.v['deleted at'] && r.v.score).map(r => [r.key, r]));
  const dueNow = (r, n) => { const d = readDate(r.v['review on']); return d.kind === 'date' && d.day <= n.day; };
  const share = l => ({ id: '', kind: 'Lesson', label: l.title, text: `${l.title}\n\n${l.text}` });
  let shown = null, el = null;

  function home() {
    const d = done(), n = now(), again = ORDER.filter(l => d.has(l.id) && dueNow(d.get(l.id), n)), next = again[0] || ORDER.find(l => !d.has(l.id)), count = LESSONS.filter(l => d.has(l.id)).length;
    const row = l => { const r = d.get(l.id), late = r && dueNow(r, n); return h('div', { class: 'row' }, h('span', { class: 't-check' + (r ? ' on' : '') }, icon('today')), h('a', { class: 'open', href: '#lesson/' + l.id, id: 'l-' + l.id }, h('span', { class: 'what' }, h('b', {}, l.title), h('small', {}, r ? `Score ${r.v.score}${r.waiting ? ', waiting to save' : ''}` : 'New')), h('time', {}, late ? 'Review' : ''))); };
    return [h('section', { class: 'hero learn' }, next ? [h('div', { class: 'tag' }, h('span', {}, again.length ? 'Time to review' : trackName(next)), icon('learn')), h('h1', {}, next.title), h('p', {}, again.length ? `${again.length} to review` : 'About 5 minutes'), h('div', { class: 'acts' }, h('a', { class: 'btn main', href: '#lesson/' + next.id }, again.length ? 'Review now' : count ? 'Next lesson' : 'Start learning'))] : [h('h1', {}, 'All lessons done'), h('p', {}, 'Jarvis will bring them back when it is time to review.')]),
      h('div', { class: 'prog' }, segs(count / LESSONS.length, 18, `${count} of ${LESSONS.length} lessons done`), h('span', {}, `${count} of ${LESSONS.length}`)),
      h('button', { class: 'btn', id: 'other', onclick: () => ask(null, 'Teach me one small topic in simple words with a real example. Then ask me 3 questions, one at a time, and wait for my answer each time. The topic is: ') }, 'Learn another topic with AI'),
      h('div', { class: 'board' }, TRACKS.map(([k, t]) => group(t, LESSONS.filter(l => l.track === k).map(row))))];
  }
  function lesson(id) {
    if (el && shown === id && el.isConnected) return el; // syncing must not restart a quiz
    const l = LESSONS.find(x => x.id === id); shown = id;
    if (!l) return el = h('div', { class: 'page read' }, h('div', { class: 'top' }, h('h1', {}, 'Lesson not found')), h('a', { class: 'btn', href: '#learn' }, 'All lessons'));
    const quiz = h('section', { class: 'quiz', 'aria-live': 'polite' }, h('button', { class: 'btn main', id: 'quiz', onclick: () => question(0, 0, mix(l.quiz)) }, 'Test yourself'));
    function question(i, right, list) {
      const [q, options, why] = list[i], after = h('div', { class: 'after' });
      const buttons = mix(options).map(o => h('button', { class: 'choice glass', onclick: e => {
        const ok = o === options[0]; if (ok) right++;
        buttons.forEach(b => { b.disabled = true; if (b.textContent === options[0]) { b.classList.add('right'); b.append(icon('today')); } }); if (!ok) e.currentTarget.classList.add('wrong');
        const go = h('button', { class: 'btn main', onclick: () => (i + 1 < list.length ? question(i + 1, right, list) : finish(right, list.length)) }, i + 1 < list.length ? 'Next question' : 'See my score');
        after.append(h('p', {}, h('b', {}, ok ? 'Correct. ' : 'Not quite. '), why), go); go.focus({ preventScroll: true }); after.scrollIntoView({ block: 'nearest' });
      } }, o));
      quiz.replaceChildren(h('p', { class: 'count' }, `Question ${i + 1} of ${list.length}`), h('h2', { tabindex: -1 }, q), ...buttons, after); quiz.querySelector('h2').focus({ preventScroll: true }); quiz.scrollIntoView({ block: 'nearest' });
    }
    function finish(right, all) {
      const old = done().get(l.id), n = now(), full = right === all;
      // Reviewing early does not push the next review further away.
      const early = old && !dueNow(old, n), times = full ? (early ? +old.v.times || 1 : Math.min(GAPS.length, (+old?.v.times || 0) + 1)) : 0;
      const day = full && early ? readDate(old.v['review on']).day : n.day + (full ? GAPS[times - 1] : 1);
      const d = done(), next = ORDER.find(x => x.id !== l.id && d.has(x.id) && dueNow(d.get(x.id), n)) || ORDER.find(x => x.id !== l.id && !d.has(x.id));
      quiz.replaceChildren(h('h2', { tabindex: -1 }, `You got ${right} of ${all}`), h('p', { class: 'lead' }, `${full ? 'You know this one.' : 'Read the lesson again when you can.'} Jarvis will bring it back on ${short(day)}.`),
        h('div', { class: 'acts' }, next ? h('a', { class: 'btn main', href: '#lesson/' + next.id }, 'Next lesson') : h('a', { class: 'btn main', href: '#learn' }, 'All lessons'), h('button', { class: 'btn', onclick: () => question(0, 0, mix(l.quiz)) }, 'Try again'), h('button', { class: 'btn', onclick: () => ask(share(l), 'Give me 3 harder practice questions on this lesson, one at a time. Wait for my answer, then tell me what I missed.') }, 'Harder questions with AI')));
      quiz.querySelector('h2').focus({ preventScroll: true });
      save(l, { score: `${right}/${all}`, times: String(times), 'review on': iso(day) }, !old && !rows().some(r => r.key === l.id));
    }
    return el = h('div', { class: 'page read' }, h('div', { class: 'top' }, h('h1', {}, l.title), h('a', { class: 'glass pill round', href: '#learn', 'aria-label': 'All lessons' }, icon('close'))),
      h('article', { class: 'answer panel' }, h('header', {}, trackName(l)), h('div', { class: 'text' }, pretty(h, l.text))),
      h('div', { class: 'notice' }, h('p', {}, h('b', {}, 'Try it on your own work. '), l.task), h('button', { class: 'btn', id: 'askl', onclick: () => ask(share(l), 'Explain this lesson in another way, with a new example. Then ask me one question to check I understood.') }, 'Ask AI about this')), quiz);
  }
  return { home, lesson };
}
