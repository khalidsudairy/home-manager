import { Platform, type TextStyle } from 'react-native';

import type { Lang } from '@/i18n';

export type Weight = 400 | 500 | 600 | 700 | 800;

const LATIN: Record<Weight, string> = {
  400: 'Figtree_400Regular',
  500: 'Figtree_500Medium',
  600: 'Figtree_600SemiBold',
  700: 'Figtree_700Bold',
  800: 'Figtree_800ExtraBold',
};

const ARABIC: Record<Weight, string> = {
  400: 'IBMPlexSansArabic_400Regular',
  500: 'IBMPlexSansArabic_500Medium',
  600: 'IBMPlexSansArabic_600SemiBold',
  700: 'IBMPlexSansArabic_700Bold',
  800: 'IBMPlexSansArabic_700Bold',
};

// On the web one stack covers both scripts: the browser picks Figtree for Latin and Plex Arabic for Arabic.
const WEB_STACK = '"Figtree", "IBM Plex Sans Arabic", system-ui, -apple-system, "Segoe UI", Roboto, sans-serif';

export function fontFor(weight: Weight, lang: Lang): TextStyle {
  if (Platform.OS === 'web') {
    return { fontFamily: WEB_STACK, fontWeight: String(weight) as TextStyle['fontWeight'] };
  }
  return { fontFamily: lang === 'ar' ? ARABIC[weight] : LATIN[weight] };
}
