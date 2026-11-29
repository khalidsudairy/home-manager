import type { StoredFile } from '@/data/types';
import { fileUrl } from '@/sync/files';

/** Web: open a stored file in a new tab (PDFs open in the browser's viewer). */
export async function openStoredFile(file: StoredFile): Promise<boolean> {
  try {
    let url = await fileUrl(file);
    if (!url) return false;
    if (url.startsWith('data:')) {
      // Browsers block opening data: addresses directly; a blob address works.
      const blob = await (await fetch(url)).blob();
      url = URL.createObjectURL(blob);
    }
    const w = window.open(url, '_blank', 'noopener');
    return !!w;
  } catch {
    return false;
  }
}
