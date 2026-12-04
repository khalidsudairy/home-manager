// Add (/projects/new) or view a home project: status, budget vs spent, quotes, linked expenses.
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { DeleteButton, KeyValue, ShareBar } from '@/components/more-ui';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { AppText, Badge, ChoiceChips, FieldLabel, IconTile, ListRow, PrimaryButton, Row, SecondaryButton, SectionHeader, TextField } from '@/components/ui';
import { propertyLabel, useLabels } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { PROJECT_KINDS, PROJECT_STATUSES, type Project, type ProjectKind, type ProjectStatus } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate } from '@/lib/dates';
import { useTheme } from '@/theme/ThemeProvider';
import { PROJECT_ICON, projectSpent } from '@/components/icons-extra';

export default function ProjectScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, money, date } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const labels = useLabels();
  const existing = useStore((s) => s.projects.find((p) => p.id === id));
  const properties = useStore((s) => s.properties);
  const providers = useStore((s) => s.providers);
  const expenses = useStore((s) => s.expenses);
  const activeProperty = useStore((s) => s.activeProperty);
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const isNew = id === 'new';
  const [editing, setEditing] = useState(isNew);
  const [name, setName] = useState(existing?.name ?? '');
  const [kind, setKind] = useState<ProjectKind>(existing?.kind ?? 'renovation');
  const [status, setStatus] = useState<ProjectStatus>(existing?.status ?? 'idea');
  const [propertyId, setPropertyId] = useState(existing?.propertyId ?? (activeProperty !== 'all' ? activeProperty : properties[0]?.id ?? ''));
  const [budget, setBudget] = useState(existing?.budget ? String(existing.budget) : '');
  const [start, setStart] = useState(existing?.start ?? '');
  const [end, setEnd] = useState(existing?.end ?? '');
  const [notes, setNotes] = useState(existing?.notes ?? '');
  const [qAmount, setQAmount] = useState('');
  const [qProvider, setQProvider] = useState('');
  const [qNote, setQNote] = useState('');
  const [error, setError] = useState<string>();
  if (!isNew && !existing) return <Redirect href="/projects" />;

  const save = () => {
    if (!name.trim()) return setError(t('required'));
    const p: Project = {
      ...(existing ?? { quotes: [] }),
      id: existing?.id ?? newId('prj'),
      propertyId,
      name: name.trim(),
      kind,
      status,
      budget: parseAmount(budget) > 0 ? parseAmount(budget) : undefined,
      start: isValidISODate(start) ? start : undefined,
      end: isValidISODate(end) ? end : undefined,
      notes: notes.trim() || undefined,
      quotes: existing?.quotes ?? [],
    };
    put('projects', p, p.name);
    if (isNew) router.replace(`/projects/${p.id}`);
    else setEditing(false);
  };

  if (editing || !existing) {
    return (
      <Sheet title={isNew ? t('addProject') : existing?.name ?? ''} footer={<PrimaryButton label={t('saveProject')} onPress={save} />}>
        <TextField nativeID="prj-name" label={t('projectName')} value={name} onChangeText={setName} error={error} />
        <View>
          <FieldLabel label={t('assetType')} />
          <ChoiceChips options={PROJECT_KINDS.map((k) => ({ value: k, label: t(`pkind_${k}`), icon: PROJECT_ICON[k] }))} value={kind} onChange={setKind} />
        </View>
        <View>
          <FieldLabel label={t('status')} />
          <ChoiceChips options={PROJECT_STATUSES.map((s) => ({ value: s, label: t(`pstatus_${s}`) }))} value={status} onChange={setStatus} />
        </View>
        <View>
          <FieldLabel label={t('property')} />
          <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={setPropertyId} />
        </View>
        <TextField nativeID="prj-budget" label={t('budget')} hint={t('optional')} value={budget} onChangeText={setBudget} keyboardType="numeric" suffix={t('sar')} />
        <DateField nativeID="prj-start" label={t('startDate')} hint={t('optional')} value={start} onChange={setStart} />
        <DateField nativeID="prj-end" label={t('endDate')} hint={t('optional')} value={end} onChange={setEnd} />
        <TextField nativeID="prj-notes" label={t('notes')} hint={t('optional')} value={notes} onChangeText={setNotes} multiline />
      </Sheet>
    );
  }

  const p = existing;
  const spent = projectSpent(expenses, p.id);
  const linked = expenses.filter((e) => e.links?.projectId === p.id).sort((a, b) => b.date.localeCompare(a.date));
  const addQuote = () => {
    const amount = parseAmount(qAmount);
    if (!(amount > 0)) return;
    put('projects', { ...p, quotes: [...p.quotes, { id: newId('q'), amount, providerId: qProvider || undefined, note: qNote.trim() || undefined }] }, p.name);
    setQAmount('');
    setQNote('');
    setQProvider('');
  };
  const accept = (qid: string) => put('projects', { ...p, quotes: p.quotes.map((q) => ({ ...q, accepted: q.id === qid })) }, p.name);

  return (
    <Sheet title={p.name} footer={<SecondaryButton label={t('edit')} icon="edit" onPress={() => setEditing(true)} />}>
      <Row gap={8}>
        <Badge label={t(`pstatus_${p.status}`)} tone={p.status === 'inProgress' ? 'warning' : p.status === 'done' ? 'success' : 'neutral'} />
        <Badge label={t(`pkind_${p.kind}`)} />
      </Row>
      <View>
        <KeyValue label={t('property')} value={labels.property(p.propertyId)} />
        {p.start ? <KeyValue label={t('startDate')} value={date(p.start)} /> : null}
        {p.end ? <KeyValue label={t('endDate')} value={date(p.end)} /> : null}
        <KeyValue label={t('spent')} value={money(spent)} strong />
        {p.budget ? <KeyValue label={t('budget')} value={money(p.budget)} /> : null}
      </View>
      {p.budget ? <ShareBar fraction={spent / p.budget} color={spent > p.budget ? colors.danger : colors.accent} /> : null}
      {p.notes ? <AppText variant="body">{p.notes}</AppText> : null}
      <SectionHeader title={t('quotes')} />
      {p.quotes.map((q, i) => (
        <ListRow
          key={q.id}
          divider={i > 0}
          left={<IconTile icon="doc" tone={q.accepted ? 'success' : 'neutral'} />}
          title={money(q.amount)}
          subtitle={[providers.find((x) => x.id === q.providerId)?.name, q.note].filter(Boolean).join(' · ')}
          right={q.accepted ? <Badge label={t('accepted')} tone="success" icon="check" /> : <SecondaryButton label={t('acceptQuote')} onPress={() => accept(q.id)} />}
        />
      ))}
      <View style={{ gap: 12 }}>
        <TextField nativeID="q-amount" label={t('amount')} value={qAmount} onChangeText={setQAmount} keyboardType="numeric" suffix={t('sar')} />
        {providers.length ? <ChoiceChips options={providers.map((x) => ({ value: x.id, label: x.name }))} value={qProvider} onChange={(v) => setQProvider(v === qProvider ? '' : v)} /> : null}
        <TextField nativeID="q-note" label={t('note')} hint={t('optional')} value={qNote} onChangeText={setQNote} />
        <SecondaryButton label={t('addQuote')} icon="plus" onPress={addQuote} />
      </View>
      <SectionHeader title={t('linkedExpenses')} action={t('add')} onAction={() => router.push('/expenses/new')} />
      {linked.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noExpenses')}
        </AppText>
      ) : (
        linked.map((e, i) => <ListRow key={e.id} divider={i > 0} left={<IconTile icon={labels.categoryIcon(e.categoryId)} />} title={e.note ?? labels.store(e.storeId)?.name ?? labels.category(e.categoryId)} subtitle={date(e.date)} right={<AppText variant="bodyStrong" tabular>{money(e.amount)}</AppText>} />)
      )}
      <DeleteButton
        onDelete={() => {
          remove('projects', p.id, p.name);
          router.back();
        }}
      />
    </Sheet>
  );
}
