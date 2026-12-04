import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { BENEFIT_ICON, parseAmount } from '@/components/status';
import { ChoiceChips, FieldLabel, PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import { BENEFIT_TYPES, type BenefitType } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';

export default function BenefitSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t } = useI18n();
  const router = useRouter();
  const addBenefit = useStore((s) => s.addBenefit);
  const [type, setType] = useState<BenefitType>('ticket');
  const [amount, setAmount] = useState('');
  const [date, setDate] = useState(todayISO());
  const [note, setNote] = useState('');
  const [errors, setErrors] = useState<{ amount?: string; date?: string }>({});

  if (!staff) return <Redirect href="/staff" />;

  const save = () => {
    const a = parseAmount(amount);
    const e: typeof errors = {};
    if (!(a > 0)) e.amount = t('invalidAmount');
    if (!isValidISODate(date)) e.date = t('invalidDate');
    setErrors(e);
    if (Object.keys(e).length) return;
    addBenefit({ staffId: staff.id, type, amount: a, date, note });
    router.back();
  };

  return (
    <Sheet title={t('addBenefit')} footer={<PrimaryButton label={t('saveBenefit')} onPress={save} />}>
      <View>
        <FieldLabel label={t('benefitType')} />
        <ChoiceChips options={BENEFIT_TYPES.map((b) => ({ value: b, label: t(`benefit_${b}`), icon: BENEFIT_ICON[b] }))} value={type} onChange={setType} />
      </View>
      <TextField nativeID="ben-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="numeric" suffix={t('sar')} error={errors.amount} />
      <DateField nativeID="ben-date" label={t('date')} value={date} onChange={setDate} error={errors.date} />
      <TextField nativeID="ben-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
    </Sheet>
  );
}
