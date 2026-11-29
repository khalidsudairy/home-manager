// Add leave for a staff member (?staffId= preselects them). Warns about overlaps with others.
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { Badge, ChoiceChips, FieldLabel, Note, PrimaryButton, TextField } from '@/components/ui';
import { newId, useStore } from '@/data/store';
import { LEAVE_TYPES, type LeaveType } from '@/data/types';
import { useI18n } from '@/i18n';
import { addDays, isValidISODate, todayISO } from '@/lib/dates';
import { leaveDays, overlaps } from '@/lib/staffExtras';

export default function LeaveSheet() {
  const params = useLocalSearchParams<{ staffId?: string }>();
  const { t, plural, date } = useI18n();
  const router = useRouter();
  const staff = useStore((s) => s.staff).filter((s) => s.status === 'active');
  const leaves = useStore((s) => s.leaves);
  const put = useStore((s) => s.put);
  const [staffId, setStaffId] = useState(params.staffId ?? staff[0]?.id ?? '');
  const [type, setType] = useState<LeaveType>('annual');
  const [start, setStart] = useState(addDays(todayISO(), 7));
  const [end, setEnd] = useState(addDays(todayISO(), 13));
  const [note, setNote] = useState('');
  const [error, setError] = useState<string>();
  const valid = isValidISODate(start) && isValidISODate(end) && start <= end;
  const clashes = valid ? leaves.filter((l) => l.staffId !== staffId && overlaps(l, { start, end })) : [];
  const save = () => {
    if (!valid || !staffId) return setError(t('invalidDate'));
    put('leaves', { id: newId('lv'), staffId, type, start, end, note: note.trim() || undefined }, staff.find((s) => s.id === staffId)?.name);
    router.back();
  };
  return (
    <Sheet title={t('addLeave')} footer={<PrimaryButton label={t('saveLeave')} onPress={save} />}>
      {!params.staffId ? (
        <View>
          <FieldLabel label={t('assignTo')} />
          <ChoiceChips options={staff.map((s) => ({ value: s.id, label: s.name }))} value={staffId} onChange={setStaffId} />
        </View>
      ) : null}
      <View>
        <FieldLabel label={t('leaveType')} />
        <ChoiceChips options={LEAVE_TYPES.map((l) => ({ value: l, label: t(`leave_${l}`) }))} value={type} onChange={setType} />
      </View>
      <DateField nativeID="lv-start" label={t('fromLabel')} value={start} onChange={setStart} />
      <DateField nativeID="lv-end" label={t('toLabel')} value={end} onChange={setEnd} error={error} />
      {valid ? <Badge label={plural('days', leaveDays({ start, end }))} tone="accent" /> : null}
      {clashes.map((c) => (
        <Note key={c.id} tone="warning">
          {t('overlapWarning', {
            a: staff.find((s) => s.id === staffId)?.name ?? '',
            b: staff.find((s) => s.id === c.staffId)?.name ?? '',
            start: date(c.start > start ? c.start : start),
            end: date(c.end < end ? c.end : end),
          })}
        </Note>
      ))}
      <TextField nativeID="lv-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
    </Sheet>
  );
}
