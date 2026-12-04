// Add (/subscriptions/new) or edit a subscription. "Renewed" logs the payment and moves the date on.
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { DeleteButton } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { ChoiceChips, FieldLabel, PrimaryButton, SecondaryButton, TextField } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { EXPENSE_METHODS, type ExpenseMethod } from '@/data/types';
import { useI18n } from '@/i18n';
import { addDays, isValidISODate, todayISO } from '@/lib/dates';
import { nextRenewal } from '@/lib/expenses';

export default function SubscriptionForm() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const categories = useStore((s) => s.categories);
  const properties = useStore((s) => s.properties);
  const existing = useStore((s) => s.subscriptions.find((x) => x.id === id));
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const isNew = id === 'new';
  const [name, setName] = useState(existing?.name ?? '');
  const [amount, setAmount] = useState(existing ? String(existing.amount) : '');
  const [cycle, setCycle] = useState<'monthly' | 'yearly'>(existing?.cycle ?? 'monthly');
  const [next, setNext] = useState(existing?.nextRenewal ?? addDays(todayISO(), 30));
  const [categoryId, setCategoryId] = useState(existing?.categoryId ?? 'cat-subscriptions');
  const [method, setMethod] = useState<ExpenseMethod>(existing?.method ?? 'credit');
  const [active, setActive] = useState(existing?.active ?? true);
  const [error, setError] = useState<string>();
  if (!isNew && !existing) return <Redirect href="/expenses" />;

  const build = () => {
    const value = parseAmount(amount);
    if (!name.trim() || !(value > 0) || !isValidISODate(next)) {
      setError(t('invalidAmount'));
      return null;
    }
    return { ...(existing ?? {}), id: existing?.id ?? newId('sub'), name: name.trim(), amount: value, cycle, nextRenewal: next, categoryId, method, active };
  };
  const save = () => {
    const sub = build();
    if (!sub) return;
    put('subscriptions', sub, sub.name);
    router.back();
  };
  const renewed = () => {
    const sub = build();
    if (!sub) return;
    put('expenses', {
      id: newId('exp'),
      date: todayISO(),
      amount: sub.amount,
      categoryId: sub.categoryId,
      propertyId: properties[0]?.id ?? '',
      method: sub.method,
      paidByName: 'You',
      status: 'approved',
      source: 'subscription',
      note: sub.name,
      links: { subscriptionId: sub.id },
    }, sub.name);
    put('subscriptions', { ...sub, nextRenewal: nextRenewal(sub) }, sub.name);
    router.back();
  };

  return (
    <Sheet
      title={isNew ? t('addSubscription') : name}
      footer={
        <>
          <PrimaryButton label={t('saveSubscription')} onPress={save} />
          {!isNew && active ? <SecondaryButton label={t('markRenewed')} icon="repeat" onPress={renewed} /> : null}
        </>
      }
    >
      <TextField nativeID="sub-name" label={t('assetName')} value={name} onChangeText={setName} error={error} />
      <TextField nativeID="sub-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="decimal-pad" suffix={t('sar')} />
      <View>
        <FieldLabel label={t('cycle')} />
        <ChoiceChips options={[{ value: 'monthly' as const, label: t('monthly') }, { value: 'yearly' as const, label: t('yearly') }]} value={cycle} onChange={setCycle} />
      </View>
      <DateField nativeID="sub-next" label={t('nextRenewalLabel')} value={next} onChange={setNext} />
      <View>
        <FieldLabel label={t('category')} />
        <ChoiceChips options={categories.map((c) => ({ value: c.id, label: labels.category(c.id), icon: c.icon }))} value={categoryId} onChange={setCategoryId} />
      </View>
      <View>
        <FieldLabel label={t('method')} />
        <ChoiceChips options={EXPENSE_METHODS.filter((m) => m !== 'staffCash').map((m) => ({ value: m, label: t(`em_${m}`) }))} value={method} onChange={setMethod} />
      </View>
      <View>
        <FieldLabel label={t('status')} />
        <ChoiceChips options={[{ value: 'on', label: t('activeLabel') }, { value: 'off', label: t('pausedLabel') }]} value={active ? 'on' : 'off'} onChange={(v) => setActive(v === 'on')} />
      </View>
      {existing ? (
        <DeleteButton
          onDelete={() => {
            remove('subscriptions', existing.id, existing.name);
            router.back();
          }}
        />
      ) : null}
    </Sheet>
  );
}
