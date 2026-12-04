// Two-way sync with the `records` table (docs/DATA_MODEL.md › Sync).
import { COLLECTION_KEYS, useStore, type Dirty } from '@/data/store';
import { COLLECTIONS, type CollectionKey } from '@/data/types';
import { supabase } from './client';
import { pullAll, type PulledRow } from './pull';

const KEY_BY_COLLECTION = Object.fromEntries(Object.entries(COLLECTIONS).map(([k, v]) => [v, k])) as Record<string, CollectionKey>;

let running: Promise<void> | null = null;

/** Push local changes, then pull everything newer than the last pull. Safe to call often. */
export function syncNow(): Promise<void> {
  if (!running) running = doSync().finally(() => (running = null));
  return running;
}

async function doSync() {
  const db = supabase();
  const state = useStore.getState();
  const { householdId, mode } = state.session;
  if (!db || mode !== 'cloud' || !householdId) return;
  state.setSync({ status: 'syncing', message: undefined });
  try {
    // Push
    const dirty: Dirty = JSON.parse(JSON.stringify(state.dirty));
    const rows: { household_id: string; collection: string; id: string; data: unknown; deleted: boolean }[] = [];
    for (const key of COLLECTION_KEYS) {
      const ops = dirty[key];
      if (!ops) continue;
      const list = state[key] as { id: string }[];
      for (const [id, op] of Object.entries(ops)) {
        const item = list.find((x) => x.id === id);
        if (op === 'put' && item) rows.push({ household_id: householdId, collection: COLLECTIONS[key], id, data: item, deleted: false });
        else rows.push({ household_id: householdId, collection: COLLECTIONS[key], id, data: item ?? { id }, deleted: true });
      }
    }
    let rejected = 0;
    for (let i = 0; i < rows.length; i += 500) {
      const chunk = rows.slice(i, i + 500);
      const { error } = await db.from('records').upsert(chunk, { onConflict: 'household_id,collection,id' });
      if (error) {
        // One row the server refuses (for example a permission rule) must not block the rest.
        for (const row of chunk) {
          const res = await db.from('records').upsert(row, { onConflict: 'household_id,collection,id' });
          if (res.error) rejected += 1;
        }
      }
    }
    useStore.getState().clearDirty(dirty);

    // Pull (see pull.ts for why pages continue with `>=` and an offset)
    const cursor = await pullAll(
      async ({ since, inclusive, offset, limit }) => {
        let query = db
          .from('records')
          .select('collection,id,data,deleted,updated_at')
          .eq('household_id', householdId);
        if (since) query = inclusive ? query.gte('updated_at', since) : query.gt('updated_at', since);
        const { data, error } = await query
          .order('updated_at', { ascending: true })
          .order('collection', { ascending: true })
          .order('id', { ascending: true })
          .range(offset, offset + limit - 1);
        if (error) throw new Error(error.message);
        return (data ?? []) as PulledRow[];
      },
      (page) => {
        const known = page.filter((r) => KEY_BY_COLLECTION[r.collection]);
        // Don't overwrite local edits that haven't been pushed yet.
        const pending = useStore.getState().dirty;
        useStore.getState().applyRemote(
          known
            .filter((r) => !pending[KEY_BY_COLLECTION[r.collection]]?.[r.id])
            .map((r) => ({ key: KEY_BY_COLLECTION[r.collection], id: r.id, data: r.data, deleted: r.deleted })),
        );
      },
      useStore.getState().sync.lastPulledAt,
    );
    // Saved only now that the whole pull has finished.
    useStore.getState().setSync({
      status: rejected ? 'error' : 'idle',
      message: rejected ? `${rejected} change(s) were refused by the server` : undefined,
      lastPulledAt: cursor,
      lastSyncedAt: new Date().toISOString(),
    });
  } catch (e) {
    useStore.getState().setSync({ status: 'error', message: e instanceof Error ? e.message : String(e) });
  }
}

/** Save the person's appearance settings to their account. */
export async function pushSettings() {
  const db = supabase();
  const s = useStore.getState();
  if (!db || s.session.mode !== 'cloud' || !s.session.userId) return;
  await db.from('user_settings').upsert({ user_id: s.session.userId, accent: s.settings.accent, mode: s.settings.mode, lang: s.settings.lang, updated_at: new Date().toISOString() });
}
