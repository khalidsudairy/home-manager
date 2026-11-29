import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { Platform, useColorScheme } from 'react-native';

import { useStore } from '@/data/store';
import { buildColors, type AccentKey, type Colors, type Scheme } from './tokens';

type Theme = { scheme: Scheme; colors: Colors; accentKey: AccentKey };

const ThemeContext = createContext<Theme | null>(null);

function readHostTheme(): Scheme | null {
  if (Platform.OS !== 'web' || typeof document === 'undefined') return null;
  const v = document.documentElement.getAttribute('data-theme');
  return v === 'dark' || v === 'light' ? v : null;
}

/** On the web, a host page can force light or dark with <html data-theme="…">; "System" follows it. */
function useHostTheme(): Scheme | null {
  const [value, setValue] = useState<Scheme | null>(readHostTheme);
  useEffect(() => {
    if (Platform.OS !== 'web' || typeof MutationObserver === 'undefined') return;
    const observer = new MutationObserver(() => setValue(readHostTheme()));
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
    return () => observer.disconnect();
  }, []);
  return value;
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const system = useColorScheme();
  const host = useHostTheme();
  const mode = useStore((s) => s.settings.mode);
  const accentKey = useStore((s) => s.settings.accent);
  const scheme: Scheme = mode === 'system' ? (host ?? (system === 'dark' ? 'dark' : 'light')) : mode;
  const value = useMemo(() => ({ scheme, colors: buildColors(scheme, accentKey), accentKey }), [scheme, accentKey]);
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}

export function useTheme(): Theme {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme must be used inside ThemeProvider');
  return ctx;
}
