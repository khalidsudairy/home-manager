import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { Note, PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { addMonths, currentMonthKey, isValidMonthKey, todayISO } from '@/lib/dates';
import { installmentCount, loanLastMonth } from '@/lib/payroll';

export default function LoanSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t, month: monthName } = useI18n();
  const router = useRouter();
  const addLoan = useStore((s) => s.addLoan);
  const [amount, setAmount] = useState('');
  const [installment, setInstallment] = useState('');
  const [startMonth, setStartMonth] = useState(addMonths(currentMonthKey(), 1));
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState<{ amount?: string; installment?: string; month?: string }>({});

  if (!staff) return <Redirect href="/staff" />;
  const a = parseAmount(amount);
  const inst = parseAmount(installment);
  const preview =
    a > 0 && inst > 0 && isValidMonthKey(startMonth)
      ? (() => {
          const draft = { id: 'draft', staffId: staff.id, date: todayISO(), amount: a, installment: inst, startMonth };
          return t('loanPlanPreview', { month: monthName(loanLastMonth(draft)), n: installmentCount(draft) });
        })()
      : null;

  const save = () => {
    const e: typeof errors = {};
    if (!(a > 0)) e.amount = t('invalidAmount');
    if (!(inst > 0)) e.installment = t('invalidAmount');
    if (!isValidMonthKey(startMonth)) e.month = t('invalidDate');
    setErrors(e);
    if (Object.keys(e).length) return;
    addLoan({ staffId: staff.id, date: todayISO(), amount: a, installment: Math.min(inst, a), startMonth, reason: reason.trim() || undefined });
    router.back();
  };

  return (
    <Sheet title={t('newLoan')} footer={<PrimaryButton label={t('saveLoan')} onPress={save} />}>
      <TextField nativeID="loan-amount" label={t('loanAmount')} value={amount} onChangeText={setAmount} keyboardType="numeric" suffix={t('sar')} error={errors.amount} />
      <TextField nativeID="loan-installment" label={t('monthlyInstallment')} value={installment} onChangeText={setInstallment} keyboardType="numeric" suffix={t('sar')} error={errors.installment} />
      <DateField nativeID="loan-start" mode="month" label={t('firstDeduction')} value={startMonth} onChange={setStartMonth} error={errors.month} />
      {preview ? <Note>{preview}</Note> : null}
      <TextField nativeID="loan-reason" label={t('reason')} hint={t('optional')} value={reason} onChangeText={setReason} />
    </Sheet>
  );
}
