import { AppText, Badge, EmptyState, Pad, Screen } from '@/components/ui';
import { useI18n } from '@/i18n';

export default function AssetsScreen() {
  const { t } = useI18n();
  return (
    <Screen>
      <Pad style={{ paddingTop: 8 }}>
        <AppText variant="title">{t('tabAssets')}</AppText>
      </Pad>
      <EmptyState icon="box" title={t('comingNext')} body={t('assetsBody')} action={<Badge label={t('comingNext')} tone="accent" />} />
    </Screen>
  );
}
