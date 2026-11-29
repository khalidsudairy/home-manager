import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { Note, PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { addDays, isValidISODate } from '@/lib/dates';
import { contractEnd } from '@/lib/payroll';

export default function ExtendContractSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t, date } = useI18n();
  const router = useRouter();
  const extendContract = useStore((s) => s.extendContract);
  const currentEnd = staff ? contractEnd(staff) : undefined;
  const [newEnd, setNewEnd] = useState(currentEnd ? addDays(currentEnd, 365) : '');
  const [note, setNote] = useState('');
  const [error, setError] = useState<string>();

  if (!staff || !staff.contract || !currentEnd) return <Redirect href="/staff" />;

  const save = () => {
    if (!isValidISODate(newEnd) || newEnd <= currentEnd) return setError(t('invalidDate'));
    extendContract(staff.id, newEnd, note);
    router.back();
  };

  return (
    <Sheet title={t('extendContract')} footer={<PrimaryButton label={t('saveExtension')} onPress={save} />}>
      <Note>{t('contractPeriod', { start: date(staff.contract.start), end: date(currentEnd) })}</Note>
      <DateField nativeID="ext-end" label={t('newEndDate')} value={newEnd} onChange={setNewEnd} error={error} />
      <TextField nativeID="ext-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
    </Sheet>
  );
}
