// Add (/providers/new) or view and edit a service provider, with the jobs they did and what they cost.
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DeleteButton, KeyValue, Stars } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { AppText, ChoiceChips, FieldLabel, IconTile, ListRow, PrimaryButton, SecondaryButton, SectionHeader, TextField } from '@/components/ui';
import { newId, useStore } from '@/data/store';
import { PROVIDER_TRADES, type ProviderTrade } from '@/data/types';
import { useI18n } from '@/i18n';
import { TRADE_ICON } from '@/components/icons-extra';

export default function ProviderScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, money, date } = useI18n();
  const router = useRouter();
  const existing = useStore((s) => s.providers.find((p) => p.id === id));
  const jobs = useStore((s) => s.jobs);
  const logs = useStore((s) => s.jobLogs);
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const isNew = id === 'new';
  const [name, setName] = useState(existing?.name ?? '');
  const [company, setCompany] = useState(existing?.company ?? '');
  const [trade, setTrade] = useState<ProviderTrade>(existing?.trade ?? 'plumber');
  const [phone, setPhone] = useState(existing?.phone ?? '');
  const [rating, setRating] = useState(existing?.rating ?? 0);
  const [notes, setNotes] = useState(existing?.notes ?? '');
  const [error, setError] = useState<string>();
  const [copied, setCopied] = useState(false);
  if (!isNew && !existing) return <Redirect href="/providers" />;

  const myLogs = logs.filter((l) => l.providerId === id).sort((a, b) => b.date.localeCompare(a.date));
  const spent = myLogs.reduce((s, l) => s + (l.cost ?? 0), 0);
  const save = () => {
    if (!name.trim()) return setError(t('required'));
    put('providers', { ...(existing ?? {}), id: existing?.id ?? newId('pv'), name: name.trim(), company: company.trim() || undefined, trade, phone: phone.trim() || undefined, rating: rating || undefined, notes: notes.trim() || undefined }, name);
    router.back();
  };
  const copy = async () => {
    try {
      await navigator.clipboard?.writeText(phone);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  };

  return (
    <Sheet title={isNew ? t('addProvider') : existing?.name ?? ''} footer={<PrimaryButton label={t('saveProvider')} onPress={save} />}>
      {!isNew ? (
        <View>
          <KeyValue label={t('totalSpent')} value={money(spent)} strong />
          <KeyValue label={t('jobsCount')} value={String(myLogs.length)} />
          {phone ? <SecondaryButton label={copied ? t('copied') : `${t('copyNumber')} · ${phone}`} icon="phone" onPress={copy} /> : null}
        </View>
      ) : null}
      <TextField nativeID="pv-name" label={t('providerName')} value={name} onChangeText={setName} error={error} />
      <TextField nativeID="pv-company" label={t('company')} hint={t('optional')} value={company} onChangeText={setCompany} />
      <View>
        <FieldLabel label={t('trade')} />
        <ChoiceChips options={PROVIDER_TRADES.map((x) => ({ value: x, label: t(`trade_${x}`), icon: TRADE_ICON[x] }))} value={trade} onChange={setTrade} />
      </View>
      <TextField nativeID="pv-phone" label={t('phone')} hint={t('optional')} value={phone} onChangeText={setPhone} keyboardType="phone-pad" />
      <View>
        <FieldLabel label={t('rating')} />
        <Stars value={rating} onChange={setRating} size={28} />
      </View>
      <TextField nativeID="pv-notes" label={t('notes')} hint={t('optional')} value={notes} onChangeText={setNotes} multiline />
      {!isNew ? (
        <>
          <SectionHeader title={t('historyLabel')} />
          {myLogs.length === 0 ? (
            <AppText variant="sub" color="muted">
              {t('noHistory')}
            </AppText>
          ) : (
            myLogs.map((l, i) => (
              <ListRow key={l.id} divider={i > 0} left={<IconTile icon="history" />} title={jobs.find((j) => j.id === l.jobId)?.title ?? ''} subtitle={[date(l.date), l.note].filter(Boolean).join(' · ')} right={l.cost ? <AppText variant="bodyStrong" tabular>{money(l.cost)}</AppText> : undefined} />
            ))
          )}
          {existing ? (
            <DeleteButton
              onDelete={() => {
                remove('providers', existing.id, existing.name);
                router.back();
              }}
            />
          ) : null}
        </>
      ) : null}
    </Sheet>
  );
}
