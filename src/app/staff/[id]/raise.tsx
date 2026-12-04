import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { Badge, PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { addMonths, currentMonthKey, isValidMonthKey } from '@/lib/dates';
import { currentSalary } from '@/lib/payroll';

export default function RaiseSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t, money, percent } = useI18n();
  const router = useRouter();
  const addRaise = useStore((s) => s.addRaise);
  const now = staff ? currentSalary(staff) : 0;
  const [month, setMonth] = useState(addMonths(currentMonthKey(), 1));
  const [amount, setAmount] = useState(String(now));
  const [note, setNote] = useState('');
  const [errors, setErrors] = useState<{ month?: string; amount?: string }>({});

  if (!staff) return <Redirect href="/staff" />;
  const value = parseAmount(amount);

  const save = () => {
    const e: typeof errors = {};
    if (!isValidMonthKey(month)) e.month = t('invalidDate');
    if (!(value > 0)) e.amount = t('invalidAmount');
    setErrors(e);
    if (Object.keys(e).length) return;
    addRaise(staff.id, month, value, note);
    router.back();
  };

  return (
    <Sheet title={t('raiseTitle')} footer={<PrimaryButton label={t('saveRaise')} onPress={save} />}>
      <DateField nativeID="raise-month" mode="month" label={t('effectiveFrom')} value={month} onChange={setMonth} error={errors.month} />
      <TextField nativeID="raise-amount" label={t('newMonthlySalary')} value={amount} onChangeText={setAmount} keyboardType="numeric" suffix={t('sar')} error={errors.amount} />
      {value > 0 && now > 0 && value !== now ? (
        <Badge tone={value > now ? 'success' : 'warning'} label={t('changeFrom', { pct: percent((value - now) / now), amount: money(now) })} />
      ) : null}
      <TextField nativeID="raise-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
    </Sheet>
  );
}
