import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { assetIcon } from '@/components/assetIcons';
import { DateField } from '@/components/DateField';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { ChoiceChips, FieldLabel, PrimaryButton, TextField } from '@/components/ui';
import { propertyLabel } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import type { JobKind, MaintenanceJob } from '@/data/types';
import { useI18n } from '@/i18n';
import { addDays, isValidISODate, todayISO } from '@/lib/dates';

/** Add a job, or edit one with ?id=. */
export default function JobForm() {
  const params = useLocalSearchParams<{ id?: string; assetId?: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const existing = useStore((s) => s.jobs.find((j) => j.id === params.id));
  const assets = useStore((s) => s.assets);
  const providers = useStore((s) => s.providers);
  const properties = useStore((s) => s.properties);
  const activeProperty = useStore((s) => s.activeProperty);
  const put = useStore((s) => s.put);
  const preset = assets.find((a) => a.id === params.assetId);
  const [title, setTitle] = useState(existing?.title ?? '');
  const [kind, setKind] = useState<JobKind>(existing?.kind ?? 'recurring');
  const [propertyId, setPropertyId] = useState(existing?.propertyId ?? preset?.propertyId ?? (activeProperty !== 'all' ? activeProperty : properties[0]?.id ?? ''));
  const [assetId, setAssetId] = useState(existing?.assetId ?? preset?.id ?? '');
  const [every, setEvery] = useState(existing?.everyMonths ? String(existing.everyMonths) : '6');
  const [nextDue, setNextDue] = useState(existing?.nextDue ?? addDays(todayISO(), 14));
  const [providerId, setProviderId] = useState(existing?.providerId ?? '');
  const [notes, setNotes] = useState(existing?.notes ?? '');
  const [error, setError] = useState<string>();
  const choices = assets.filter((a) => a.propertyId === propertyId && a.status !== 'wishlist');

  const save = () => {
    if (!title.trim()) return setError(t('required'));
    const job: MaintenanceJob = {
      ...(existing ?? {}),
      id: existing?.id ?? newId('job'),
      propertyId,
      assetId: assetId || undefined,
      title: title.trim(),
      kind,
      everyMonths: kind === 'recurring' ? Math.max(Number(every) || 6, 1) : undefined,
      nextDue: isValidISODate(nextDue) ? nextDue : undefined,
      status: existing?.status ?? 'open',
      providerId: providerId || undefined,
      notes: notes.trim() || undefined,
    };
    put('jobs', job, job.title);
    router.back();
  };

  return (
    <Sheet title={t('addJob')} footer={<PrimaryButton label={t('saveJob')} onPress={save} />}>
      <TextField nativeID="job-title" label={t('jobTitle')} value={title} onChangeText={setTitle} error={error} />
      <View>
        <FieldLabel label={t('jobKind')} />
        <ChoiceChips options={[{ value: 'recurring' as const, label: t('kind_recurring'), icon: 'repeat' }, { value: 'repair' as const, label: t('kind_repair'), icon: 'wrench' }]} value={kind} onChange={setKind} />
      </View>
      <View>
        <FieldLabel label={t('property')} />
        <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={(v) => { setPropertyId(v); setAssetId(''); }} />
      </View>
      {choices.length ? (
        <View>
          <FieldLabel label={t('asset')} hint={t('optional')} />
          <ChoiceChips options={choices.map((a) => ({ value: a.id, label: a.name, icon: assetIcon(a) }))} value={assetId} onChange={(v) => setAssetId(v === assetId ? '' : v)} />
        </View>
      ) : null}
      {kind === 'recurring' ? <TextField nativeID="job-every" label={t('everyMonths')} value={every} onChangeText={setEvery} keyboardType="numeric" /> : null}
      <DateField nativeID="job-next" label={t('nextDue')} hint={kind === 'repair' ? t('optional') : undefined} value={nextDue} onChange={setNextDue} />
      {providers.length ? (
        <View>
          <FieldLabel label={t('providers')} hint={t('optional')} />
          <ChoiceChips options={providers.map((p) => ({ value: p.id, label: p.name }))} value={providerId} onChange={(v) => setProviderId(v === providerId ? '' : v)} />
        </View>
      ) : null}
      <TextField nativeID="job-notes" label={t('notes')} hint={t('optional')} value={notes} onChangeText={setNotes} multiline />
    </Sheet>
  );
}
