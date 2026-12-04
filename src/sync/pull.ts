// Paging for the pull half of sync (docs/DATA_MODEL.md › Sync › Pull). Pure, so it can be tested
// without Supabase or the store.

export type PulledRow = { collection: string; id: string; data: unknown; deleted: boolean; updated_at: string };

/** Where a page starts. */
export type PageQuery = {
  /** Rows after this `updated_at`; every row when undefined (a first sync). */
  since?: string;
  /** `updated_at >= since` instead of `>`, to carry on inside a group of rows that share one time. */
  inclusive: boolean;
  /** Rows to skip at the start: the ones at `since` already read. */
  offset: number;
  limit: number;
};

export const PAGE = 1000;

/**
 * The server stamps `updated_at` with the time of the whole push (Postgres `now()`), so many rows
 * share one value. With plain `updated_at > last` paging, a full page that ends inside such a group
 * would skip the rest of it for good. So pages are ordered by (updated_at, collection, id), and after
 * a full page the next one continues with `updated_at >= last`, past the rows already read at that time.
 *
 * `fetchPage` must return rows in that order. Returns the cursor to save for the next sync. The caller
 * saves it only once this has finished: an interrupted pull starts again from the old cursor, and
 * applying a row twice is harmless.
 */
export async function pullAll(
  fetchPage: (q: PageQuery) => Promise<PulledRow[]>,
  apply: (rows: PulledRow[]) => void,
  since: string | undefined,
  limit = PAGE,
): Promise<string | undefined> {
  let inclusive = false;
  let offset = 0;
  for (;;) {
    const rows = await fetchPage({ since, inclusive, offset, limit });
    apply(rows);
    if (!rows.length) break;
    const last = rows[rows.length - 1].updated_at;
    if (rows.length < limit) {
      since = last;
      break;
    }
    // A full page: there may be more rows at `last`.
    if (inclusive && last === since) {
      offset += rows.length; // the whole page was at `since`
    } else {
      let readAtLast = 0;
      for (let i = rows.length - 1; i >= 0 && rows[i].updated_at === last; i--) readAtLast += 1;
      since = last;
      offset = readAtLast;
    }
    inclusive = true;
  }
  return since;
}
