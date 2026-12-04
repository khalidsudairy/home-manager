// Saving and showing photos and documents.
// Connected account: upload to Supabase storage and keep only the path (signed URLs to show them).
// Sample-data mode: keep a small copy on the device as a data URL; it is never synced.
import { useEffect, useState } from 'react';

import { useStore } from '@/data/store';
import type { StoredFile } from '@/data/types';
import type { PickedFile } from '@/lib/pickFiles';
import { supabase } from './client';

const BUCKET = 'household-files';
/** Device storage in the browser is small, so sample-data mode keeps files under this size. */
export const LOCAL_LIMIT_BYTES = 2_000_000;

export type SaveResult = { ok: true; file: StoredFile } | { ok: false; error: 'tooLarge' | 'upload'; message?: string };

function dataUrlToBytes(dataUrl: string): Uint8Array {
  const base64 = dataUrl.slice(dataUrl.indexOf(',') + 1);
  const bin = typeof atob === 'function' ? atob(base64) : '';
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

const safeName = (name: string) => name.replace(/[^\w.\-]+/g, '_').slice(-80);

/**
 * Store a picked file. `folder` is the part after the household id, for example `assets/<assetId>`.
 * `name` is the file name to use (an id-based name keeps paths unique).
 */
export async function saveFile(picked: PickedFile, folder: string, name: string): Promise<SaveResult> {
  const { mode, householdId } = useStore.getState().session;
  const db = supabase();
  if (mode === 'cloud' && db && householdId) {
    const path = `${householdId}/${folder}/${safeName(name)}`;
    const { error } = await db.storage.from(BUCKET).upload(path, dataUrlToBytes(picked.dataUrl), { contentType: picked.mime, upsert: true });
    if (error) return { ok: false, error: 'upload', message: error.message };
    return { ok: true, file: { path, mime: picked.mime, size: picked.size } };
  }
  if (picked.size > LOCAL_LIMIT_BYTES) return { ok: false, error: 'tooLarge' };
  return { ok: true, file: { dataUrl: picked.dataUrl, mime: picked.mime, size: picked.size } };
}

export async function deleteFile(file: StoredFile | undefined) {
  const db = supabase();
  if (!file?.path || !db) return;
  try {
    await db.storage.from(BUCKET).remove([file.path]);
  } catch {
    // The record is removed either way; a leftover file is harmless.
  }
}

const signed = new Map<string, { url: string; expires: number }>();

export async function fileUrl(file: StoredFile | undefined): Promise<string | null> {
  if (!file) return null;
  if (file.dataUrl) return file.dataUrl;
  if (!file.path) return null;
  const cached = signed.get(file.path);
  if (cached && cached.expires > Date.now() + 60_000) return cached.url;
  const db = supabase();
  if (!db) return null;
  const { data, error } = await db.storage.from(BUCKET).createSignedUrl(file.path, 3600);
  if (error || !data?.signedUrl) return null;
  signed.set(file.path, { url: data.signedUrl, expires: Date.now() + 3600_000 });
  return data.signedUrl;
}

/** The address to show a stored photo or file, or null while loading / unavailable. */
export function useFileUrl(file: StoredFile | undefined): string | null {
  const [url, setUrl] = useState<string | null>(file?.dataUrl ?? null);
  const key = file?.dataUrl ? `d:${file.dataUrl.length}:${file.dataUrl.slice(-24)}` : file?.path ?? '';
  useEffect(() => {
    let alive = true;
    if (file?.dataUrl) {
      setUrl(file.dataUrl);
      return;
    }
    setUrl(null);
    fileUrl(file).then((u) => alive && setUrl(u));
    return () => {
      alive = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);
  return url;
}
