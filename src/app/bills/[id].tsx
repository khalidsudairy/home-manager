// A bill account (/bills/<id>): last 12 months, unusual-bill warning, add and pay statements.
// /bills/new adds an account.
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Bars, DeleteButton, KeyValue } from '@/components/more-ui';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { Badge, ChoiceChips, FieldLabel, ListRow, Note, PrimaryButton, SecondaryButton, SectionHeader, TextField } from '@/components/ui';
import { propertyLabel, useLabels } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { BILL_KINDS, type Bill, type BillKind, type BillStatement } from '@/data/types';
import { useI18n } from '@/i18n';
import { currentMonthKey, isValidISODate, isValidMonthKey, todayISO } from '@/lib/dates';
import { isUnusual, statementsFor } from '@/lib/expenses';

export default function BillScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const bill = useStore((s) => s.bills.find((b) => b.id === id));
  if (id === 'new') return <BillForm />;
  if (!bill) return <Redirect href="/expenses" />;
  return <BillDetail bill={bill} />;
}

function BillForm({ existing }: { existing?: Bill }) {
  const { t } = useI18n();
  const router = useRouter();
  const properties = useStore((s) => s.properties);
  const activeProperty = useStore((s) => s.activeProperty);
  const put = useStore((s) => s.put);
  const [kind, setKind] = useState<BillKind>(existing?.kind ?? 'electricity');
  const [name, setName] = useState(existing?.name ?? '');
  const [propertyId, setPropertyId] = useState(existing?.propertyId ?? (activeProperty !== 'all' ? activeProperty : properties[0]?.id ?? ''));
  const [provider, setProvider] = useState(existing?.provider ?? '');
  const [account, setAccount] = useState(existing?.accountNumber ?? '');
  const [dueDay, setDueDay] = useState(existing?.dueDay ? String(existing.dueDay) : '20');
  const save = () => {
    const day = Math.min(Math.max(Number(dueDay) || 20, 1), 28);
    put('bills', { id: existing?.id ?? newId('bill'), kind, name: name.trim() || t(`bill_${kind}`), propertyId, provider: provider.trim() || undefined, accountNumber: account.trim() || undefined, dueDay: day }, name || t(`bill_${kind}`));
    router.back();
  };
  return (
    <Sheet title={t('addBill')} footer={<PrimaryButton label={t('saveBill')} onPress={save} />}>
      <View>
        <FieldLabel label={t('assetType')} />
        <ChoiceChips options={BILL_KINDS.map((k) => ({ value: k, label: t(`bill_${k}`) }))} value={kind} onChange={setKind} />
      </View>
      <TextField nativeID="bill-name" label={t('assetName')} hint={t('optional')} value={name} onChangeText={setName} placeholder={t(`bill_${kind}`)} />
      <View>
        <FieldLabel label={t('property')} />
        <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={setPropertyId} />
      </View>
      <TextField nativeID="bill-provider" label={t('providerLabel')} hint={t('optional')} value={provider} onChangeText={setProvider} />
      <TextField nativeID="bill-account" label={t('accountNumber')} hint={t('optional')} value={account} onChangeText={setAccount} />
      <TextField nativeID="bill-day" label={t('dueDay')} value={dueDay} onChangeText={setDueDay} keyboardType="numeric" />
    </Sheet>
  );
}

function BillDetail({ bill }: { bill: Bill }) {
  const { t, money, month: monthName, date } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const statements = useStore((s) => s.billStatements);
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const history = statementsFor(statements, bill.id);
  const last12 = history.slice(-12);
  const avg = last12.length ? last12.reduce((s, x) => s + x.amount, 0) / last12.length : 0;
  const [adding, setAdding] = useState(false);
  const [month, setMonth] = useState(currentMonthKey());
  const [amount, setAmount] = useState('');
  const [due, setDue] = useState(`${currentMonthKey()}-${String(bill.dueDay ?? 20).padStart(2, '0')}`);
  const [error, setError] = useState<string>();

  const pay = (s: BillStatement) => {
    const expenseId = newId('exp');
    const today = todayISO();
    put('expenses', {
      id: expenseId,
      date: today,
      amount: s.amount,
      categoryId: 'cat-utilities',
      propertyId: bill.propertyId,
      method: 'bank',
      paidByName: 'You',
      status: 'approved',
      source: 'bill',
      note: bill.name,
      links: { billStatementId: s.id },
    }, `${bill.name} · ${s.month}`);
    put('billStatements', { ...s, paidOn: today, expenseId }, `${bill.name} · ${s.month}`);
  };

  const addStatement = () => {
    const value = parseAmount(amount);
    if (!(value > 0) || !isValidMonthKey(month) || !isValidISODate(due)) return setError(t('invalidAmount'));
    const existing = history.find((h) => h.month === month);
    put('billStatements', { id: existing?.id ?? newId('bs'), billId: bill.id, month, amount: value, dueDate: due }, `${bill.name} · ${month}`);
    setAdding(false);
    setAmount('');
  };

  return (
    <Sheet title={`${bill.name} · ${labels.property(bill.propertyId)}`}>
      <View>
        {bill.provider ? <KeyValue label={t('providerLabel')} value={bill.provider} /> : null}
        {bill.accountNumber ? <KeyValue label={t('accountNumber')} value={bill.accountNumber} /> : null}
        <KeyValue label={t('average')} value={money(Math.round(avg))} />
      </View>
      <SectionHeader title={t('billHistory')} />
      <Bars data={last12.map((s) => ({ label: monthName(s.month, 'short', false).slice(0, 3), value: s.amount }))} flagged={last12.map((s, i) => (isUnusual(s, history) ? i : -1)).filter((i) => i >= 0)} />
      {last12.some((s) => isUnusual(s, history)) ? <Note tone="warning">{t('unusualBill')}</Note> : null}
      <View>
        {[...history].reverse().map((s, i) => (
          <ListRow
            key={s.id}
            divider={i > 0}
            title={monthName(s.month)}
            subtitle={s.paidOn ? t('paidOn', { date: date(s.paidOn) }) : t('dueOn', { date: date(s.dueDate) })}
            right={
              <View style={{ alignItems: 'flex-end', gap: 4 }}>
                <AppMoney value={money(s.amount)} />
                {s.paidOn ? <Badge label={t('paid')} tone="success" icon="check" /> : <SecondaryButton label={t('markPaid')} onPress={() => pay(s)} />}
              </View>
            }
          />
        ))}
      </View>
      {adding ? (
        <View style={{ gap: 16 }}>
          <DateField nativeID="bs-month" mode="month" label={t('statementMonth')} value={month} onChange={setMonth} />
          <TextField nativeID="bs-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="decimal-pad" suffix={t('sar')} error={error} />
          <DateField nativeID="bs-due" label={t('dueDate')} value={due} onChange={setDue} />
          <PrimaryButton label={t('save')} onPress={addStatement} />
        </View>
      ) : (
        <PrimaryButton label={t('addStatement')} icon="plus" onPress={() => setAdding(true)} />
      )}
      <DeleteButton
        onDelete={() => {
          remove('bills', bill.id, bill.name);
          router.back();
        }}
      />
    </Sheet>
  );
}

function AppMoney({ value }: { value: string }) {
  return <KeyValue label="" value={value} strong />;
}
