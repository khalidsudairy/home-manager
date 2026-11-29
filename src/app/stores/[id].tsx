// A store's page: what was spent there (total, this month, per visit, the last 6 months),
// its VAT number and other spellings, and recent expenses. Edit opens /stores/edit/[id].
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { View } from 'react-native';

import { ExpenseRow } from '@/components/ExpenseRow';
import { Bars, ColorTile, KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { AppText, PrimaryButton, SectionHeader, StatStrip } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { atProperty, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { currentMonthKey } from '@/lib/dates';
import { counted, inMonth, monthlyTotals, round2, total } from '@/lib/expenses';

export default function StorePage() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, money, month: monthName, dayMonth } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const store = useStore((s) => s.stores.find((x) => x.id === id));
  const allExpenses = useStore((s) => s.expenses);
  const active = useStore((s) => s.activeProperty);
  if (id === 'new') return <Redirect href="/stores/edit/new" />;
  if (!store) return <Redirect href="/expenses" />;

  const month = currentMonthKey();
  const expenses = counted(allExpenses)
    .filter((e) => e.storeId === store.id && atProperty(e, active))
    .sort((a, b) => b.date.localeCompare(a.date));
  const spent = total(expenses);
  const perVisit = expenses.length ? round2(spent / expenses.length) : 0;
  const trend = monthlyTotals(expenses, month, 6);
  const category = store.defaultCategoryId ? labels.category(store.defaultCategoryId) : undefined;

  return (
    <Sheet title={store.name} footer={<PrimaryButton label={t('editStore')} icon="edit" onPress={() => router.push(`/stores/edit/${store.id}`)} />}>
      <View style={{ alignItems: 'center', gap: 8 }}>
        <ColorTile icon={store.icon} color={store.color} size={72} />
        <AppText variant="h2" align="center">
          {store.name}
        </AppText>
        {category ? (
          <AppText variant="sub" color="muted" align="center">
            {category}
          </AppText>
        ) : null}
        {expenses.length ? (
          <AppText variant="sub" color="muted" align="center">
            {t('storeStats', { amount: money(spent), count: expenses.length })}
          </AppText>
        ) : null}
      </View>

      <StatStrip
        items={[
          { label: t('totalSpent'), value: money(spent) },
          { label: t('thisMonth'), value: money(total(inMonth(expenses, month))) },
          { label: t('averagePerVisit'), value: money(perVisit) },
        ]}
      />

      {expenses.length ? (
        <View>
          <SectionHeader title={t('last6Months')} />
          <Bars data={trend.map((x) => ({ label: monthName(x.month, 'short', false), value: x.amount }))} highlight={trend.length - 1} />
        </View>
      ) : null}

      {store.vatNumber || store.aliases?.length ? (
        <View>
          <SectionHeader title={t('details')} />
          {store.vatNumber ? <KeyValue label={t('vatNumber')} value={store.vatNumber} /> : null}
          {store.aliases?.length ? <KeyValue label={t('otherNames')} value={store.aliases.join(', ')} /> : null}
        </View>
      ) : null}

      <View>
        <SectionHeader title={t('recent')} />
        {expenses.length === 0 ? (
          <AppText variant="sub" color="muted">
            {t('noStoreExpenses')}
          </AppText>
        ) : (
          expenses.slice(0, 20).map((e, i) => <ExpenseRow key={e.id} e={e} divider={i > 0} dateLabel={dayMonth(e.date)} onPress={() => router.push(`/expenses/${e.id}`)} />)
        )}
      </View>
    </Sheet>
  );
}
