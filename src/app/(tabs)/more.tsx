import { useRouter } from 'expo-router';
import { View } from 'react-native';

import { KIND_ICON } from '@/components/PropertySwitcher';
import { AppText, Avatar, Badge, IconTile, ListRow, Pad, Screen, SectionHeader } from '@/components/ui';
import { propertyLabel, useHouseholdName, useRole } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { signOutEverywhere } from '@/sync/auth';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';

export default function MoreScreen() {
  const { t, plural, lang } = useI18n();
  const { colors, accentKey } = useTheme();
  const router = useRouter();
  const { isAdmin, me } = useRole();
  const session = useStore((s) => s.session);
  const householdName = useHouseholdName();
  const properties = useStore((s) => s.properties);
  const staff = useStore((s) => s.staff);
  const mode = useStore((s) => s.settings.mode);
  const previewAsStaff = useStore((s) => s.previewAsStaff);
  const pending = useStore((s) => Object.values(s.dirty).reduce((n, ops) => n + Object.keys(ops ?? {}).length, 0));
  const go = (path: string) => router.push(path as never);
  const displayName = isAdmin ? session.name || session.email || t('you') : me?.name ?? '';

  return (
    <Screen>
      <Pad style={{ paddingTop: 8 }}>
        <AppText variant="title">{t('tabMore')}</AppText>
        <View style={{ marginTop: 16, borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, paddingHorizontal: 16, paddingVertical: 4 }}>
          <ListRow
            left={<Avatar name={displayName || 'Me'} hue={isAdmin ? 5 : me?.hue ?? 0} size={52} />}
            title={displayName}
            subtitle={`${t('household')}: ${householdName}`}
            right={<Badge label={isAdmin ? t('admin') : t(`role_${me?.role ?? 'other'}`)} tone="accent" />}
          />
        </View>

        {isAdmin ? (
          <>
            <SectionHeader title={t('sectionManage')} />
            <ListRow left={<IconTile icon="wrench" />} title={t('maintenance')} chevron onPress={() => go('/maintenance')} />
            <ListRow divider left={<IconTile icon="phone" />} title={t('providers')} chevron onPress={() => go('/providers')} />
            <ListRow divider left={<IconTile icon="hammer" />} title={t('projects')} chevron onPress={() => go('/projects')} />
            <ListRow divider left={<IconTile icon="cart" />} title={t('shoppingAndStock')} chevron onPress={() => router.navigate('/shopping')} />
            <ListRow divider left={<IconTile icon="calendar" />} title={t('staffCalendar')} chevron onPress={() => go('/staff/calendar')} />
            <ListRow divider left={<IconTile icon="clipboard" />} title={t('staffTasks')} chevron onPress={() => go('/staff/tasks')} />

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
          </>
        ) : null}

        <SectionHeader title={t('sectionAccount')} />
        <ListRow left={<IconTile icon="palette" />} title={t('appearance')} subtitle={`${t(`accent_${accentKey}`)} · ${t(`mode_${mode}`)}`} chevron onPress={() => go('/settings/appearance')} />
        <ListRow divider left={<IconTile icon="globe" />} title={t('language')} subtitle={lang === 'ar' ? 'العربية' : 'English'} chevron onPress={() => go('/settings/language')} />
        {isAdmin ? (
          <>
            <ListRow
              divider
              left={<IconTile icon={session.mode === 'cloud' ? 'cloud' : 'cloudOff'} />}
              title={t('account')}
              subtitle={session.mode === 'cloud' ? (pending > 0 ? plural('pendingChanges', pending) : t('cloudModeTitle')) : t('localModeTitle')}
              chevron
              onPress={() => go('/settings/account')}
            />
            <ListRow divider left={<IconTile icon="history" />} title={t('activityLog')} chevron onPress={() => go('/settings/activity')} />
            {session.mode === 'local' ? (
              <ListRow divider left={<IconTile icon="eye" />} title={t('previewAsStaff')} subtitle={t('previewAsStaffSub')} chevron onPress={() => go('/settings/preview')} />
            ) : null}
          </>
        ) : session.mode === 'local' ? (
          <ListRow divider left={<IconTile icon="swap" />} title={t('exitStaffPreview')} onPress={() => previewAsStaff(null)} />
        ) : null}

        {isAdmin && session.mode === 'local' ? (
          <>
            <SectionHeader title={t('sampleData')} />
            <ListRow left={<IconTile icon="refresh" />} title={t('resetSample')} subtitle={t('resetSampleBody')} chevron onPress={() => go('/settings/reset')} />
          </>
        ) : null}
        <ListRow divider left={<IconTile icon="logout" />} title={t('signOut')} onPress={() => signOutEverywhere()} />

        <AppText variant="caption" color="muted" align="center" weight={400} style={{ marginTop: 24 }}>
          {`${t('appName')} 0.2 · ${session.mode === 'cloud' ? t('cloudModeTitle') : t('sampleData')}`}
        </AppText>
      </Pad>
    </Screen>
  );
}
