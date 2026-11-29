import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { DeleteButton, KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { AppText, ChoiceChips, IconTile, ListRow, PrimaryButton, SecondaryButton, SectionHeader, TextField } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';
import { nextDueAfter } from '@/lib/assets';
import { JobBadge } from '@/components/JobBadge';

export default function JobDetail() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, date, money } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const job = useStore((s) => s.jobs.find((j) => j.id === id));
  const logs = useStore((s) => s.jobLogs).filter((l) => l.jobId === id).sort((a, b) => b.date.localeCompare(a.date));
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const [doing, setDoing] = useState(false);
  const [day, setDay] = useState(todayISO());
  const [cost, setCost] = useState('');
  const [note, setNote] = useState('');
  const [asExpense, setAsExpense] = useState(true);
  if (!job) return <Redirect href="/maintenance" />;
  const asset = labels.asset(job.assetId);
  const provider = labels.provider(job.providerId);

  const done = () => {
    if (!isValidISODate(day)) return;
    const value = parseAmount(cost);
    let expenseId: string | undefined;
    if (value > 0 && asExpense) {
      expenseId = newId('exp');
      put('expenses', {
        id: expenseId,
        date: day,
        amount: value,
        categoryId: 'cat-maintenance',
        propertyId: job.propertyId,
        method: 'bank',
        paidByName: 'You',
        status: 'approved',
        source: 'manual',
        note: job.title,
        links: { assetId: job.assetId, jobId: job.id },
      }, job.title);
    }
    put('jobLogs', { id: newId('jl'), jobId: job.id, date: day, cost: value > 0 ? value : undefined, providerId: job.providerId, note: note.trim() || undefined, expenseId }, job.title);
    const next = nextDueAfter(job, day);
    put('jobs', next ? { ...job, nextDue: next, status: 'open' } : { ...job, status: 'done' }, job.title);
    if (job.kind === 'repair' && asset && asset.status !== 'working') put('assets', { ...asset, status: 'working' }, asset.name);
    router.back();
  };

  return (
    <Sheet
      title={job.title}
      footer={
        doing ? (
          <PrimaryButton label={t('markJobDone')} icon="check" onPress={done} />
        ) : job.status !== 'done' ? (
          <PrimaryButton label={t('markJobDone')} icon="check" onPress={() => setDoing(true)} />
        ) : undefined
      }
    >
      <View style={{ alignItems: 'flex-start', gap: 6 }}>
        <JobBadge job={job} />
      </View>
      <View>
        <KeyValue label={t('jobKind')} value={t(`kind_${job.kind}`)} />
        <KeyValue label={t('property')} value={labels.property(job.propertyId)} />
        {asset ? <KeyValue label={t('asset')} value={asset.name} /> : null}
        {job.everyMonths ? <KeyValue label={t('everyMonths')} value={String(job.everyMonths)} /> : null}
        {job.nextDue ? <KeyValue label={t('nextDue')} value={date(job.nextDue)} /> : null}
        {provider ? <KeyValue label={t('providers')} value={[provider.name, provider.phone].filter(Boolean).join(' · ')} /> : null}
      </View>
      {job.notes ? <AppText variant="body">{job.notes}</AppText> : null}
      {doing ? (
        <View style={{ gap: 16 }}>
          <AppText variant="h3">{t('jobDoneTitle')}</AppText>
          <DateField nativeID="done-date" label={t('date')} value={day} onChange={setDay} />
          <TextField nativeID="done-cost" label={t('cost')} hint={t('optional')} value={cost} onChangeText={setCost} keyboardType="numeric" suffix={t('sar')} />
          <TextField nativeID="done-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
          <ChoiceChips options={[{ value: 'yes', label: t('addAsExpense'), icon: 'receipt' }]} value={asExpense ? ['yes'] : []} onChange={() => setAsExpense(!asExpense)} />
        </View>
      ) : null}
      <SectionHeader title={t('historyLabel')} />
      {logs.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noHistory')}
        </AppText>
      ) : (
        logs.map((l, i) => (
          <ListRow key={l.id} divider={i > 0} left={<IconTile icon="history" />} title={date(l.date)} subtitle={[labels.provider(l.providerId)?.name, l.note].filter(Boolean).join(' · ')} right={l.cost ? <AppText variant="bodyStrong" tabular>{money(l.cost)}</AppText> : undefined} />
        ))
      )}
      <SecondaryButton label={t('edit')} icon="edit" onPress={() => router.replace(`/maintenance/new?id=${job.id}`)} />
      <DeleteButton
        onDelete={() => {
          remove('jobs', job.id, job.title);
          router.back();
        }}
      />
    </Sheet>
  );
}
