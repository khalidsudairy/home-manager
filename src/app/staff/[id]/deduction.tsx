import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { currentMonthKey, isValidMonthKey } from '@/lib/dates';

export default function DeductionSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t } = useI18n();
  const router = useRouter();
  const addDeduction = useStore((s) => s.addDeduction);
  const [amount, setAmount] = useState('');
  const [month, setMonth] = useState(currentMonthKey());
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState<{ amount?: string; month?: string; reason?: string }>({});

  if (!staff) return <Redirect href="/staff" />;

  const save = () => {
    const a = parseAmount(amount);
    const e: typeof errors = {};
    if (!(a > 0)) e.amount = t('invalidAmount');
    if (!isValidMonthKey(month)) e.month = t('invalidDate');
    if (!reason.trim()) e.reason = t('required');
    setErrors(e);
    if (Object.keys(e).length) return;
    addDeduction({ staffId: staff.id, month, amount: a, reason: reason.trim() });
    router.back();
  };

  return (
    <Sheet title={t('newDeduction')} footer={<PrimaryButton label={t('saveDeduction')} onPress={save} />}>
      <TextField nativeID="ded-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="numeric" suffix={t('sar')} error={errors.amount} />
      <DateField nativeID="ded-month" mode="month" label={t('takenFrom')} value={month} onChange={setMonth} error={errors.month} />
      <TextField nativeID="ded-reason" label={t('reason')} value={reason} onChangeText={setReason} error={errors.reason} />
    </Sheet>
  );
}
