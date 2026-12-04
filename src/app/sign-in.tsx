// Sign in. With the server connected: Admin email/password, Staff username/PIN, create account,
// then create or join a household. Without it (or by choice): try the app with sample data.
import { LinearGradient } from 'expo-linear-gradient';
import { useState } from 'react';
import { ScrollView, View } from 'react-native';

import { Icon } from '@/components/Icon';
import { AppText, ChoiceChips, Divider, Note, PrimaryButton, Row, SecondaryButton, Tap, TextField, TextLink } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useInsets as useSafeAreaInsets } from '@/lib/insets';
import { acceptInvite, createHousehold, signIn, signUp } from '@/sync/auth';
import { isServerConfigured } from '@/sync/config';
import { useTheme } from '@/theme/ThemeProvider';

type Step = 'signin' | 'signup' | 'household';

export default function SignInScreen() {
  const { t, lang } = useI18n();
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const signInLocal = useStore((s) => s.signInLocal);
  const setLang = useStore((s) => s.setLang);
  const server = isServerConfigured();
  const [step, setStep] = useState<Step>('signin');
  const [who, setWho] = useState<'admin' | 'staff'>('admin');
  const [email, setEmail] = useState(server ? '' : 'you@example.com');
  const [password, setPassword] = useState(server ? '' : 'preview');
  const [name, setName] = useState('');
  const [householdName, setHouseholdName] = useState('');
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();
  const [info, setInfo] = useState<string>();
  const [note, setNote] = useState<'forgot' | 'staff' | null>(null);

  const handle = async (fn: () => Promise<{ ok: boolean; error?: string; needsHousehold?: boolean; needsConfirmation?: boolean }>) => {
    setBusy(true);
    setError(undefined);
    setInfo(undefined);
    const res = await fn();
    setBusy(false);
    if (res.ok) return;
    if (res.needsHousehold) return setStep('household');
    if (res.needsConfirmation) {
      setStep('signin');
      return setInfo(t('checkEmail'));
    }
    setError(t('authError', { message: res.error ?? '' }));
  };

  const submitLocal = () => {
    if (!email.trim() || !password) return setError(t('signInError'));
    signInLocal(email);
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

          <View style={{ alignItems: 'center', gap: 14, marginTop: 12 }}>
            <LinearGradient colors={[colors.accent, colors.accentEnd]} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={{ width: 64, height: 64, borderRadius: 18, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="home" size={34} color={colors.onAccent} strokeWidth={2} />
            </LinearGradient>
            <AppText variant="caption" color="muted" style={{ letterSpacing: 1 }}>
              {t('appName').toUpperCase()}
            </AppText>
            <AppText variant="display" align="center">
              {step === 'household' ? t('setupHousehold') : step === 'signup' ? t('createAccount') : t('signInTitle')}
            </AppText>
            <AppText variant="body" color="muted" align="center">
              {step === 'household' ? t('setupHouseholdBody') : t('signInSubtitle')}
            </AppText>
          </View>

          {info ? <Note>{info}</Note> : null}
          {error ? <Note tone="warning">{error}</Note> : null}

          {!server ? (
            <>
              <Note>{t('previewNote')}</Note>
              <TextField nativeID="signin-email" label={t('email')} value={email} onChangeText={setEmail} keyboardType="email-address" autoCapitalize="none" />
              <TextField nativeID="signin-password" label={t('password')} value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none" />
              <PrimaryButton label={t('signIn')} onPress={submitLocal} />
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
            </>
          ) : step === 'signin' ? (
            <>
              <ChoiceChips options={[{ value: 'admin' as const, label: t('adminSignIn') }, { value: 'staff' as const, label: t('staffSignIn') }]} value={who} onChange={setWho} />
              {who === 'admin' ? (
                <TextField nativeID="signin-email" label={t('email')} value={email} onChangeText={setEmail} keyboardType="email-address" autoCapitalize="none" />
              ) : (
                <TextField nativeID="signin-username" label={t('username')} value={email} onChangeText={(v) => setEmail(v.toLowerCase())} autoCapitalize="none" />
              )}
              <TextField
                nativeID="signin-password"
                label={who === 'admin' ? t('password') : t('pinLabel')}
                value={password}
                onChangeText={setPassword}
                secureTextEntry
                autoCapitalize="none"
                keyboardType={who === 'staff' ? 'numeric' : 'default'}
              />
              <PrimaryButton label={t('signIn')} disabled={busy || !email || !password} onPress={() => handle(() => signIn(email, password, who === 'staff'))} />
              {who === 'admin' ? <SecondaryButton label={t('createAccount')} onPress={() => setStep('signup')} /> : null}
              <Divider />
              <View style={{ alignItems: 'center' }}>
                <TextLink label={t('useSampleData')} onPress={() => signInLocal('you@example.com')} />
              </View>
            </>
          ) : step === 'signup' ? (
            <>
              <TextField nativeID="signup-name" label={t('yourName')} value={name} onChangeText={setName} autoCapitalize="words" />
              <TextField nativeID="signup-email" label={t('email')} value={email} onChangeText={setEmail} keyboardType="email-address" autoCapitalize="none" />
              <TextField nativeID="signup-password" label={t('password')} value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none" />
              <PrimaryButton label={t('createAccount')} disabled={busy || !email || password.length < 8} onPress={() => handle(() => signUp(email, password, name))} />
              <View style={{ alignItems: 'center' }}>
                <TextLink label={t('haveAccount')} onPress={() => setStep('signin')} />
              </View>
            </>
          ) : (
            <>
              <TextField nativeID="hh-your-name" label={t('yourName')} value={name} onChangeText={setName} autoCapitalize="words" />
              <TextField nativeID="hh-name" label={t('householdNameLabel')} value={householdName} onChangeText={setHouseholdName} placeholder={t('ourHome')} />
              <PrimaryButton label={t('continueLabel')} disabled={busy} onPress={() => handle(() => createHousehold(householdName.trim(), name.trim()))} />
              <Divider />
              <TextField nativeID="hh-code" label={t('inviteCodeLabel')} value={code} onChangeText={setCode} autoCapitalize="none" />
              <SecondaryButton label={t('joinWithCode')} onPress={() => handle(() => acceptInvite(code, name.trim()))} />
            </>
          )}
        </View>
      </ScrollView>
    </View>
  );
}
