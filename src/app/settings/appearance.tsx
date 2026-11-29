import { LinearGradient } from 'expo-linear-gradient';
import { View } from 'react-native';

import { Icon } from '@/components/Icon';
import { Sheet } from '@/components/Sheet';
import { AppText, PrimaryButton, Row, Tap } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { ACCENTS, ACCENT_ORDER, RADIUS, type ModePreference } from '@/theme/tokens';

const MODES: ModePreference[] = ['system', 'light', 'dark'];

function MiniPreview({ mode }: { mode: ModePreference }) {
  const { colors } = useTheme();
  const light = { bg: '#FFFFFF', a: '#CFCFCF', b: '#E4E4E4' };
  const dark = { bg: '#161616', a: '#4A4A4A', b: '#333333' };
  const bars = (p: typeof light) => (
    <>
      <View style={{ height: 5, width: '60%', backgroundColor: p.a, borderRadius: 3 }} />
      <View style={{ height: 5, width: '40%', backgroundColor: p.b, borderRadius: 3, marginTop: 5 }} />
    </>
  );
  return (
    <View style={{ height: 58, borderRadius: 8, overflow: 'hidden', borderWidth: 1, borderColor: colors.line, flexDirection: 'row' }}>
      {mode === 'system' ? (
        <>
          <View style={{ flex: 1, backgroundColor: light.bg, padding: 8 }}>{bars(light)}</View>
          <View style={{ flex: 1, backgroundColor: dark.bg, padding: 8 }}>{bars(dark)}</View>
        </>
      ) : (
        <View style={{ flex: 1, backgroundColor: mode === 'dark' ? dark.bg : light.bg, padding: 8 }}>{bars(mode === 'dark' ? dark : light)}</View>
      )}
      <LinearGradient colors={[colors.accent, colors.accentEnd]} start={{ x: 0, y: 0 }} end={{ x: 1, y: 0 }} style={{ position: 'absolute', start: 8, bottom: 8, width: 20, height: 8, borderRadius: 4 }} />
    </View>
  );
}

export default function AppearanceScreen() {
  const { t } = useI18n();
  const { colors, scheme } = useTheme();
  const mode = useStore((s) => s.settings.mode);
  const accent = useStore((s) => s.settings.accent);
  const setMode = useStore((s) => s.setMode);
  const setAccent = useStore((s) => s.setAccent);

  return (
    <Sheet title={t('appearance')}>
      <AppText variant="sub" color="muted">
        {t('appearanceSub')}
      </AppText>

      <View style={{ gap: 10 }}>
        <AppText variant="bodyStrong">{t('mode')}</AppText>
        <Row gap={8} align="stretch">
          {MODES.map((m) => {
            const on = m === mode;
            return (
              <Tap key={m} onPress={() => setMode(m)} style={{ flex: 1 }} accessibilityLabel={t(`mode_${m}`)}>
                <View style={{ borderRadius: RADIUS.card, borderWidth: on ? 2 : 1, borderColor: on ? colors.ink : colors.lineStrong, padding: on ? 7 : 8, gap: 8 }}>
                  <MiniPreview mode={m} />
                  <AppText variant="subStrong" align="center">
                    {t(`mode_${m}`)}
                  </AppText>
                </View>
              </Tap>
            );
          })}
        </Row>
      </View>

      <View style={{ gap: 12 }}>
        <AppText variant="bodyStrong">{t('accentColor')}</AppText>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', rowGap: 14 }}>
          {ACCENT_ORDER.map((key) => {
            const v = ACCENTS[key][scheme];
            const on = key === accent;
            return (
              <Tap key={key} onPress={() => setAccent(key)} style={{ width: '25%', alignItems: 'center', gap: 6 }} accessibilityLabel={t(`accent_${key}`)}>
                <View style={{ padding: 3, borderRadius: 30, borderWidth: 2, borderColor: on ? colors.ink : 'transparent' }}>
                  <LinearGradient colors={[v.accent, v.accentEnd]} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={{ width: 42, height: 42, borderRadius: 21, alignItems: 'center', justifyContent: 'center' }}>
                    {on ? <Icon name="check" size={18} color={v.onAccent} strokeWidth={2.6} /> : null}
                  </LinearGradient>
                </View>
                <AppText variant="caption" style={{ color: on ? colors.ink : colors.muted }}>
                  {t(`accent_${key}`)}
                </AppText>
              </Tap>
            );
          })}
        </View>
      </View>

      <View style={{ borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, padding: 14, gap: 12 }}>
        <AppText variant="caption" color="muted">
          {t('previewTitle')}
        </AppText>
        <Row style={{ justifyContent: 'space-between' }}>
          <View>
            <AppText variant="bodyStrong">{t('previewReminders')}</AppText>
            <AppText variant="sub" color="muted">
              {t('previewRemindersSub')}
            </AppText>
          </View>
          <View style={{ width: 44, height: 26, borderRadius: 13, backgroundColor: colors.accent, justifyContent: 'center', alignItems: 'flex-end', paddingHorizontal: 3 }}>
            <View style={{ width: 20, height: 20, borderRadius: 10, backgroundColor: '#FFFFFF' }} />
          </View>
        </Row>
        <PrimaryButton label={t('markPaid')} onPress={() => undefined} />
      </View>

      <AppText variant="caption" color="muted" weight={400}>
        {t('savedToAccount')}
      </AppText>
    </Sheet>
  );
}
