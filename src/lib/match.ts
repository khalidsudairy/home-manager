// Offline name matching: "tomatos" → "Tomatoes", "panda supermarkt" → "Panda".
// The server-side auto-correct (Claude) fixes spelling; this keeps lists free of near-duplicates even offline.

const ARABIC_DIACRITICS = /[ً-ٰٟ]/g;

export function normalize(text: string): string {
  return text
    .toLowerCase()
    .replace(ARABIC_DIACRITICS, '')
    .replace(/[إأآا]/g, 'ا')
    .replace(/ى/g, 'ي')
    .replace(/ة/g, 'ه')
    .replace(/[^\p{L}\p{N}\s]/gu, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

export function levenshtein(a: string, b: string): number {
  if (a === b) return 0;
  if (!a.length) return b.length;
  if (!b.length) return a.length;
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) {
    const cur = [i];
    for (let j = 1; j <= b.length; j++) {
      cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    }
    prev = cur;
  }
  return prev[b.length];
}

/** 0..1, where 1 is identical after normalizing. */
export function similarity(a: string, b: string): number {
  const x = normalize(a);
  const y = normalize(b);
  if (!x || !y) return 0;
  if (x === y) return 1;
  const longest = Math.max(x.length, y.length);
  return 1 - levenshtein(x, y) / longest;
}

/**
 * Find the closest known name. Also matches when the typed text starts with the known name
 * ("panda supermarket" → "Panda"). Returns null when nothing is close enough.
 */
export function bestMatch<T>(text: string, items: T[], names: (item: T) => string[], threshold = 0.75): { item: T; score: number } | null {
  const typed = normalize(text);
  if (!typed) return null;
  let best: { item: T; score: number } | null = null;
  for (const item of items) {
    for (const name of names(item)) {
      const n = normalize(name);
      if (!n) continue;
      let score = similarity(typed, n);
      if (score < threshold && n.length >= 4 && (typed.startsWith(n + ' ') || typed.endsWith(' ' + n))) score = 0.9;
      // Plurals and small typos on short words: compare the first word too.
      const firstTyped = typed.split(' ')[0];
      if (score < threshold && typed.split(' ').length > 1 && n.split(' ').length === 1) score = Math.max(score, similarity(firstTyped, n) * 0.95);
      if (!best || score > best.score) best = { item, score };
    }
  }
  return best && best.score >= threshold ? best : null;
}
