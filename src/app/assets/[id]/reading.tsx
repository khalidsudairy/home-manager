import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { Note, PrimaryButton, TextField } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { latestKm } from '@/lib/assets';
import { isValidISODate, todayISO } from '@/lib/dates';

export default function MileageSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, number } = useI18n();
  const router = useRouter();
  const asset = useStore((s) => s.assets.find((a) => a.id === id));
  const put = useStore((s) => s.put);
  const [km, setKm] = useState('');
  const [day, setDay] = useState(todayISO());
  const [error, setError] = useState<string>();
  if (!asset?.vehicle) return <Redirect href="/assets" />;
  const last = latestKm(asset);
  const save = () => {
    const value = parseAmount(km);
    if (!(value > 0) || !isValidISODate(day)) return setError(t('invalidAmount'));
    put('assets', { ...asset, vehicle: { ...asset.vehicle!, mileage: [...asset.vehicle!.mileage, { date: day, km: Math.round(value) }] } }, asset.name);
    router.back();
  };
  return (
    <Sheet title={t('addReading')} footer={<PrimaryButton label={t('save')} onPress={save} />}>
      {last !== undefined ? <Note>{`${t('mileage')}: ${t('kmValue', { n: number(last) })}`}</Note> : null}
      <TextField nativeID="km" label={t('kmLabel')} value={km} onChangeText={setKm} keyboardType="numeric" error={error} />
      <DateField nativeID="km-date" label={t('date')} value={day} onChange={setDay} />
    </Sheet>
  );
}
