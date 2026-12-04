import { Linking } from 'react-native';

import type { StoredFile } from '@/data/types';
import { fileUrl } from '@/sync/files';

/** Phones: open a stored file with the system viewer. */
export async function openStoredFile(file: StoredFile): Promise<boolean> {
  try {
    const url = await fileUrl(file);
    if (!url || url.startsWith('data:')) return false;
    await Linking.openURL(url);
    return true;
  } catch {
    return false;
  }
}
