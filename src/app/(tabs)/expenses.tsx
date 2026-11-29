import { useRouter } from 'expo-router';
import { useMemo, useState } from 'react';
import { ScrollView, View } from 'react-native';

import { Icon } from '@/components/Icon';
import { Bars, CHART_COLORS, Card, ColorTile, Donut, ShareBar } from '@/components/more-ui';
import { PropertyButton } from '@/components/PropertySwitcher';
import { AppText, Badge, ChoiceChips, EmptyState, IconTile, ListRow, Note, Pad, PrimaryButton, Row, RoundButton, Screen, SecondaryButton, SectionHeader, Tap, UnderlineTabs } from '@/components/ui';
import { useAllData, useLabels, useRole } from '@/data/hooks';
import { atProperty, useStore } from '@/data/store';
import type { Expense } from '@/data/types';
import { useI18n } from '@/i18n';
import { addMonths, currentMonthKey, daysBetween, todayISO, type MonthKey } from '@/lib/dates';
import { budgetStatus, cashBalance, counted, expensesCSV, groupBy, inMonth, isUnusual, monthlyCost, monthlyTotals, statementsFor, total, unpaidStatements } from '@/lib/expenses';
import { isEmbeddedPreview } from '@/lib/env';
import { shareTextFile } from '@/lib/shareFile';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS, SCREEN_PADDING } from '@/theme/tokens';

type Segment = 'overview' | 'bills' | 'subscriptions' | 'cash' | 'stores';

const BILL_ICON = { electricity: 'bolt', water: 'droplet', internet: 'wifi', mobile: 'phone', gas: 'fuel', rent: 'home', other: 'receipt' } as const;

export default function ExpensesScreen() {
  const { isStaff } = useRole();
  return isStaff ? <MyExpenses /> : <AdminExpenses />;
}

/* ---------------- Admin ---------------- */

function AdminExpenses() {
  const { t } = useI18n();
  const router = useRouter();
  const [segment, setSegment] = useState<Segment>('overview');
  return (
    <Screen>
      <Pad style={{ paddingTop: 8, paddingBottom: 10 }}>
        <Row style={{ justifyContent: 'space-between', flexWrap: 'wrap' }} gap={10}>
          <AppText variant="title">{t('tabExpenses')}</AppText>
          <Row gap={8}>
            <PropertyButton />
            <RoundButton icon="scan" label={t('scanReceipt')} variant="outline" onPress={() => router.push('/expenses/scan')} />
            <RoundButton icon="plus" label={t('addExpense')} variant="outline" onPress={() => router.push('/expenses/new')} />
          </Row>
        </Row>
      </Pad>
      <View style={{ marginTop: 4 }}>
        <UnderlineTabs<Segment>
          value={segment}
          onChange={setSegment}
          items={[
            { value: 'overview', label: t('segOverview'), icon: 'pie' },
            { value: 'bills', label: t('segBills'), icon: 'bolt' },
            { value: 'subscriptions', label: t('segSubscriptions'), icon: 'repeat' },
            { value: 'cash', label: t('segCash'), icon: 'wallet' },
            { value: 'stores', label: t('segStores'), icon: 'cart' },
          ]}
        />
      </View>
      {segment === 'overview' ? <Overview /> : null}
      {segment === 'bills' ? <BillsSegment /> : null}
      {segment === 'subscriptions' ? <SubscriptionsSegment /> : null}
      {segment === 'cash' ? <CashSegment /> : null}
      {segment === 'stores' ? <StoresSegment /> : null}
    </Screen>
  );
}

function Overview() {
  const i18n = useI18n();
  const { t, money, month: monthName, percent, plural, dayMonth } = i18n;
  const { colors } = useTheme();
  const router = useRouter();
  const data = useAllData();
  const labels = useLabels();
  const active = useStore((s) => s.activeProperty);
  const [month, setMonth] = useState<MonthKey>(currentMonthKey());
  const [withSalaries, setWithSalaries] = useState(false);
  const thisMonth = currentMonthKey();

  const scoped = useMemo(() => data.expenses.filter((e) => atProperty(e, active)), [data.expenses, active]);
  const approved = counted(scoped);
  const monthExpenses = inMonth(approved, month);
  const pending = scoped.filter((e) => e.status === 'pending');
  const salaries = data.payments
    .filter((p) => p.month === month)
    .filter((p) => {
      const s = data.staff.find((x) => x.id === p.staffId);
      return !!s && (active === 'all' || s.mainPropertyId === active);
    })
    .reduce((sum, p) => sum + p.amount, 0);
  const spent = total(monthExpenses) + (withSalaries ? salaries : 0);
  const lastSpent = total(inMonth(approved, addMonths(month, -1)));
  const change = lastSpent > 0 ? (spent - (withSalaries ? salaries : 0) - lastSpent) / lastSpent : 0;

  const byCategory = groupBy(monthExpenses, (e) => e.categoryId);
  const slices = [
    ...byCategory.map((s, i) => ({ key: s.key, label: labels.category(s.key), amount: s.amount, color: CHART_COLORS[i % CHART_COLORS.length], icon: labels.categoryIcon(s.key) })),
    ...(withSalaries && salaries > 0 ? [{ key: 'salaries', label: t('salariesLabel'), amount: salaries, color: '#7A8794', icon: 'users' }] : []),
  ].sort((a, b) => b.amount - a.amount);
  const byStore = groupBy(monthExpenses.filter((e) => e.storeId), (e) => e.storeId).slice(0, 8);
  const byPerson = groupBy(monthExpenses, (e) => e.paidByName);
  const byProp = groupBy(monthExpenses, (e) => e.propertyId);
  const trend = monthlyTotals(approved, month, 6);
  const budgets = budgetStatus(data.budgets, scoped, month);
  const recent = [...monthExpenses, ...pending.filter((e) => e.date.startsWith(month))].sort((a, b) => b.date.localeCompare(a.date)).slice(0, 25);

  const exportMonth = () => {
    const csv = expensesCSV(data, inMonth(scoped, month), { property: labels.property, category: labels.category });
    shareTextFile(`expenses-${month}.csv`, 'text/csv', csv);
  };

  return (
    <Pad>
      <Row style={{ justifyContent: 'space-between', marginTop: 16 }}>
        <RoundButton icon="chevronLeft" label="‹" onPress={() => setMonth(addMonths(month, -1))} variant="outline" size={34} />
        <AppText variant="bodyStrong">{monthName(month)}</AppText>
        <RoundButton icon="chevronRight" label="›" onPress={() => month < thisMonth && setMonth(addMonths(month, 1))} variant="outline" size={34} />
      </Row>

      <View style={{ alignItems: 'center', marginTop: 16, gap: 4 }}>
        <AppText variant="sub" color="muted">
          {t('spentIn', { month: monthName(month, 'long', false) })}
        </AppText>
        <AppText variant="display" tabular>
          {money(spent)}
        </AppText>
        {lastSpent > 0 ? <Badge label={t('vsLastMonth', { pct: percent(change) })} tone={change > 0.1 ? 'warning' : 'success'} /> : null}
      </View>

      <Row gap={10} style={{ marginTop: 16 }}>
        <PrimaryButton label={t('addExpense')} icon="plus" onPress={() => router.push('/expenses/new')} style={{ flex: 1 }} />
        <SecondaryButton label={t('scanReceipt')} icon="scan" onPress={() => router.push('/expenses/scan')} style={{ flex: 1 }} />
      </Row>

      {pending.length > 0 ? (
        <View style={{ marginTop: 16 }}>
          <Card soft onPress={() => router.push(`/expenses/${pending[0].id}`)}>
            <Row gap={12}>
              <IconTile icon="clock" tone="warning" />
              <View style={{ flex: 1 }}>
                <AppText variant="bodyStrong">{plural('pendingApprovals', pending.length)}</AppText>
                <AppText variant="sub" color="muted">{`${pending[0].paidByName} · ${money(pending[0].amount)}`}</AppText>
              </View>
              <Icon name="chevronRight" size={18} color={colors.muted} />
            </Row>
          </Card>
        </View>
      ) : null}

      <SectionHeader title={t('byCategory')} />
      <ChoiceChips options={[{ value: 'on', label: t('includeSalaries'), icon: 'users' }]} value={withSalaries ? ['on'] : []} onChange={() => setWithSalaries(!withSalaries)} />
      {slices.length === 0 ? (
        <EmptyState icon="receipt" title={t('noExpenses')} body="" />
      ) : (
        <View style={{ alignItems: 'center', marginTop: 12 }}>
          <Donut slices={slices.map((s) => ({ value: s.amount, color: s.color }))} size={170} centerTop={money(spent)} centerBottom={monthName(month, 'short', false)} />
        </View>
      )}
      <View style={{ marginTop: 8 }}>
        {slices.map((s, i) => (
          <View key={s.key} style={{ paddingVertical: 8, gap: 6, borderTopWidth: i > 0 ? 1 : 0, borderTopColor: colors.line }}>
            <Row style={{ justifyContent: 'space-between' }} gap={10}>
              <Row gap={10} style={{ flex: 1 }}>
                <View style={{ width: 10, height: 10, borderRadius: 5, backgroundColor: s.color }} />
                <AppText variant="subStrong" numberOfLines={1} style={{ flexShrink: 1 }}>
                  {s.label}
                </AppText>
              </Row>
              <AppText variant="subStrong" tabular>{`${money(s.amount)} · ${Math.round((s.amount / (spent || 1)) * 100)}%`}</AppText>
            </Row>
            <ShareBar fraction={s.amount / (slices[0]?.amount || 1)} color={s.color} />
          </View>
        ))}
      </View>

      {budgets.length > 0 ? (
        <>
          <SectionHeader title={t('budgets')} action={t('editBudgets')} onAction={() => router.push('/expenses/budgets')} />
          {budgets.map((b, i) => (
            <View key={b.budget.id} style={{ paddingVertical: 10, gap: 6, borderTopWidth: i > 0 ? 1 : 0, borderTopColor: colors.line }}>
              <Row style={{ justifyContent: 'space-between' }}>
                <AppText variant="subStrong">{labels.category(b.budget.categoryId)}</AppText>
                <AppText variant="sub" color={b.level === 'over' ? 'danger' : b.level === 'warning' ? 'warning' : 'muted'} tabular>
                  {b.level === 'over' ? t('budgetOver', { amount: money(b.spent - b.budget.monthlyLimit) }) : t('budgetLeft', { amount: money(b.budget.monthlyLimit - b.spent) })}
                </AppText>
              </Row>
              <ShareBar fraction={b.fraction} color={b.level === 'over' ? colors.danger : b.level === 'warning' ? colors.warning : colors.success} />
              <AppText variant="caption" color="muted" weight={400} tabular>
                {t('ofBudget', { spent: money(b.spent), budget: money(b.budget.monthlyLimit) })}
              </AppText>
            </View>
          ))}
        </>
      ) : (
        <SectionHeader title={t('budgets')} action={t('editBudgets')} onAction={() => router.push('/expenses/budgets')} />
      )}

      {byStore.length > 0 ? (
        <>
          <SectionHeader title={t('topStores')} />
          <ScrollView horizontal showsHorizontalScrollIndicator={false} style={{ marginHorizontal: -SCREEN_PADDING }} contentContainerStyle={{ paddingHorizontal: SCREEN_PADDING, gap: 12 }}>
            {byStore.map((s) => {
              const store = labels.store(s.key);
              if (!store) return null;
              return (
                <Tap key={s.key} onPress={() => router.push(`/stores/${store.id}`)} style={{ width: 96, alignItems: 'center', gap: 6 }} accessibilityLabel={store.name}>
                  <ColorTile icon={store.icon} color={store.color} size={56} />
                  <AppText variant="caption" align="center" numberOfLines={1}>
                    {store.name}
                  </AppText>
                  <AppText variant="caption" color="muted" weight={500} tabular>
                    {money(s.amount)}
                  </AppText>
                </Tap>
              );
            })}
          </ScrollView>
        </>
      ) : null}

      {byPerson.length > 1 ? (
        <>
          <SectionHeader title={t('byPerson')} />
          {byPerson.map((p, i) => (
            <ListRow key={p.key} divider={i > 0} left={<IconTile icon="user" />} title={p.key === 'You' ? t('you') : p.key} subtitle={`${p.count}×`} right={<AppText variant="bodyStrong" tabular>{money(p.amount)}</AppText>} />
          ))}
        </>
      ) : null}

      {active === 'all' && byProp.length > 1 ? (
        <>
          <SectionHeader title={t('byProperty')} />
          {byProp.map((p, i) => (
            <ListRow key={p.key} divider={i > 0} left={<IconTile icon="home" />} title={labels.property(p.key)} right={<AppText variant="bodyStrong" tabular>{money(p.amount)}</AppText>} />
          ))}
        </>
      ) : null}

      <SectionHeader title={t('last6Months')} />
      <Bars data={trend.map((x) => ({ label: monthName(x.month, 'short', false), value: x.amount }))} />

      <SectionHeader title={t('recent')} />
      {recent.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noExpenses')}
        </AppText>
      ) : (
        recent.map((e, i) => <ExpenseRow key={e.id} e={e} divider={i > 0} onPress={() => router.push(`/expenses/${e.id}`)} dateLabel={dayMonth(e.date)} />)
      )}

      {!isEmbeddedPreview() ? (
        <>
          <SecondaryButton label={t('exportCSV')} icon="download" onPress={exportMonth} style={{ marginTop: 20 }} />
          <AppText variant="caption" color="muted" align="center" weight={400} style={{ marginTop: 6 }}>
            {t('exportNote')}
          </AppText>
        </>
      ) : null}
    </Pad>
  );
}

export function ExpenseRow({ e, divider, onPress, dateLabel }: { e: Expense; divider?: boolean; onPress?: () => void; dateLabel: string }) {
  const { t, money } = useI18n();
  const labels = useLabels();
  const store = labels.store(e.storeId);
  return (
    <ListRow
      divider={divider}
      onPress={onPress}
      left={store ? <ColorTile icon={store.icon} color={store.color} /> : <IconTile icon={labels.categoryIcon(e.categoryId)} />}
      title={store?.name ?? e.note ?? labels.category(e.categoryId)}
      subtitle={[dateLabel, labels.category(e.categoryId), e.paidByName === 'You' ? null : e.paidByName].filter(Boolean).join(' · ')}
      right={
        <View style={{ alignItems: 'flex-end', gap: 4 }}>
          <AppText variant="bodyStrong" tabular>
            {money(e.amount)}
          </AppText>
          {e.status !== 'approved' ? <Badge label={t(`status_${e.status}`)} tone={e.status === 'pending' ? 'warning' : 'danger'} /> : null}
        </View>
      }
    />
  );
}

function BillsSegment() {
  const { t, money, date, month: monthName } = useI18n();
  const router = useRouter();
  const data = useAllData();
  const labels = useLabels();
  const active = useStore((s) => s.activeProperty);
  const today = todayISO();
  const bills = data.bills.filter((b) => atProperty(b, active));
  const billIds = new Set(bills.map((b) => b.id));
  const due = unpaidStatements(data.billStatements.filter((s) => billIds.has(s.billId)));
  return (
    <Pad>
      <SectionHeader title={t('billsDue')} />
      {due.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('allClearBody')}
        </AppText>
      ) : (
        due.map((s, i) => {
          const bill = data.bills.find((b) => b.id === s.billId);
          const days = daysBetween(today, s.dueDate);
          return (
            <ListRow
              key={s.id}
              divider={i > 0}
              left={<IconTile icon={BILL_ICON[bill?.kind ?? 'other']} tone={days < 0 ? 'danger' : days <= 7 ? 'warning' : 'neutral'} />}
              title={`${bill?.name ?? ''} · ${labels.property(bill?.propertyId)}`}
              subtitle={`${monthName(s.month)} · ${t('dueOn', { date: date(s.dueDate) })}`}
              right={<AppText variant="bodyStrong" tabular>{money(s.amount)}</AppText>}
              onPress={() => router.push(`/bills/${s.billId}`)}
            />
          );
        })
      )}
      <SectionHeader title={t('allBills')} />
      {bills.map((b, i) => {
        const history = statementsFor(data.billStatements, b.id);
        const last = history[history.length - 1];
        return (
          <ListRow
            key={b.id}
            divider={i > 0}
            left={<IconTile icon={BILL_ICON[b.kind]} />}
            title={b.name}
            subtitle={[labels.property(b.propertyId), b.provider].filter(Boolean).join(' · ')}
            right={
              last ? (
                <View style={{ alignItems: 'flex-end', gap: 4 }}>
                  <AppText variant="bodyStrong" tabular>
                    {money(last.amount)}
                  </AppText>
                  {isUnusual(last, history) ? <Badge label="!" tone="danger" icon="alert" /> : null}
                </View>
              ) : undefined
            }
            chevron
            onPress={() => router.push(`/bills/${b.id}`)}
          />
        );
      })}
      <PrimaryButton label={t('addBill')} icon="plus" onPress={() => router.push('/bills/new')} style={{ marginTop: 16 }} />
    </Pad>
  );
}

function SubscriptionsSegment() {
  const { t, money, date } = useI18n();
  const router = useRouter();
  const subs = useStore((s) => s.subscriptions);
  const today = todayISO();
  const activeSubs = subs.filter((s) => s.active).sort((a, b) => a.nextRenewal.localeCompare(b.nextRenewal));
  const monthlyTotal = activeSubs.reduce((sum, s) => sum + monthlyCost(s), 0);
  return (
    <Pad>
      <View style={{ marginTop: 16 }}>
        <Card soft>
          <AppText variant="caption" color="muted" weight={500}>
            {t('segSubscriptions')}
          </AppText>
          <AppText variant="h2" tabular>
            {t('perMonthTotal', { amount: money(monthlyTotal) })}
          </AppText>
        </Card>
      </View>
      <View style={{ marginTop: 8 }}>
        {[...activeSubs, ...subs.filter((s) => !s.active)].map((s, i) => {
          const days = daysBetween(today, s.nextRenewal);
          return (
            <ListRow
              key={s.id}
              divider={i > 0}
              left={<IconTile icon="repeat" tone={!s.active ? 'neutral' : days <= 3 ? 'warning' : 'neutral'} />}
              title={s.name}
              subtitle={`${money(s.amount)} · ${s.cycle === 'monthly' ? t('monthly') : t('yearly')}${s.active ? '' : ` · ${t('pausedLabel')}`}`}
              right={s.active ? <Badge label={t('renewsOn', { date: date(s.nextRenewal) })} tone={days <= 3 ? 'warning' : 'neutral'} /> : undefined}
              onPress={() => router.push(`/subscriptions/${s.id}`)}
            />
          );
        })}
      </View>
      <PrimaryButton label={t('addSubscription')} icon="plus" onPress={() => router.push('/subscriptions/new')} style={{ marginTop: 16 }} />
    </Pad>
  );
}

function CashSegment() {
  const { t, money, date } = useI18n();
  const router = useRouter();
  const staff = useStore((s) => s.staff);
  const cash = useStore((s) => s.cash);
  const withCash = staff.filter((s) => s.status === 'active');
  return (
    <Pad>
      <View style={{ marginTop: 8 }}>
        {withCash.map((s, i) => {
          const bal = cashBalance(cash, s.id);
          const last = cash.filter((c) => c.staffId === s.id).sort((a, b) => b.date.localeCompare(a.date))[0];
          return (
            <ListRow
              key={s.id}
              divider={i > 0}
              left={<IconTile icon="wallet" tone={last && bal < 150 ? 'warning' : 'neutral'} />}
              title={s.name}
              subtitle={last ? `${t(`cash_${last.kind}`)} · ${date(last.date)}` : t('cashNone')}
              right={
                <View style={{ alignItems: 'flex-end', gap: 4 }}>
                  <AppText variant="bodyStrong" tabular>
                    {money(bal)}
                  </AppText>
                  {last && bal < 150 ? <Badge label={t('cashLow')} tone="warning" /> : null}
                </View>
              }
              chevron
              onPress={() => router.push(`/cash/${s.id}`)}
            />
          );
        })}
      </View>
    </Pad>
  );
}

function StoresSegment() {
  const { t, money } = useI18n();
  const router = useRouter();
  const stores = useStore((s) => s.stores);
  const expenses = useStore((s) => s.expenses);
  const labels = useLabels();
  const stats = new Map(groupBy(counted(expenses), (e) => e.storeId).map((s) => [s.key, s]));
  const sorted = [...stores].sort((a, b) => (stats.get(b.id)?.amount ?? 0) - (stats.get(a.id)?.amount ?? 0));
  return (
    <Pad>
      <View style={{ marginTop: 8 }}>
        {sorted.map((s, i) => {
          const st = stats.get(s.id);
          return (
            <ListRow
              key={s.id}
              divider={i > 0}
              left={<ColorTile icon={s.icon} color={s.color} />}
              title={s.name}
              subtitle={[s.defaultCategoryId ? labels.category(s.defaultCategoryId) : null, st ? t('storeStats', { amount: money(st.amount), count: st.count }) : null].filter(Boolean).join(' · ')}
              chevron
              onPress={() => router.push(`/stores/${s.id}`)}
            />
          );
        })}
      </View>
      <PrimaryButton label={t('newStore')} icon="plus" onPress={() => router.push('/stores/new')} style={{ marginTop: 16 }} />
    </Pad>
  );
}

/* ---------------- Staff ---------------- */

function MyExpenses() {
  const { t, money, dayMonth } = useI18n();
  const router = useRouter();
  const { staffId } = useRole();
  const expenses = useStore((s) => s.expenses);
  const cash = useStore((s) => s.cash);
  const mine = expenses.filter((e) => e.paidByStaffId === staffId).sort((a, b) => b.date.localeCompare(a.date));
  return (
    <Screen>
      <Pad style={{ paddingTop: 8 }}>
        <AppText variant="title">{t('myExpenses')}</AppText>
        <View style={{ marginTop: 16 }}>
          <Card soft>
            <AppText variant="caption" color="muted" weight={500}>
              {t('myCash')}
            </AppText>
            <AppText variant="h2" tabular>
              {money(staffId ? cashBalance(cash, staffId) : 0)}
            </AppText>
          </Card>
        </View>
        <Row gap={10} style={{ marginTop: 16 }}>
          <PrimaryButton label={t('logPurchase')} icon="plus" onPress={() => router.push('/expenses/new')} style={{ flex: 1 }} />
          <SecondaryButton label={t('scanReceipt')} icon="scan" onPress={() => router.push('/expenses/scan')} style={{ flex: 1 }} />
        </Row>
        <SectionHeader title={t('recent')} />
        {mine.length === 0 ? (
          <AppText variant="sub" color="muted">
            {t('noExpenses')}
          </AppText>
        ) : (
          mine.map((e, i) => <ExpenseRow key={e.id} e={e} divider={i > 0} dateLabel={dayMonth(e.date)} onPress={() => router.push(`/expenses/${e.id}`)} />)
        )}
      </Pad>
    </Screen>
  );
}

