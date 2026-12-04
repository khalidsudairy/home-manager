import { DarkTheme, DefaultTheme, Stack, ThemeProvider as NavThemeProvider } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect, useMemo, useState } from 'react';
import { I18nManager, Platform, View } from 'react-native';

import { useStore } from '@/data/store';
import { useAutoSync } from '@/sync/useSync';
import { ThemeProvider, useTheme } from '@/theme/ThemeProvider';
import { useAppFonts } from '@/theme/useAppFonts';

// Full-screen pages pushed over the tabs.
const PAGES = ['staff/[id]/index', 'assets/[id]/index'];

// Everything else opens as a sheet.
const MODALS = [
  'staff/new',
  'staff/[id]/edit',
  'staff/[id]/pay',
  'staff/[id]/raise',
  'staff/[id]/loan',
  'staff/[id]/deduction',
  'staff/[id]/benefit',
  'staff/[id]/document',
  'staff/[id]/extend',
  'staff/[id]/clearance',
  'staff/[id]/login',
  'staff/leave',
  'staff/task',
  'staff/tasks',
  'staff/calendar',
  'expenses/new',
  'expenses/[id]',
  'expenses/scan',
  'expenses/budgets',
  'stores/[id]',
  'stores/edit/[id]',
  'bills/[id]',
  'subscriptions/[id]',
  'cash/[staffId]',
  'assets/new',
  'assets/[id]/edit',
  'assets/[id]/reading',
  'assets/[id]/event',
  'assets/[id]/sticker',
  'documents/new',
  'documents/[id]',
  'reports/new',
  'maintenance/index',
  'maintenance/new',
  'maintenance/[id]',
  'providers/index',
  'providers/[id]',
  'projects/index',
  'projects/[id]',
  'inventory/new',
  'inventory/count',
  'settings/appearance',
  'settings/language',
  'settings/property',
  'settings/reset',
  'settings/account',
  'settings/activity',
  'settings/preview',
];

function useHydrated() {
  const [hydrated, setHydrated] = useState(() => useStore.persist.hasHydrated());
  useEffect(() => {
    const unsub = useStore.persist.onFinishHydration(() => setHydrated(true));
    if (useStore.persist.hasHydrated()) setHydrated(true);
    // Never hang on a blank screen if storage is slow or blocked.
    const timer = setTimeout(() => setHydrated(true), 1500);
    return () => {
      unsub();
      clearTimeout(timer);
    };
  }, []);
  return hydrated;
}

/** Keeps the layout direction in step with the chosen language. */
function useDirection() {
  const lang = useStore((s) => s.settings.lang);
  useEffect(() => {
    const rtl = lang === 'ar';
    if (Platform.OS === 'web') {
      if (typeof document !== 'undefined') {
        document.documentElement.dir = rtl ? 'rtl' : 'ltr';
        document.documentElement.lang = lang;
      }
    } else {
      I18nManager.allowRTL(true);
      if (I18nManager.isRTL !== rtl) I18nManager.forceRTL(rtl);
    }
  }, [lang]);
}

function RootStack() {
  const { colors, scheme } = useTheme();
  const signedIn = useStore((s) => s.session.signedIn);
  const lang = useStore((s) => s.settings.lang);
  useDirection();
  useAutoSync();

  const navTheme = useMemo(() => {
    const base = scheme === 'dark' ? DarkTheme : DefaultTheme;
    return {
      ...base,
      colors: { ...base.colors, background: colors.bg, card: colors.bg, text: colors.ink, border: colors.line, primary: colors.accent },
    };
  }, [scheme, colors]);

  return (
    <NavThemeProvider value={navTheme}>
      <StatusBar style={scheme === 'dark' ? 'light' : 'dark'} />
      {/* key: remount on language change so every screen re-lays out in the new direction */}
      <View key={lang} style={{ flex: 1, backgroundColor: colors.bg }}>
        <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.bg } }}>
          <Stack.Protected guard={signedIn}>
            <Stack.Screen name="(tabs)" />
            {PAGES.map((name) => (
              <Stack.Screen key={name} name={name} />
            ))}
            {MODALS.map((name) => (
              <Stack.Screen key={name} name={name} options={{ presentation: 'modal' }} />
            ))}
          </Stack.Protected>
          <Stack.Protected guard={!signedIn}>
            <Stack.Screen name="sign-in" />
          </Stack.Protected>
          <Stack.Screen name="+not-found" />
        </Stack>
      </View>
    </NavThemeProvider>
  );
}

export default function RootLayout() {
  const fontsReady = useAppFonts();
  const hydrated = useHydrated();
  if (!fontsReady || !hydrated) return null;
  return (
    <ThemeProvider>
      <RootStack />
    </ThemeProvider>
  );
}
