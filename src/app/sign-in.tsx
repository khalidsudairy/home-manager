import { LinearGradient } from 'expo-linear-gradient';
import { useState } from 'react';
import { ScrollView, View } from 'react-native';
import { useInsets as useSafeAreaInsets } from '@/lib/insets';

import { Icon } from '@/components/Icon';
import { AppText, Divider, Note, PrimaryButton, Row, Tap, TextField, TextLink } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';

export default function SignInScreen() {
  const { t, lang } = useI18n();
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const signIn = useStore((s) => s.signInLocal);
  const setLang = useStore((s) => s.setLang);
  const [email, setEmail] = useState('you@example.com');
  const [password, setPassword] = useState('preview');
  const [error, setError] = useState<string>();
  const [note, setNote] = useState<'forgot' | 'staff' | null>(null);

  const submit = () => {
    if (!email.trim() || !password) return setError(t('signInError'));
    signIn(email);
  };

  return (
    <View style={{ flex: 1, backgroundColor: colors.bg }}>
      <ScrollView contentContainerStyle={{ paddingTop: insets.top + 12, paddingBottom: 40, paddingHorizontal: 24 }} keyboardShouldPersistTaps="handled">
        <View style={{ width: '100%', maxWidth: 420, alignSelf: 'center', gap: 20 }}>
          <Row style={{ justifyContent: 'flex-end' }}>
            <Tap onPress={() => setLang(lang === 'en' ? 'ar' : 'en')} accessibilityLabel={t('language')}>
              <Row gap={6} style={{ borderWidth: 1, borderColor: colors.lineStrong, borderRadius: 999, paddingHorizontal: 12, paddingVertical: 6 }}>
                <Icon name="globe" size={16} color={colors.ink} />
                <AppText variant="subStrong">{lang === 'en' ? 'العربية' : 'English'}</AppText>
              </Row>
            </Tap>
          </Row>

          <View style={{ alignItems: 'center', gap: 14, marginTop: 24 }}>
            <LinearGradient colors={[colors.accent, colors.accentEnd]} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={{ width: 64, height: 64, borderRadius: 18, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="home" size={34} color={colors.onAccent} strokeWidth={2} />
            </LinearGradient>
            <AppText variant="caption" color="muted" style={{ letterSpacing: 1 }}>
              {t('appName').toUpperCase()}
            </AppText>
            <AppText variant="display" align="center">
              {t('signInTitle')}
            </AppText>
            <AppText variant="body" color="muted" align="center">
              {t('signInSubtitle')}
            </AppText>
          </View>

          <Note>{t('previewNote')}</Note>

          <TextField nativeID="signin-email" label={t('email')} value={email} onChangeText={setEmail} keyboardType="email-address" autoCapitalize="none" />
          <TextField nativeID="signin-password" label={t('password')} value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none" error={error} />
          <PrimaryButton label={t('signIn')} onPress={submit} />

          <View style={{ alignItems: 'center', gap: 8 }}>
            <TextLink label={t('forgotPassword')} onPress={() => setNote(note === 'forgot' ? null : 'forgot')} />
            {note === 'forgot' ? (
              <AppText variant="sub" color="muted" align="center">
                {t('forgotPasswordNote')}
              </AppText>
            ) : null}
          </View>

          <Divider />

          <View style={{ alignItems: 'center', gap: 8 }}>
            <TextLink label={t('staffSignInLink')} onPress={() => setNote(note === 'staff' ? null : 'staff')} />
            {note === 'staff' ? (
              <AppText variant="sub" color="muted" align="center">
                {t('staffSignInNote')}
              </AppText>
            ) : null}
          </View>
        </View>
      </ScrollView>
    </View>
  );
}
