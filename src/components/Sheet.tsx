// Layout for forms opened over a screen: close button, title, scrolling body, pinned action bar.
import { useRouter } from 'expo-router';
import type { ReactNode } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, View } from 'react-native';
import { useInsets as useSafeAreaInsets } from '@/lib/insets';

import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { SCREEN_PADDING } from '@/theme/tokens';
import { AppText, Divider, MAX_CONTENT_WIDTH, RoundButton } from './ui';

export function Sheet({ title, children, footer }: { title: string; children: ReactNode; footer?: ReactNode }) {
  const { colors } = useTheme();
  const { t } = useI18n();
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const close = () => (router.canGoBack() ? router.back() : router.replace('/'));
  return (
    <KeyboardAvoidingView style={{ flex: 1, backgroundColor: colors.bg }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <View style={{ paddingTop: Platform.OS === 'web' ? insets.top + 8 : 12 }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', paddingHorizontal: 16, paddingBottom: 12, width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' }}>
          <RoundButton icon="x" label={t('close')} onPress={close} variant="outline" size={34} />
          <AppText variant="h3" align="center" numberOfLines={1} style={{ flex: 1, marginHorizontal: 8 }}>
            {title}
          </AppText>
          <View style={{ width: 34 }} />
        </View>
        <Divider />
      </View>
      <ScrollView style={{ flex: 1 }} keyboardShouldPersistTaps="handled" contentContainerStyle={{ paddingVertical: 20 }}>
        <View style={{ paddingHorizontal: SCREEN_PADDING, gap: 20, width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' }}>{children}</View>
      </ScrollView>
      {footer ? (
        <View style={{ borderTopWidth: 1, borderTopColor: colors.line, backgroundColor: colors.bg, paddingBottom: Math.max(insets.bottom, 12) + 4 }}>
          <View style={{ paddingHorizontal: SCREEN_PADDING, paddingTop: 12, width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center', gap: 10 }}>{footer}</View>
        </View>
      ) : null}
    </KeyboardAvoidingView>
  );
}
