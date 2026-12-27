import test from 'node:test'; import assert from 'node:assert/strict'; import { LESSONS, TRACKS } from '../lib/lessons.js';
test('every lesson is complete', () => {
  assert.equal(new Set(LESSONS.map(l => l.id)).size, LESSONS.length);
  for (const l of LESSONS) { assert.ok(TRACKS.some(t => t[0] === l.track), l.id); assert.ok(l.title && l.text && l.task, l.id); assert.equal(l.quiz.length, 3, l.id); for (const [q, o, why] of l.quiz) { assert.ok(q && why, l.id); assert.equal(new Set(o).size, 3, l.id); } assert.equal((l.text.match(/```/g) || []).length % 2, 0, l.id); assert.ok(!/\u2014|\u2013/.test(JSON.stringify(l)), l.id); }
});
