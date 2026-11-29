import { Platform, View } from 'react-native';

import { Icon } from '@/components/Icon';
import { Sheet } from '@/components/Sheet';
import { AppText, ListRow, Note } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n, type Lang } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';

const OPTIONS: { value: Lang; label: string }[] = [
  { value: 'en', label: 'English' },
  { value: 'ar', label: 'العربية' },
];

export default function LanguageScreen() {
  const { t, lang } = useI18n();
  const { colors } = useTheme();
  const setLang = useStore((s) => s.setLang);
  return (
    <Sheet title={t('language')}>
      <AppText variant="sub" color="muted">
        {t('languageSub')}
      </AppText>
      <View>
        {OPTIONS.map((o, i) => (
          <ListRow
            key={o.value}
            divider={i > 0}
            title={o.label}
            onPress={() => setLang(o.value)}
            right={
              <View style={{ width: 24, height: 24, borderRadius: 12, borderWidth: 2, borderColor: lang === o.value ? colors.ink : colors.lineStrong, alignItems: 'center', justifyContent: 'center' }}>
                {lang === o.value ? <Icon name="check" size={14} color={colors.ink} strokeWidth={3} /> : null}
              </View>
            }
          />
        ))}
      </View>
      {Platform.OS !== 'web' ? <Note>{t('restartNote')}</Note> : null}
    </Sheet>
  );
}
