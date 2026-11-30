import { describe, expect, it } from 'vitest';
import { pullAll, type PageQuery, type PulledRow } from '../pull';

const T1 = '2026-11-29T10:00:00.000001+00:00';
const T2 = '2026-11-29T10:00:00.000002+00:00';
const T3 = '2026-11-29T10:00:00.000003+00:00';

const row = (id: string, updated_at: string, collection = 'staff'): PulledRow => ({ collection, id, data: { id }, deleted: false, updated_at });

/** Answers a page the way PostgREST does for the query pullAll asks for. */
function fakeServer(rows: PulledRow[]) {
  const queries: PageQuery[] = [];
  const key = (r: PulledRow) => [r.updated_at, r.collection, r.id];
  const sorted = [...rows].sort((a, b) => {
    const [x, y] = [key(a), key(b)];
    for (let i = 0; i < 3; i++) if (x[i] !== y[i]) return x[i] < y[i] ? -1 : 1;
    return 0;
  });
  const fetchPage = async (q: PageQuery) => {
    queries.push(q);
    return sorted
      .filter((r) => q.since === undefined || (q.inclusive ? r.updated_at >= q.since : r.updated_at > q.since))
      .slice(q.offset, q.offset + q.limit);
  };
  return { queries, fetchPage };
}

async function pullIds(rows: PulledRow[], since: string | undefined, limit: number) {
  const server = fakeServer(rows);
  const read: string[] = [];
  const cursor = await pullAll(server.fetchPage, (page) => read.push(...page.map((r) => r.id)), since, limit);
  return { read, cursor, queries: server.queries };
}

describe('pullAll', () => {
  it('does not skip rows when a page ends inside a group with one updated_at', async () => {
    // Page size 2, three rows at T2: the first page ends after b, partway through the group.
    const rows = [row('a', T1), row('b', T2), row('c', T2), row('d', T2), row('e', T3)];
    const { read, cursor, queries } = await pullIds(rows, undefined, 2);

    expect(read).toEqual(['a', 'b', 'c', 'd', 'e']);
    expect(cursor).toBe(T3);
    expect(queries).toEqual([
      { since: undefined, inclusive: false, offset: 0, limit: 2 },
      { since: T2, inclusive: true, offset: 1, limit: 2 }, // b already read at T2
      { since: T2, inclusive: true, offset: 3, limit: 2 }, // the whole page was at T2
    ]);
  });

  it('reads a whole group that is larger than a page', async () => {
    const { read, cursor } = await pullIds([row('x', T2), row('y', T2), row('z', T2)], T1, 2);
    expect(read).toEqual(['x', 'y', 'z']);
    expect(cursor).toBe(T2);
  });

  it('orders a group by collection, then id', async () => {
    const rows = [row('2', T2, 'staff'), row('1', T2, 'staff'), row('9', T2, 'expenses')];
    const { read } = await pullIds(rows, undefined, 2);
    expect(read).toEqual(['9', '1', '2']);
  });

  it('keeps the cursor when there is nothing new', async () => {
    const { read, cursor, queries } = await pullIds([row('a', T1)], T1, 2);
    expect(read).toEqual([]);
    expect(cursor).toBe(T1);
    expect(queries).toEqual([{ since: T1, inclusive: false, offset: 0, limit: 2 }]);
  });

  it('stops after a full page followed by an empty one', async () => {
    const { read, cursor, queries } = await pullIds([row('a', T1), row('b', T2)], undefined, 2);
    expect(read).toEqual(['a', 'b']);
    expect(cursor).toBe(T2);
    expect(queries.at(-1)).toEqual({ since: T2, inclusive: true, offset: 1, limit: 2 });
  });

  it('throws when a page fails, so the caller saves no new cursor', async () => {
    const server = fakeServer([row('a', T1), row('b', T2), row('c', T3)]);
    let calls = 0;
    const failing = (q: PageQuery) => (++calls === 2 ? Promise.reject(new Error('offline')) : server.fetchPage(q));
    await expect(pullAll(failing, () => {}, undefined, 2)).rejects.toThrow('offline');
  });

  it('reads every row for any page size and mix of shared times', async () => {
    let seed = 7;
    const rand = (n: number) => ((seed = (seed * 1103515245 + 12345) % 2 ** 31), seed % n);
    for (let round = 0; round < 200; round++) {
      const times = [0, 1, 2, 3].map((i) => `2026-11-29T10:00:0${i}+00:00`);
      const rows = Array.from({ length: rand(30) }, (_, i) => row(`r${i}`, times[rand(times.length)], rand(2) ? 'staff' : 'assets'));
      const limit = 1 + rand(5);
      const { read } = await pullIds(rows, undefined, limit);
      expect([...read].sort()).toEqual(rows.map((r) => r.id).sort());
      expect(new Set(read).size).toBe(read.length); // and none twice
    }
  });
});
