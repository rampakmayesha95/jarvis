import test from 'node:test';
import assert from 'node:assert/strict';
import { readDate, quickAdd, now, iso, toDay, passed, serial, nice } from '../lib/dates.js';
const N = { day: toDay(2026, 12, 27), min: 20 * 60 }; // Sunday
const P = [{ id: 'a', name: 'Garden shed ERD' }, { id: 'b', name: 'Holiday applications' }];
test('closing dates', () => {
  const d = (s, day, min, end) => { const r = readDate(s); assert.equal(r.kind, 'date', s); assert.equal(iso(r.day), day); assert.equal(r.min, min); assert.equal(!!r.end, !!end); };
  d('28 Dec 2026, 16:00', '2026-12-28', 960); d('30 Dec 2026, end of day', '2026-12-30', null, true); d('31 Dec 2026', '2026-12-31', null);
  d('5 Jan 2027, 18:00', '2027-01-05', 1080); d('2027-01-05 09:30', '2027-01-05', 570); d('5/1/2027', '2027-01-05', null); d('5 January 2027, 4pm', '2027-01-05', 960);
  for (const s of ['', 'Not stated', 'Not stated (posted 20 Dec 2026)', undefined]) assert.equal(readDate(s).kind, 'none', s);
  for (const s of ['31 Feb 2027', 'Soon', 'Dec 2026', '28 Dec', '28 Dec 2026 or later', '28 Dec 2026, 25:00', '3 Marble 2027']) assert.equal(readDate(s).kind, 'unknown', s);
});
test('passed', () => {
  assert.equal(passed(readDate('27 Dec 2026, 19:59'), N), true); assert.equal(passed(readDate('27 Dec 2026'), N), false); assert.equal(passed(readDate('Not stated'), N), false);
});
test('Malaysia time', () => { assert.equal(iso(now(Date.UTC(2026, 11, 27, 15, 59)).day), '2026-12-27'); assert.equal(iso(now(Date.UTC(2026, 11, 27, 16, 0)).day), '2026-12-28'); assert.equal(serial(toDay(2026, 12, 26)), 46382); assert.equal(nice(toDay(2027, 1, 5)), '5 Jan 2027'); });
test('quick add', () => {
  const q = (t, title, due, id = '', pr = 'Normal') => assert.deepEqual(quickAdd(t, P, N), { title, due, priority: pr, projectId: id }, t);
  q('ERD due Friday', 'ERD', '2027-01-01', 'a'); q('email tutor tomorrow 3pm', 'Email tutor', '2026-12-28 15:00'); q('call bank next monday', 'Call bank', '2026-12-28');
  q('send applications by 5 Jan', 'Send applications', '2027-01-05', 'b'); q('report due 5/1/2027 urgent', 'Report', '2027-01-05', '', 'High'); q('fix bug in 3 days', 'Fix bug', '2026-12-30');
  q('buy milk', 'Buy milk', ''); q('monitor the sunscreen', 'Monitor the sunscreen', ''); q('march notes', 'March notes', ''); q('slides due today', 'Slides', '2026-12-27'); q('draft by Jan 10', 'Draft', '2027-01-10'); q('meet at 9am', 'Meet', '2026-12-28 09:00'); q('buy 31 feb thing', 'Buy 31 feb thing', '');
});
