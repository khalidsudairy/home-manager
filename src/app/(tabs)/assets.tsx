import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { Card, PhotoBadge, PhotoTile } from '@/components/more-ui';
import { PropertyButton } from '@/components/PropertySwitcher';
import { assetDateText, toneForDays } from '@/components/status';
import { AppText, EmptyState, IconTile, Pad, PrimaryButton, Row, RoundButton, Screen, Tap, UnderlineTabs } from '@/components/ui';
import { atProperty, useStore } from '@/data/store';
import { ASSET_TYPES, type AssetType } from '@/data/types';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';
import { assetDates } from '@/lib/assets';
import { Icon } from '@/components/Icon';
import { ASSET_ICON } from '@/components/assetIcons';
import { AssetCover } from '@/components/StoredImage';
import { useTheme } from '@/theme/ThemeProvider';

type Filter = 'all' | AssetType | 'wishlist';

export default function AssetsScreen() {
  const i18n = useI18n();
  const { t, plural } = i18n;
  const { colors } = useTheme();
  const router = useRouter();
  const assets = useStore((s) => s.assets);
  const reports = useStore((s) => s.reports);
  const active = useStore((s) => s.activeProperty);
  const [filter, setFilter] = useState<Filter>('all');
  const today = todayISO();

  const scoped = assets.filter((a) => atProperty(a, active));
  const owned = scoped.filter((a) => a.status !== 'wishlist');
  const shown = filter === 'wishlist' ? scoped.filter((a) => a.status === 'wishlist') : filter === 'all' ? owned : owned.filter((a) => a.type === filter);
  const types = ASSET_TYPES.filter((type) => owned.some((a) => a.type === type));
  const newReports = reports.filter((r) => r.status === 'new' && atProperty(r, active));

  return (
    <Screen>
      <Pad style={{ paddingTop: 8, paddingBottom: 10 }}>
        <Row style={{ justifyContent: 'space-between' }}>
          <AppText variant="title">{t('tabAssets')}</AppText>
          <Row gap={8}>
            <PropertyButton />
            <RoundButton icon="plus" label={t('addAsset')} variant="outline" onPress={() => router.push('/assets/new')} />
          </Row>
        </Row>
      </Pad>
      <View style={{ marginTop: 4 }}>
        <UnderlineTabs<Filter>
          value={filter}
          onChange={setFilter}
          items={[
            { value: 'all', label: t('all'), icon: 'grid' },
            ...types.map((type) => ({ value: type as Filter, label: t(`type_${type}`), icon: ASSET_ICON[type] })),
            ...(scoped.some((a) => a.status === 'wishlist') ? [{ value: 'wishlist' as Filter, label: t('wishlist'), icon: 'star' }] : []),
          ]}
        />
      </View>
      <Pad style={{ paddingTop: 16, gap: 16 }}>
        {newReports.length > 0 ? (
          <Card soft onPress={() => router.push('/maintenance?tab=reports')}>
            <Row gap={12}>
              <IconTile icon="alert" tone="warning" />
              <View style={{ flex: 1 }}>
                <AppText variant="bodyStrong">{plural('reportsWaiting', newReports.length)}</AppText>
                <AppText variant="sub" color="muted" numberOfLines={1}>
                  {newReports[0].description}
                </AppText>
              </View>
              <Icon name="chevronRight" size={18} color={colors.muted} />
            </Row>
          </Card>
        ) : null}
        {shown.length === 0 ? (
          <EmptyState icon="box" title={t('noAssets')} body="" action={<PrimaryButton label={t('addAsset')} icon="plus" onPress={() => router.push('/assets/new')} style={{ marginTop: 8 }} />} />
        ) : (
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 14 }}>
            {shown.map((a) => {
              const next = assetDates(a, today)[0];
              const badge =
                a.status === 'needsRepair' || a.status === 'broken'
                  ? { label: t(`astatus_${a.status}`), tone: 'danger' as const }
                  : next && next.days <= 60
                    ? { label: t(`date_${next.kind}`), tone: toneForDays(next.days) === 'success' ? ('neutral' as const) : toneForDays(next.days) }
                    : a.status === 'wishlist'
                      ? { label: t('astatus_wishlist'), tone: 'neutral' as const }
                      : null;
              return (
                <Tap key={a.id} onPress={() => router.push(`/assets/${a.id}`)} style={{ width: '47%', flexGrow: 1, maxWidth: 300 }} accessibilityLabel={a.name}>
                  <AssetCover asset={a} height={130}>
                    {badge ? <PhotoBadge label={badge.label} tone={badge.tone === 'accent' ? 'neutral' : badge.tone} /> : null}
                  </AssetCover>
                  <View style={{ paddingTop: 8, gap: 1 }}>
                    <AppText variant="bodyStrong" numberOfLines={1}>
                      {a.name}
                    </AppText>
                    <AppText variant="sub" color="muted" numberOfLines={1}>
                      {[a.brand, a.model].filter(Boolean).join(' ') || t(`type_${a.type}`)}
                    </AppText>
                    {next && next.days <= 60 && a.status !== 'wishlist' ? (
                      <AppText variant="caption" color={next.days <= 30 ? 'danger' : 'warning'} numberOfLines={1}>
                        {`${t(`date_${next.kind}`)} · ${assetDateText(i18n, next.kind, next.days, next.date)}`}
                      </AppText>
                    ) : a.location ? (
                      <AppText variant="caption" color="muted" weight={400} numberOfLines={1}>
                        {a.location}
                      </AppText>
                    ) : null}
                  </View>
                </Tap>
              );
            })}
          </View>
        )}
      </Pad>
    </Screen>
  );
}
