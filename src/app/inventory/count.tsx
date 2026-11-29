// Quick stock count: − / + for each tracked item at a property. Opened from a stock-check task or the list.
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';

import { Stepper } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { AppText, Badge, ListRow, PrimaryButton } from '@/components/ui';
import { useMyName, useRole } from '@/data/hooks';
import { recordStockCheck, setStockQuantity } from '@/data/inventory';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';

export default function StockCount() {
  const params = useLocalSearchParams<{ propertyId?: string; taskId?: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const myName = useMyName();
  const { staffId } = useRole();
  const properties = useStore((s) => s.properties);
  const propertyId = params.propertyId || properties[0]?.id || '';
  const items = useStore((s) => s.inventory).filter((i) => i.propertyId === propertyId).sort((a, b) => a.name.localeCompare(b.name));
  const put = useStore((s) => s.put);
  const completions = useStore((s) => s.taskCompletions);
  const [counts, setCounts] = useState<Record<string, number>>(() => Object.fromEntries(items.map((i) => [i.id, i.quantity])));

  const finish = () => {
    for (const item of items) {
      const q = counts[item.id] ?? item.quantity;
      if (q !== item.quantity || q <= item.lowAt) setStockQuantity(item, q, myName);
    }
    recordStockCheck(propertyId, myName, staffId);
    if (params.taskId && !completions.some((c) => c.taskId === params.taskId && c.date === todayISO())) {
      put('taskCompletions', { id: newId('tc'), taskId: params.taskId, date: todayISO(), doneBy: myName }, t('countTitle'));
    }
    router.back();
  };

  return (
    <Sheet title={t('countTitle')} footer={<PrimaryButton label={t('finishCount')} icon="check" onPress={finish} />}>
      <AppText variant="sub" color="muted">
        {t('countHint')}
      </AppText>
      {items.map((item, i) => {
        const q = counts[item.id] ?? item.quantity;
        return (
          <ListRow
            key={item.id}
            divider={i > 0}
            title={item.name}
            subtitle={[item.unit, `${t('lowAt')} ${item.lowAt}`].filter(Boolean).join(' · ')}
            below={q <= item.lowAt ? <Badge label={t('lowStock')} tone="warning" /> : undefined}
            right={<Stepper value={q} onChange={(v) => setCounts((c) => ({ ...c, [item.id]: v }))} />}
          />
        );
      })}
    </Sheet>
  );
}
