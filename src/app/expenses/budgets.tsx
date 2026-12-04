import { useRouter } from 'expo-router';
import { useState } from 'react';

import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { AppText, PrimaryButton, TextField } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';

export default function BudgetsScreen() {
  const { t } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const categories = useStore((s) => s.categories);
  const budgets = useStore((s) => s.budgets);
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const [values, setValues] = useState<Record<string, string>>(() =>
    Object.fromEntries(categories.map((c) => [c.id, String(budgets.find((b) => b.categoryId === c.id)?.monthlyLimit ?? '')])),
  );

  const save = () => {
    for (const c of categories) {
      const limit = parseAmount(values[c.id] ?? '');
      const existing = budgets.find((b) => b.categoryId === c.id);
      if (limit > 0) put('budgets', { id: existing?.id ?? newId('bud'), categoryId: c.id, monthlyLimit: limit }, labels.category(c.id));
      else if (existing) remove('budgets', existing.id, labels.category(c.id));
    }
    router.back();
  };

  return (
    <Sheet title={t('budgetsTitle')} footer={<PrimaryButton label={t('saveBudgets')} onPress={save} />}>
      <AppText variant="sub" color="muted">
        {t('budgetHint')}
      </AppText>
      {categories.map((c) => (
        <TextField
          key={c.id}
          nativeID={`budget-${c.id}`}
          label={labels.category(c.id)}
          value={values[c.id] ?? ''}
          onChangeText={(v) => setValues((cur) => ({ ...cur, [c.id]: v }))}
          keyboardType="numeric"
          suffix={t('sar')}
        />
      ))}
    </Sheet>
  );
}
