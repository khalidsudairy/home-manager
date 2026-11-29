// A staff member's cash float: balance, history, give cash, record returned cash.
import { Redirect, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Card } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { AppText, ChoiceChips, IconTile, ListRow, PrimaryButton, SectionHeader, TextField } from '@/components/ui';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';
import { cashBalance } from '@/lib/expenses';

export default function CashScreen() {
  const { staffId } = useLocalSearchParams<{ staffId: string }>();
  const { t, money, date } = useI18n();
  const staff = useStore((s) => s.staff.find((x) => x.id === staffId));
  const cash = useStore((s) => s.cash);
  const expenses = useStore((s) => s.expenses);
  const put = useStore((s) => s.put);
  const [kind, setKind] = useState<'topup' | 'return'>('topup');
  const [amount, setAmount] = useState('');
  const [day, setDay] = useState(todayISO());
  const [note, setNote] = useState('');
  const [error, setError] = useState<string>();
  if (!staff) return <Redirect href="/expenses" />;

  const items = cash.filter((c) => c.staffId === staff.id).sort((a, b) => b.date.localeCompare(a.date));
  const save = () => {
    const value = parseAmount(amount);
    if (!(value > 0) || !isValidISODate(day)) return setError(t('invalidAmount'));
    put('cash', { id: newId('cash'), staffId: staff.id, date: day, amount: kind === 'topup' ? value : -value, kind, note: note.trim() || undefined }, staff.name);
    setAmount('');
    setNote('');
    setError(undefined);
  };

  return (
    <Sheet title={`${t('segCash')} · ${staff.name}`}>
      <Card soft>
        <AppText variant="caption" color="muted" weight={500}>
          {t('cashBalance')}
        </AppText>
        <AppText variant="display" tabular>
          {money(cashBalance(cash, staff.id))}
        </AppText>
      </Card>
      <View style={{ gap: 14 }}>
        <ChoiceChips options={[{ value: 'topup' as const, label: t('giveCash') }, { value: 'return' as const, label: t('returnCash') }]} value={kind} onChange={setKind} />
        <TextField nativeID="cash-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="decimal-pad" suffix={t('sar')} error={error} />
        <DateField nativeID="cash-date" label={t('date')} value={day} onChange={setDay} />
        <TextField nativeID="cash-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
        <PrimaryButton label={t('saveCash')} onPress={save} />
      </View>
      <SectionHeader title={t('historyLabel')} />
      {items.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('cashNone')}
        </AppText>
      ) : (
        items.map((c, i) => {
          const e = c.expenseId ? expenses.find((x) => x.id === c.expenseId) : undefined;
          return (
            <ListRow
              key={c.id}
              divider={i > 0}
              left={<IconTile icon={c.kind === 'topup' ? 'plus' : c.kind === 'return' ? 'swap' : 'cart'} tone={c.kind === 'topup' ? 'success' : 'neutral'} />}
              title={t(`cash_${c.kind}`)}
              subtitle={[date(c.date), e?.note, c.note].filter(Boolean).join(' · ')}
              right={<AppText variant="bodyStrong" tabular color={c.amount > 0 ? 'success' : 'ink'}>{`${c.amount > 0 ? '+' : '−'}${money(Math.abs(c.amount))}`}</AppText>}
            />
          );
        })
      )}
    </Sheet>
  );
}
