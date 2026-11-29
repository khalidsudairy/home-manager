// Add or edit a staff task (?staffId= preselects, ?id= edits).
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { DeleteButton } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { ChoiceChips, FieldLabel, PrimaryButton, TextField } from '@/components/ui';
import { newId, useStore } from '@/data/store';
import type { StaffTaskRepeat } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate, parseISODate, todayISO } from '@/lib/dates';

const WEEKDAYS = [0, 1, 2, 3, 4, 5, 6];

export default function TaskSheet() {
  const params = useLocalSearchParams<{ staffId?: string; id?: string }>();
  const { t, lang } = useI18n();
  const router = useRouter();
  const staff = useStore((s) => s.staff).filter((s) => s.status === 'active');
  const existing = useStore((s) => s.tasks.find((x) => x.id === params.id));
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const [staffId, setStaffId] = useState(existing?.staffId ?? params.staffId ?? staff[0]?.id ?? '');
  const [title, setTitle] = useState(existing?.title ?? '');
  const [repeat, setRepeat] = useState<StaffTaskRepeat>(existing?.repeat ?? 'daily');
  const [days, setDays] = useState<number[]>(existing?.weekdays ?? [0, 1, 2, 3, 4]);
  const [due, setDue] = useState(existing?.dueDate ?? todayISO());
  const [stockCheck, setStockCheck] = useState(existing?.kind === 'stockCheck');
  const [error, setError] = useState<string>();
  const person = staff.find((s) => s.id === staffId);
  // Weekday names starting Sunday, from a known Sunday.
  const dayName = (d: number) => {
    try {
      return new Intl.DateTimeFormat(lang === 'ar' ? 'ar-SA-u-ca-gregory' : 'en-GB', { weekday: 'short' }).format(parseISODate(`2026-11-${String(1 + d).padStart(2, '0')}`));
    } catch {
      return String(d);
    }
  };
  const save = () => {
    if (!title.trim() || !person) return setError(t('required'));
    if (repeat === 'once' && !isValidISODate(due)) return setError(t('invalidDate'));
    put('tasks', {
      ...(existing ?? {}),
      id: existing?.id ?? newId('task'),
      staffId,
      propertyId: existing?.propertyId ?? person.mainPropertyId,
      title: title.trim(),
      repeat,
      weekdays: repeat === 'weekly' ? [...days].sort() : undefined,
      dueDate: repeat === 'once' ? due : undefined,
      active: true,
      kind: stockCheck ? 'stockCheck' : 'normal',
    }, title);
    router.back();
  };
  return (
    <Sheet title={t('addTask')} footer={<PrimaryButton label={t('saveTask')} onPress={save} />}>
      <View>
        <FieldLabel label={t('assignTo')} />
        <ChoiceChips options={staff.map((s) => ({ value: s.id, label: s.name }))} value={staffId} onChange={setStaffId} />
      </View>
      <TextField nativeID="task-title" label={t('taskTitle')} value={title} onChangeText={setTitle} error={error} />
      <View>
        <FieldLabel label={t('repeatLabel')} />
        <ChoiceChips options={(['daily', 'weekly', 'once'] as const).map((r) => ({ value: r, label: t(`repeat_${r}`) }))} value={repeat} onChange={setRepeat} />
      </View>
      {repeat === 'weekly' ? (
        <View>
          <FieldLabel label={t('onDays')} />
          <ChoiceChips options={WEEKDAYS.map((d) => ({ value: String(d), label: dayName(d) }))} value={days.map(String)} onChange={(v) => setDays((cur) => (cur.includes(Number(v)) ? cur.filter((x) => x !== Number(v)) : [...cur, Number(v)]))} />
        </View>
      ) : null}
      {repeat === 'once' ? <DateField nativeID="task-due" label={t('date')} value={due} onChange={setDue} /> : null}
      <ChoiceChips options={[{ value: 'on', label: t('countTitle'), icon: 'clipboard' }]} value={stockCheck ? ['on'] : []} onChange={() => setStockCheck(!stockCheck)} />
      {existing ? (
        <DeleteButton
          onDelete={() => {
            remove('tasks', existing.id, existing.title);
            router.back();
          }}
        />
      ) : null}
    </Sheet>
  );
}
