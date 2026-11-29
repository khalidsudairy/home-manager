import { DarkTheme, DefaultTheme, Stack, ThemeProvider as NavThemeProvider } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect, useMemo, useState } from 'react';
import { I18nManager, Platform, View } from 'react-native';

import { useStore } from '@/data/store';
import { ThemeProvider, useTheme } from '@/theme/ThemeProvider';
import { useAppFonts } from '@/theme/useAppFonts';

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
            <Stack.Screen name="staff/[id]/index" />
            <Stack.Screen name="staff/new" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/edit" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/pay" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/raise" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/loan" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/deduction" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/benefit" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/document" options={{ presentation: 'modal' }} />
            <Stack.Screen name="staff/[id]/extend" options={{ presentation: 'modal' }} />
            <Stack.Screen name="settings/appearance" options={{ presentation: 'modal' }} />
            <Stack.Screen name="settings/language" options={{ presentation: 'modal' }} />
            <Stack.Screen name="settings/property" options={{ presentation: 'modal' }} />
            <Stack.Screen name="settings/reset" options={{ presentation: 'modal' }} />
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
