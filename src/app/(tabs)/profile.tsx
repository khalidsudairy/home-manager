import { useRouter } from 'expo-router';
import { View } from 'react-native';

import { KIND_ICON } from '@/components/PropertySwitcher';
import { AppText, Avatar, Badge, IconTile, ListRow, Pad, Screen, SectionHeader } from '@/components/ui';
import { propertyLabel, useHouseholdName } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';

export default function ProfileScreen() {
  const { t, plural, lang } = useI18n();
  const { colors, accentKey } = useTheme();
  const router = useRouter();
  const email = useStore((s) => s.session.email ?? '');
  const householdName = useHouseholdName();
  const properties = useStore((s) => s.properties);
  const staff = useStore((s) => s.staff);
  const mode = useStore((s) => s.settings.mode);
  const signOut = useStore((s) => s.signOut);
  const go = (path: string) => router.push(path as never);

  return (
    <Screen>
      <Pad style={{ paddingTop: 8 }}>
        <AppText variant="title">{t('profileTitle')}</AppText>
        <View style={{ marginTop: 16, borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, paddingHorizontal: 16, paddingVertical: 4 }}>
          <ListRow
            left={<Avatar name={email.split('@')[0] || 'Me'} hue={5} size={52} />}
            title={email}
            subtitle={`${t('household')}: ${householdName}`}
            right={<Badge label={t('admin')} tone="accent" />}
          />
        </View>

        <SectionHeader title={t('propertiesTitle')} />
        {properties.map((p, i) => (
          <ListRow
            key={p.id}
            divider={i > 0}
            left={<IconTile icon={KIND_ICON[p.kind]} />}
            title={propertyLabel(p, t)}
            subtitle={`${t(`kind_${p.kind}`)} · ${plural('staffAtProperty', staff.filter((s) => s.status === 'active' && s.propertyIds.includes(p.id)).length)}`}
          />
        ))}
        <ListRow divider left={<IconTile icon="plus" />} title={t('addProperty')} chevron onPress={() => go('/settings/property')} />

        <SectionHeader title={t('appearance')} />
        <ListRow
          left={<IconTile icon="palette" />}
          title={t('appearance')}
          subtitle={`${t(`accent_${accentKey}`)} · ${t(`mode_${mode}`)}`}
          chevron
          onPress={() => go('/settings/appearance')}
        />
        <ListRow divider left={<IconTile icon="globe" />} title={t('language')} subtitle={lang === 'ar' ? 'العربية' : 'English'} chevron onPress={() => go('/settings/language')} />

        <SectionHeader title={t('sampleData')} />
        <ListRow left={<IconTile icon="refresh" />} title={t('resetSample')} subtitle={t('resetSampleBody')} chevron onPress={() => go('/settings/reset')} />
        <ListRow divider left={<IconTile icon="logout" />} title={t('signOut')} onPress={signOut} />

        <AppText variant="caption" color="muted" align="center" weight={400} style={{ marginTop: 24 }}>
          {`${t('appName')} 0.1 · ${t('sampleData')}`}
        </AppText>
      </Pad>
    </Screen>
  );
}
