import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { ChoiceChips, FieldLabel, PrimaryButton, TextField } from '@/components/ui';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';

export default function VehicleEventSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const asset = useStore((s) => s.assets.find((a) => a.id === id));
  const put = useStore((s) => s.put);
  const [kind, setKind] = useState<'fine' | 'accident'>('fine');
  const [day, setDay] = useState(todayISO());
  const [amount, setAmount] = useState('');
  const [note, setNote] = useState('');
  const [error, setError] = useState<string>();
  if (!asset) return <Redirect href="/assets" />;
  const save = () => {
    if (!isValidISODate(day)) return setError(t('invalidDate'));
    const value = parseAmount(amount);
    put('vehicleEvents', { id: newId('ve'), assetId: asset.id, kind, date: day, amount: value > 0 ? value : undefined, note: note.trim() || undefined }, asset.name);
    router.back();
  };
  return (
    <Sheet title={t('addFine')} footer={<PrimaryButton label={t('save')} onPress={save} />}>
      <View>
        <FieldLabel label={t('assetType')} />
        <ChoiceChips options={[{ value: 'fine' as const, label: t('ve_fine') }, { value: 'accident' as const, label: t('ve_accident') }]} value={kind} onChange={setKind} />
      </View>
      <DateField nativeID="ve-date" label={t('date')} value={day} onChange={setDay} error={error} />
      <TextField nativeID="ve-amount" label={t('amount')} hint={t('optional')} value={amount} onChangeText={setAmount} keyboardType="numeric" suffix={t('sar')} />
      <TextField nativeID="ve-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
    </Sheet>
  );
}
