import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { View } from 'react-native';

import { ColorTile, CorrectedFrom, DeleteButton, KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { AppText, Badge, Divider, IconTile, PrimaryButton, Row, SecondaryButton } from '@/components/ui';
import { useLabels, useRole } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';

export default function ExpenseDetail() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, money, date } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const { isAdmin, staffId } = useRole();
  const expense = useStore((s) => s.expenses.find((e) => e.id === id));
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const cash = useStore((s) => s.cash);
  const projects = useStore((s) => s.projects);
  if (!expense) return <Redirect href="/expenses" />;
  const store = labels.store(expense.storeId);
  const canEdit = isAdmin || (expense.paidByStaffId === staffId && expense.status === 'pending');
  const asset = labels.asset(expense.links?.assetId);
  const project = projects.find((p) => p.id === expense.links?.projectId);

  const setStatus = (status: 'approved' | 'rejected') => {
    put('expenses', { ...expense, status }, `${store?.name ?? ''} · ${expense.amount}`);
    // An approved purchase paid from a worker's cash comes out of their balance.
    if (status === 'approved' && expense.method === 'staffCash' && expense.paidByStaffId && !cash.some((c) => c.expenseId === expense.id)) {
      put('cash', { id: newId('cash'), staffId: expense.paidByStaffId, date: expense.date, amount: -expense.amount, kind: 'expense', expenseId: expense.id });
    }
    router.back();
  };
  const del = () => {
    const linked = cash.find((c) => c.expenseId === expense.id);
    if (linked) remove('cash', linked.id);
    remove('expenses', expense.id, `${store?.name ?? ''} · ${expense.amount}`);
    router.back();
  };

  return (
    <Sheet
      title={store?.name ?? labels.category(expense.categoryId)}
      footer={
        isAdmin && expense.status === 'pending' ? (
          <Row gap={10}>
            <SecondaryButton label={t('reject')} tone="danger" onPress={() => setStatus('rejected')} style={{ flex: 1 }} />
            <PrimaryButton label={t('approve')} icon="check" onPress={() => setStatus('approved')} style={{ flex: 1 }} />
          </Row>
        ) : canEdit ? (
          <SecondaryButton label={t('edit')} icon="edit" onPress={() => router.replace(`/expenses/new?id=${expense.id}`)} />
        ) : undefined
      }
    >
      <View style={{ alignItems: 'center', gap: 8 }}>
        {store ? <ColorTile icon={store.icon} color={store.color} size={64} /> : <IconTile icon={labels.categoryIcon(expense.categoryId)} size={64} />}
        <AppText variant="display" tabular>
          {money(expense.amount)}
        </AppText>
        <Badge label={t(`status_${expense.status}`)} tone={expense.status === 'approved' ? 'success' : expense.status === 'pending' ? 'warning' : 'danger'} />
      </View>
      <View>
        <KeyValue label={t('date')} value={date(expense.date)} />
        <KeyValue label={t('category')} value={labels.category(expense.categoryId)} />
        <KeyValue label={t('property')} value={labels.property(expense.propertyId)} />
        <KeyValue label={t('method')} value={t(`em_${expense.method}`)} />
        <KeyValue label={t('paidBy')} value={expense.paidByName === 'You' ? t('you') : expense.paidByName} />
        {expense.vat ? <KeyValue label={t('vat')} value={money(expense.vat)} /> : null}
        {asset ? <KeyValue label={t('asset')} value={asset.name} /> : null}
        {project ? <KeyValue label={t('project')} value={project.name} /> : null}
      </View>
      {expense.note ? (
        <View style={{ gap: 4 }}>
          <AppText variant="subStrong">{t('note')}</AppText>
          <AppText variant="body">{expense.note}</AppText>
          <CorrectedFrom original={expense.noteOriginal} />
        </View>
      ) : null}
      {expense.receipt?.qr ? (
        <>
          <Divider />
          <AppText variant="subStrong">{t('fromReceipt')}</AppText>
          <KeyValue label={t('seller')} value={expense.receipt.qr.seller} />
          <KeyValue label={t('vatNumber')} value={expense.receipt.qr.vatNumber} />
          <KeyValue label={t('total')} value={money(expense.receipt.qr.total)} />
        </>
      ) : null}
      {canEdit ? <DeleteButton onDelete={del} /> : null}
    </Sheet>
  );
}
