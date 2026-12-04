// Final clearance letter (مخالصة نهائية): bilingual Arabic/English, lines owed and deducted,
// signed on screen by both sides, saved, and printable as PDF.
import { Redirect, useLocalSearchParams } from 'expo-router';
import { useMemo, useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Card, KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { SIG_H, SIG_W, SignaturePad } from '@/components/SignaturePad';
import { parseAmount } from '@/components/status';
import { AppText, ChoiceChips, Divider, Note, PrimaryButton, Row, RoundButton, SecondaryButton, SectionHeader, TextField } from '@/components/ui';
import { useHouseholdNames, useStaffData } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import type { Clearance, ClearanceLine, Staff } from '@/data/types';
import { makeI18n, useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';
import { isEmbeddedPreview } from '@/lib/env';
import { nationalityAdjective } from '@/lib/nationalities';
import { printHTML } from '@/lib/print';
import { clearanceTotal, defaultClearanceLines } from '@/lib/staffExtras';

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c] ?? c);

function letterText(staff: Staff, household: { en: string; ar: string }, lastDay: string) {
  const en = makeI18n('en');
  const ar = makeI18n('ar');
  const iq = staff.iqama?.number ?? '—';
  const pp = staff.passport?.number ?? '—';
  return {
    en: `I, ${staff.name}, of ${nationalityAdjective(staff.nationality, 'en')} nationality, holder of iqama no. ${iq} and passport no. ${pp}, confirm that I worked for ${household.en} as a ${en.t(`role_${staff.role}`).toLowerCase()} from ${en.date(staff.startDate)} to ${en.date(lastDay)}. I have received in full all my dues listed below, and I have no further claims against my employer.`,
    ar: `أقر أنا ${staff.name}، الجنسية ${nationalityAdjective(staff.nationality, 'ar')}، حامل الإقامة رقم ${iq} وجواز السفر رقم ${pp}، بأنني عملت لدى ${household.ar} بمهنة ${ar.t(`role_${staff.role}`)} من ${ar.date(staff.startDate)} حتى ${ar.date(lastDay)}، وأنني استلمت كامل مستحقاتي المبينة أدناه، ولا يحق لي المطالبة بأي مستحقات أخرى تجاه صاحب العمل.`,
  };
}

export default function ClearanceScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, money, date } = useI18n();
  const data = useStaffData();
  const leaves = useStore((s) => s.leaves);
  const household = useHouseholdNames();
  const staff = data.staff.find((s) => s.id === id);
  const existing = useStore((s) => s.clearances.find((c) => c.staffId === id));
  const put = useStore((s) => s.put);
  const [lastDay, setLastDay] = useState(existing?.lastDay ?? staff?.endDate ?? todayISO());
  const initialLines = useMemo(
    () => existing?.lines ?? (staff ? defaultClearanceLines(staff, { ...data, leaves }, lastDay, () => newId('cl')) : []),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [staff?.id],
  );
  const [lines, setLines] = useState<ClearanceLine[]>(initialLines);
  const [notes, setNotes] = useState(existing?.notes ?? '');
  const [employerSig, setEmployerSig] = useState(existing?.employerSignature);
  const [workerSig, setWorkerSig] = useState(existing?.workerSignature);
  const [saved, setSaved] = useState(false);
  if (!staff) return <Redirect href="/staff" />;

  const owed = lines.filter((l) => l.kind === 'owed').reduce((s, l) => s + l.amount, 0);
  const deducted = lines.filter((l) => l.kind === 'deducted').reduce((s, l) => s + l.amount, 0);
  const net = clearanceTotal({ lines });
  const text = letterText(staff, household, isValidISODate(lastDay) ? lastDay : todayISO());
  const update = (lid: string, patch: Partial<ClearanceLine>) => setLines((ls) => ls.map((l) => (l.id === lid ? { ...l, ...patch } : l)));

  const record = (): Clearance => ({
    id: existing?.id ?? newId('clr'),
    staffId: staff.id,
    createdOn: existing?.createdOn ?? todayISO(),
    lastDay,
    lines,
    notes: notes.trim() || undefined,
    employerSignature: employerSig,
    workerSignature: workerSig,
    signedOn: employerSig && workerSig ? existing?.signedOn ?? todayISO() : undefined,
  });

  const save = () => {
    put('clearances', record(), staff.name);
    setSaved(true);
  };

  const print = () => {
    const c = record();
    const en = makeI18n('en');
    const ar = makeI18n('ar');
    const sig = (d?: string) => (d ? `<svg viewBox="0 0 ${SIG_W} ${SIG_H}" width="240" height="96"><path d="${d}" stroke="#111" stroke-width="2.2" fill="none" stroke-linecap="round" stroke-linejoin="round"/></svg>` : '<div style="height:96px"></div>');
    const rows = c.lines
      .map((l) => `<tr><td>${esc(l.labelEn)}</td><td class="num">${l.kind === 'deducted' ? '−' : ''}${en.number(l.amount)} SAR</td><td dir="rtl">${esc(l.labelAr)}</td></tr>`)
      .join('');
    printHTML(`<!doctype html><html><head><meta charset="utf-8"><title>Clearance · ${esc(staff.name)}</title>
<style>body{font-family:system-ui,"Segoe UI",Tahoma,sans-serif;margin:32px;color:#111}h1{font-size:20px;margin:0}.cols{display:flex;gap:24px}.cols>div{flex:1}
p{line-height:1.6;font-size:13.5px}table{width:100%;border-collapse:collapse;margin:16px 0;font-size:13px}td{border-bottom:1px solid #ddd;padding:6px 4px}
.num{text-align:center;white-space:nowrap}.tot td{font-weight:700;border-bottom:2px solid #111}.sig{display:flex;justify-content:space-between;margin-top:24px}.sig div{text-align:center;font-size:12px}</style></head><body>
<div class="cols"><div><h1>Final clearance</h1></div><div dir="rtl"><h1>مخالصة نهائية</h1></div></div>
<div class="cols"><div><p>${esc(text.en)}</p></div><div dir="rtl"><p>${esc(text.ar)}</p></div></div>
<table>${rows}<tr class="tot"><td>Net settlement</td><td class="num">${en.number(net)} SAR</td><td dir="rtl">صافي التسوية</td></tr></table>
${c.notes ? `<p>${esc(c.notes)}</p>` : ''}
<div class="sig"><div>${sig(c.employerSignature)}<br>Employer · صاحب العمل</div><div>${sig(c.workerSignature)}<br>${esc(staff.name)} · العامل</div></div>
<p style="font-size:11px;color:#666">${en.date(c.signedOn ?? todayISO())} · ${ar.date(c.signedOn ?? todayISO())}</p>
</body></html>`);
  };

  return (
    <Sheet
      title={t('clearanceTitle')}
      footer={
        <Row gap={10}>
          {!isEmbeddedPreview() ? <SecondaryButton label={t('printPdf')} icon="printer" onPress={print} style={{ flex: 1 }} /> : null}
          <PrimaryButton label={t('saveClearance')} onPress={save} style={{ flex: 1 }} />
        </Row>
      }
    >
      <AppText variant="sub" color="muted">
        {t('clearanceSub', { name: staff.name })}
      </AppText>
      <Note tone="warning">{t('legalNote')}</Note>
      <DateField nativeID="clr-last" label={t('lastWorkingDay')} value={lastDay} onChange={setLastDay} />

      <SectionHeader title={t('owed')} />
      {lines.map((l) => (
        <Card key={l.id}>
          <Row style={{ justifyContent: 'space-between' }}>
            <ChoiceChips options={[{ value: 'owed' as const, label: t('owed') }, { value: 'deducted' as const, label: t('deducted') }]} value={l.kind} onChange={(k) => update(l.id, { kind: k })} />
            <RoundButton icon="x" label={t('delete')} size={30} onPress={() => setLines((ls) => ls.filter((x) => x.id !== l.id))} />
          </Row>
          <TextField nativeID={`cl-en-${l.id}`} label={t('lineLabelEn')} value={l.labelEn} onChangeText={(v) => update(l.id, { labelEn: v })} />
          <TextField nativeID={`cl-ar-${l.id}`} label={t('lineLabelAr')} value={l.labelAr} onChangeText={(v) => update(l.id, { labelAr: v })} />
          <TextField nativeID={`cl-amt-${l.id}`} label={t('amount')} value={String(l.amount)} onChangeText={(v) => update(l.id, { amount: parseAmount(v) || 0 })} keyboardType="decimal-pad" suffix={t('sar')} />
        </Card>
      ))}
      <SecondaryButton label={t('addLine')} icon="plus" onPress={() => setLines((ls) => [...ls, { id: newId('cl'), labelEn: '', labelAr: '', amount: 0, kind: 'owed' }])} />
      <View>
        <KeyValue label={t('owed')} value={money(owed)} />
        <KeyValue label={t('deducted')} value={`−${money(deducted)}`} />
        <KeyValue label={t('netSettlement')} value={money(net)} strong />
      </View>
      <TextField nativeID="clr-notes" label={t('notes')} hint={t('optional')} value={notes} onChangeText={setNotes} multiline />

      <SectionHeader title={t('letterPreview')} />
      <Card soft>
        <AppText variant="body" align="left" style={{ writingDirection: 'ltr' }}>
          {text.en}
        </AppText>
        <Divider />
        <AppText variant="body" align="right" style={{ writingDirection: 'rtl' }}>
          {text.ar}
        </AppText>
      </Card>

      <SignaturePad label={t('employerSignature')} value={employerSig} onChange={setEmployerSig} />
      <SignaturePad label={`${t('workerSignature')} · ${staff.name}`} value={workerSig} onChange={setWorkerSig} />
      {existing?.signedOn ? <AppText variant="caption" color="muted">{t('signedOnLabel', { date: date(existing.signedOn) })}</AppText> : null}
      {saved ? <Note>{t('done')}</Note> : null}
    </Sheet>
  );
}
