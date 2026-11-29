import { Badge, EmptyState, Pad, Screen, AppText } from '@/components/ui';
import { useI18n } from '@/i18n';

export default function ExpensesScreen() {
  const { t } = useI18n();
  return (
    <Screen>
      <Pad style={{ paddingTop: 8 }}>
        <AppText variant="title">{t('tabExpenses')}</AppText>
      </Pad>
      <EmptyState icon="receipt" title={t('comingNext')} body={t('expensesBody')} action={<Badge label={t('comingNext')} tone="accent" />} />
    </Screen>
  );
}
