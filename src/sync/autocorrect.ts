// Spelling fix + matching to known names.
// 1. Offline: match to an existing name ("tomatos" → "Tomatoes") so lists don't fill with near-duplicates.
// 2. Online (account connected and API key set on the server): the `autocorrect` function fixes spelling.
import { bestMatch } from '@/lib/match';
import { useStore } from '@/data/store';
import { supabase } from './client';

export type Corrected = { text: string; original?: string; matchedName?: string };

export async function autocorrect(text: string, known: string[] = []): Promise<Corrected> {
  const typed = text.trim();
  if (!typed) return { text: typed };
  const local = bestMatch(typed, known, (k) => [k]);
  if (local && local.item !== typed) return { text: local.item, original: typed, matchedName: local.item };
  if (local) return { text: typed };

  const db = supabase();
  if (!db || useStore.getState().session.mode !== 'cloud') return { text: typed };
  try {
    const { data, error } = await db.functions.invoke('autocorrect', { body: { text: typed, known: known.slice(0, 200) } });
    if (error || !data) return { text: typed };
    const out = (data.matched as string | null) || (data.text as string) || typed;
    return out !== typed ? { text: out, original: typed, matchedName: data.matched ?? undefined } : { text: typed };
  } catch {
    return { text: typed };
  }
}
