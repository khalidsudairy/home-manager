import { useEffect } from 'react';
import { AppState } from 'react-native';

import { useStore } from '@/data/store';
import { pushSettings, syncNow } from './sync';

/** Keeps a cloud household in sync: on start, every 30 s, when the app comes back, and soon after local changes. */
export function useAutoSync() {
  const mode = useStore((s) => s.session.mode);
  const dirtyCount = useStore((s) => Object.values(s.dirty).reduce((n, ops) => n + Object.keys(ops ?? {}).length, 0));
  const settings = useStore((s) => s.settings);

  useEffect(() => {
    if (mode !== 'cloud') return;
    syncNow();
    const timer = setInterval(() => syncNow(), 30_000);
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') syncNow();
    });
    return () => {
      clearInterval(timer);
      sub.remove();
    };
  }, [mode]);

  useEffect(() => {
    if (mode !== 'cloud' || dirtyCount === 0) return;
    const timer = setTimeout(() => syncNow(), 1500);
    return () => clearTimeout(timer);
  }, [mode, dirtyCount]);

  useEffect(() => {
    if (mode === 'cloud') pushSettings();
  }, [mode, settings]);
}
