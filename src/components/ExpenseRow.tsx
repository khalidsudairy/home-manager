// One expense in a list: store tile (or category icon), date and category, amount and approval status.
import { View } from 'react-native';

import { useLabels } from '@/data/hooks';
import type { Expense } from '@/data/types';
import { useI18n } from '@/i18n';
import { ColorTile } from './more-ui';
import { AppText, Badge, IconTile, ListRow } from './ui';

export function ExpenseRow({ e, divider, onPress, dateLabel }: { e: Expense; divider?: boolean; onPress?: () => void; dateLabel: string }) {
  const { t, money } = useI18n();
  const labels = useLabels();
  const store = labels.store(e.storeId);
  return (
    <ListRow
      divider={divider}
      onPress={onPress}
      left={store ? <ColorTile icon={store.icon} color={store.color} /> : <IconTile icon={labels.categoryIcon(e.categoryId)} />}
      title={store?.name ?? e.note ?? labels.category(e.categoryId)}
      subtitle={[dateLabel, labels.category(e.categoryId), e.paidByName === 'You' ? null : e.paidByName].filter(Boolean).join(' · ')}
      right={
        <View style={{ alignItems: 'flex-end', gap: 4 }}>
          <AppText variant="bodyStrong" tabular>
            {money(e.amount)}
          </AppText>
          {e.status !== 'approved' ? <Badge label={t(`status_${e.status}`)} tone={e.status === 'pending' ? 'warning' : 'danger'} /> : null}
        </View>
      }
    />
  );
}
