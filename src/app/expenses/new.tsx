// Add or edit an expense. Opened empty, from a scanned receipt (?qr=…), or for editing (?id=…).
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useMemo, useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { CorrectedFrom } from '@/components/more-ui';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { StorePicker } from '@/components/StorePicker';
import { ChoiceChips, FieldLabel, Note, PrimaryButton, TextField } from '@/components/ui';
import { propertyLabel, useLabels, useMyName, useRole } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { EXPENSE_METHODS, type Expense, type ExpenseMethod, type ReceiptQR, type Store } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';
import { findDuplicate } from '@/lib/expenses';
import { decodeZatcaQR, qrDate } from '@/lib/zatca';
import { autocorrect } from '@/sync/autocorrect';

const STORE_COLORS = ['#2F8F5B', '#2C5AA0', '#C0392B', '#D9822B', '#1F7A8C', '#6B4FA0', '#5B6770', '#B4472E'];

export default function ExpenseForm() {
  const params = useLocalSearchParams<{ id?: string; qr?: string }>();
  const { t, money, date } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const { isStaff, staffId, me } = useRole();
  const myName = useMyName();
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const expenses = useStore((s) => s.expenses);
  const stores = useStore((s) => s.stores);
  const categories = useStore((s) => s.categories);
  const allProperties = useStore((s) => s.properties);
  const activeProperty = useStore((s) => s.activeProperty);
  const staff = useStore((s) => s.staff);
  const assets = useStore((s) => s.assets);
  const projects = useStore((s) => s.projects);
  const cash = useStore((s) => s.cash);

  const existing = expenses.find((e) => e.id === params.id);
  const qr: ReceiptQR | null = useMemo(() => (params.qr ? decodeZatcaQR(params.qr) : null), [params.qr]);
  const qrStore = qr ? stores.find((s) => s.vatNumber && s.vatNumber === qr.vatNumber) : undefined;
  const properties = isStaff && me ? allProperties.filter((p) => me.propertyIds.includes(p.id)) : allProperties;
  const defaultProperty = existing?.propertyId ?? (activeProperty !== 'all' ? activeProperty : properties[0]?.id ?? '');

  const [amount, setAmount] = useState(existing ? String(existing.amount) : qr ? String(qr.total) : '');
  const [vat, setVat] = useState(existing?.vat ? String(existing.vat) : qr ? String(qr.vat) : '');
  const [day, setDay] = useState(existing?.date ?? (qr && qrDate(qr)) ?? todayISO());
  const [storeQuery, setStoreQuery] = useState(existing?.storeId ? labels.store(existing.storeId)?.name ?? '' : qrStore?.name ?? qr?.seller ?? '');
  const [storeId, setStoreId] = useState<string | undefined>(existing?.storeId ?? qrStore?.id);
  const [categoryId, setCategoryId] = useState(existing?.categoryId ?? qrStore?.defaultCategoryId ?? 'cat-groceries');
  const [propertyId, setPropertyId] = useState(defaultProperty);
  const [method, setMethod] = useState<ExpenseMethod>(existing?.method ?? (isStaff ? 'staffCash' : 'mada'));
  const [paidBy, setPaidBy] = useState<string>(existing?.paidByStaffId ?? (isStaff ? staffId ?? 'me' : 'me'));
  const [note, setNote] = useState(existing?.note ?? '');
  const [assetId, setAssetId] = useState<string | undefined>(existing?.links?.assetId);
  const [projectId, setProjectId] = useState<string | undefined>(existing?.links?.projectId);
  const [errors, setErrors] = useState<{ amount?: string; date?: string }>({});
  const [duplicateOf, setDuplicateOf] = useState<Expense>();
  const [saving, setSaving] = useState(false);

  const pickStore = (s: Store | undefined) => {
    setStoreId(s?.id);
    if (s) {
      setStoreQuery(s.name);
      if (s.defaultCategoryId) setCategoryId(s.defaultCategoryId);
    }
  };
  const createStore = (name: string) => {
    const store: Store = {
      id: newId('st'),
      name,
      icon: labels.categoryIcon(categoryId),
      color: STORE_COLORS[stores.length % STORE_COLORS.length],
      defaultCategoryId: categoryId,
      vatNumber: qr && name === qr.seller ? qr.vatNumber : undefined,
    };
    put('stores', store, name);
    pickStore(store);
  };

  const activeStaff = staff.filter((s) => s.status === 'active' && (propertyId ? s.propertyIds.includes(propertyId) : true));
  const propertyAssets = assets.filter((a) => a.propertyId === propertyId && a.status !== 'wishlist');
  const propertyProjects = projects.filter((p) => p.propertyId === propertyId && p.status !== 'done');

  const save = async (force = false) => {
    const value = parseAmount(amount);
    const e: typeof errors = {};
    if (!(value > 0)) e.amount = t('invalidAmount');
    if (!isValidISODate(day)) e.date = t('invalidDate');
    setErrors(e);
    if (Object.keys(e).length) return;
    const draft = { id: existing?.id, date: day, amount: value, storeId, receipt: qr ? { qr } : existing?.receipt };
    const dup = findDuplicate(expenses, draft);
    if (dup && !force) {
      setDuplicateOf(dup);
      return;
    }
    setSaving(true);
    const fixed = note.trim() && note.trim() !== existing?.note ? await autocorrect(note.trim()) : { text: note.trim() };
    const staffPayer = paidBy !== 'me' ? staff.find((s) => s.id === paidBy) : isStaff ? me : undefined;
    const expense: Expense = {
      ...(existing ?? {}),
      id: existing?.id ?? newId('exp'),
      date: day,
      amount: value,
      vat: parseAmount(vat) > 0 ? parseAmount(vat) : undefined,
      storeId,
      categoryId,
      propertyId,
      method,
      paidByName: staffPayer ? staffPayer.name : isStaff ? myName : 'You',
      paidByStaffId: staffPayer?.id,
      note: fixed.text || undefined,
      noteOriginal: fixed.original ?? existing?.noteOriginal,
      status: existing?.status ?? (isStaff ? 'pending' : 'approved'),
      source: existing?.source ?? (qr ? 'qr' : 'manual'),
      receipt: qr ? { ...(existing?.receipt ?? {}), qr } : existing?.receipt,
      links: isStaff ? existing?.links : { ...(existing?.links ?? {}), assetId, projectId },
    };
    put('expenses', expense, `${labels.store(storeId)?.name ?? labels.category(categoryId)} · ${value}`);
    // Spending from a staff member's cash comes out of their balance.
    const linked = cash.find((c) => c.expenseId === expense.id);
    if (isStaff) {
      // Staff purchases come out of their cash when an Admin approves them.
    } else if (method === 'staffCash' && staffPayer && expense.status === 'approved') {
      put('cash', { id: linked?.id ?? newId('cash'), staffId: staffPayer.id, date: day, amount: -value, kind: 'expense', expenseId: expense.id });
    } else if (linked) {
      remove('cash', linked.id);
    }
    setSaving(false);
    router.back();
  };

  return (
    <Sheet
      title={existing ? t('editExpense') : t('newExpense')}
      footer={
        duplicateOf ? (
          <PrimaryButton label={t('saveAnyway')} onPress={() => save(true)} disabled={saving} />
        ) : (
          <PrimaryButton label={t('save')} onPress={() => save()} disabled={saving} />
        )
      }
    >
      {qr ? (
        <Note>{`${t('fromReceipt')}: ${qr.seller}${qr.vatNumber ? ` · ${t('vatNumber')} ${qr.vatNumber}` : ''}`}</Note>
      ) : null}
      <TextField nativeID="exp-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="decimal-pad" suffix={t('sar')} error={errors.amount} />
      <DateField nativeID="exp-date" label={t('date')} value={day} onChange={setDay} error={errors.date} />
      <StorePicker query={storeQuery} onQuery={setStoreQuery} selectedId={storeId} onSelect={pickStore} onCreate={createStore} />
      <View>
        <FieldLabel label={t('category')} />
        <ChoiceChips options={categories.map((c) => ({ value: c.id, label: labels.category(c.id), icon: c.icon }))} value={categoryId} onChange={setCategoryId} />
      </View>
      {properties.length > 1 ? (
        <View>
          <FieldLabel label={t('property')} />
          <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={setPropertyId} />
        </View>
      ) : null}
      <View>
        <FieldLabel label={t('method')} />
        <ChoiceChips options={EXPENSE_METHODS.map((m) => ({ value: m, label: t(`em_${m}`) }))} value={method} onChange={setMethod} />
      </View>
      {!isStaff ? (
        <View>
          <FieldLabel label={t('paidBy')} />
          <ChoiceChips options={[{ value: 'me', label: t('you') }, ...activeStaff.map((s) => ({ value: s.id, label: s.name }))]} value={paidBy} onChange={setPaidBy} />
        </View>
      ) : null}
      <View>
        <TextField nativeID="exp-note" label={t('note')} hint={t('optional')} value={note} onChangeText={setNote} />
        <CorrectedFrom original={existing?.noteOriginal} />
      </View>
      <TextField nativeID="exp-vat" label={t('vat')} hint={t('optional')} value={vat} onChangeText={setVat} keyboardType="decimal-pad" suffix={t('sar')} />
      {!isStaff && propertyAssets.length > 0 ? (
        <View>
          <FieldLabel label={`${t('linkTo')} ${t('asset')}`} hint={t('optional')} />
          <ChoiceChips options={propertyAssets.map((a) => ({ value: a.id, label: a.name }))} value={assetId ?? ''} onChange={(v) => setAssetId(v === assetId ? undefined : v)} />
        </View>
      ) : null}
      {!isStaff && propertyProjects.length > 0 ? (
        <View>
          <FieldLabel label={`${t('linkTo')} ${t('project')}`} hint={t('optional')} />
          <ChoiceChips options={propertyProjects.map((p) => ({ value: p.id, label: p.name }))} value={projectId ?? ''} onChange={(v) => setProjectId(v === projectId ? undefined : v)} />
        </View>
      ) : null}
      {duplicateOf ? (
        <Note tone="warning">
          {t('duplicateWarning', { store: labels.store(duplicateOf.storeId)?.name ?? '—', amount: money(duplicateOf.amount), date: date(duplicateOf.date) })}
        </Note>
      ) : null}
    </Sheet>
  );
}
