import { LinearGradient } from 'expo-linear-gradient';
import { useRouter } from 'expo-router';
import { ScrollView, View } from 'react-native';

import { Icon } from '@/components/Icon';
import { Card } from '@/components/more-ui';
import { PropertyButton } from '@/components/PropertySwitcher';
import { assetDateText, expiryText, toneForDays } from '@/components/status';
import { TaskList } from '@/components/TaskList';
import { AppText, Avatar, Badge, IconTile, ListRow, Pad, Row, RoundButton, Screen, SectionHeader, Tap } from '@/components/ui';
import { useAllData, useHouseholdName, useLabels, useRole } from '@/data/hooks';
import { atProperty, inProperty, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { assetDates, jobLevel } from '@/lib/assets';
import { currentMonthKey, daysBetween, todayISO } from '@/lib/dates';
import { budgetStatus, cashBalance, counted, inMonth, total, unpaidStatements } from '@/lib/expenses';
import { buildAlerts, groupSalaryAlerts, isMonthPaid, salaryForMonth, totalLoanBalance } from '@/lib/payroll';
import { leaveOverlaps, onLeave, tasksForDay } from '@/lib/staffExtras';
import { useTheme } from '@/theme/ThemeProvider';
import { PHOTO_GRADIENTS, RADIUS, SCREEN_PADDING } from '@/theme/tokens';

type Tone = 'danger' | 'warning' | 'neutral' | 'success';

/** Order: tier 0 (people and pay) before tier 1 (cars, bills, maintenance) before tier 2 (everything else); soonest first within a tier. */
const tier = (level: number, days: number) => level * 2000 + Math.max(-999, Math.min(999, days));
type AlertCard = { key: string; title: string; line: string; badge: string; tone: Tone; icon: string; hue: number; sort: number; go: string };

export default function HomeScreen() {
  const { isStaff } = useRole();
  return isStaff ? <StaffHome /> : <AdminHome />;
}

function greeting(t: (k: 'greetMorning' | 'greetAfternoon' | 'greetEvening') => string) {
  const hour = new Date().getHours();
  return hour < 12 ? t('greetMorning') : hour < 17 ? t('greetAfternoon') : t('greetEvening');
}

function AdminHome() {
  const i18n = useI18n();
  const { t, money, month, plural, date } = i18n;
  const { colors } = useTheme();
  const router = useRouter();
  const data = useAllData();
  const labels = useLabels();
  const active = useStore((s) => s.activeProperty);
  const email = useStore((s) => s.session.email ?? '');
  const name = useStore((s) => s.session.name ?? '');
  const householdName = useHouseholdName();
  const today = todayISO();
  const thisMonth = currentMonthKey();
  const go = (p: string) => router.push(p as never);
  const nameOf = (id: string) => data.staff.find((s) => s.id === id)?.name ?? '';

  const cards: AlertCard[] = [];
  // Staff: unpaid salaries, iqama, passport, contract.
  const staffAlerts = buildAlerts(data, today, (s) => inProperty(s, active));
  // One card per person, however many months are unpaid.
  for (const g of groupSalaryAlerts(staffAlerts)) {
    const first = g.months[0];
    const line =
      g.months.length === 1
        ? `${t('alertSalary', { month: month(first, 'long', first.slice(0, 4) !== thisMonth.slice(0, 4)) })} · ${money(g.amount)}`
        : `${plural('monthsUnpaid', g.months.length)} · ${money(g.amount)}`;
    cards.push({ key: `sal-${g.staffId}`, title: nameOf(g.staffId), line, badge: t('unpaid'), tone: 'danger', icon: 'wallet', hue: 3, sort: first < thisMonth ? -999 : -500, go: `/staff/${g.staffId}` });
  }
  for (const a of staffAlerts) {
    if (a.kind === 'salary') {
      continue;
    } else {
      const label = a.kind === 'iqama' ? t('alertIqama') : a.kind === 'passport' ? t('alertPassport') : t('alertContract');
      cards.push({ key: `${a.kind}-${a.staffId}`, title: nameOf(a.staffId), line: label, badge: expiryText(i18n, a.days, a.date, a.kind === 'contract' ? 'contract' : 'document'), tone: toneForDays(a.days) === 'success' ? 'neutral' : (toneForDays(a.days) as Tone), icon: a.kind === 'iqama' ? 'idCard' : a.kind === 'passport' ? 'passport' : 'doc', hue: 0, sort: tier(0, a.days), go: `/staff/${a.staffId}` });
    }
  }
  // Maintenance due within two weeks.
  for (const j of data.jobs.filter((x) => atProperty(x, active))) {
    const level = jobLevel(j, today);
    if ((level === 'overdue' || level === 'soon') && j.nextDue) {
      const days = daysBetween(today, j.nextDue);
      cards.push({ key: `job-${j.id}`, title: j.title, line: t('alertMaintenance'), badge: days < 0 ? plural('overdueDays', -days) : days === 0 ? t('dueToday') : plural('dueInDays', days), tone: level === 'overdue' ? 'danger' : 'warning', icon: 'wrench', hue: 6, sort: tier(1, days), go: `/maintenance/${j.id}` });
    }
  }
  // Bills due within a week.
  const bills = data.bills.filter((b) => atProperty(b, active));
  for (const s of unpaidStatements(data.billStatements.filter((x) => bills.some((b) => b.id === x.billId)))) {
    const days = daysBetween(today, s.dueDate);
    if (days > 7) continue;
    const bill = bills.find((b) => b.id === s.billId);
    cards.push({ key: `bill-${s.id}`, title: t('alertBill', { name: bill?.name ?? '' }), line: `${money(s.amount)} · ${t('dueOn', { date: date(s.dueDate) })}`, badge: days < 0 ? plural('overdueDays', -days) : plural('dueInDays', Math.max(days, 1)), tone: days < 0 ? 'danger' : 'warning', icon: 'bolt', hue: 5, sort: tier(1, days), go: `/bills/${s.billId}` });
  }
  // Subscriptions renewing within 3 days.
  for (const sub of data.subscriptions.filter((s) => s.active)) {
    const days = daysBetween(today, sub.nextRenewal);
    if (days <= 3) cards.push({ key: `sub-${sub.id}`, title: sub.name, line: `${t('alertSubscription')} · ${money(sub.amount)}`, badge: t('renewsOn', { date: date(sub.nextRenewal) }), tone: 'neutral', icon: 'repeat', hue: 4, sort: tier(2, days), go: `/subscriptions/${sub.id}` });
  }
  // Car papers, oil and warranties within 30 days.
  for (const a of data.assets.filter((x) => atProperty(x, active))) {
    for (const d of assetDates(a, today)) {
      // An expired warranty is information, not a task.
      if (d.days > 30 || (d.kind === 'warranty' && d.days < 0)) continue;
      cards.push({ key: `as-${a.id}-${d.kind}`, title: a.name, line: t(`date_${d.kind}`), badge: assetDateText(i18n, d.kind, d.days, d.date), tone: toneForDays(d.days) === 'success' ? 'neutral' : (toneForDays(d.days) as Tone), icon: d.kind === 'warranty' ? 'shield' : d.kind === 'oil' ? 'droplet' : 'car', hue: 1, sort: tier(d.kind === 'warranty' ? 2 : 1, d.days), go: `/assets/${a.id}` });
    }
  }
  const pending = data.expenses.filter((e) => e.status === 'pending' && atProperty(e, active));
  if (pending.length) cards.push({ key: 'pending', title: t('tabExpenses'), line: pending[0].paidByName, badge: plural('pendingApprovals', pending.length), tone: 'warning', icon: 'receipt', hue: 7, sort: tier(1, 0), go: `/expenses/${pending[0].id}` });
  const reports = data.reports.filter((r) => r.status === 'new' && atProperty(r, active));
  if (reports.length) cards.push({ key: 'reports', title: reports[0].description, line: t('reportedBy', { name: reports[0].reportedByName }), badge: plural('reportsWaiting', reports.length), tone: 'warning', icon: 'alert', hue: 2, sort: tier(0, 0), go: '/maintenance?tab=reports' });
  const low = data.inventory.filter((i) => atProperty(i, active) && i.quantity <= i.lowAt);
  if (low.length) cards.push({ key: 'low', title: t('shoppingAndStock'), line: low.slice(0, 3).map((i) => i.name).join(', '), badge: plural('alertLowStock', low.length), tone: 'neutral', icon: 'cart', hue: 6, sort: tier(2, 0), go: '/shopping' });
  for (const o of leaveOverlaps(data.leaves, today).slice(0, 2)) {
    cards.push({ key: `ov-${o.a.id}-${o.b.id}`, title: `${nameOf(o.a.staffId)} · ${nameOf(o.b.staffId)}`, line: `${date(o.start)} – ${date(o.end)}`, badge: t('alertOverlap'), tone: 'warning', icon: 'calendar', hue: 4, sort: tier(1, daysBetween(today, o.start)), go: '/staff/calendar' });
  }
  cards.sort((a, b) => a.sort - b.sort);

  const staffHere = data.staff.filter((s) => s.status === 'active' && inProperty(s, active));
  const payroll = staffHere.reduce((sum, s) => sum + salaryForMonth(s, thisMonth), 0);
  const paidCount = staffHere.filter((s) => isMonthPaid(s, data.payments, thisMonth)).length;
  const loans = staffHere.reduce((sum, s) => sum + totalLoanBalance(data.loans, data.payments, s.id), 0);
  const scopedExpenses = data.expenses.filter((e) => atProperty(e, active));
  const spent = total(counted(inMonth(scopedExpenses, thisMonth)));
  const atRisk = budgetStatus(data.budgets, scopedExpenses, thisMonth).filter((b) => b.level !== 'ok');
  const offToday = staffHere.filter((s) => onLeave(data.leaves, s.id, today));

  return (
    <Screen>
      <Pad style={{ paddingTop: 8, paddingBottom: 14 }}>
        <Row style={{ justifyContent: 'space-between' }} align="flex-start">
          <View style={{ flex: 1, gap: 2 }}>
            <AppText variant="sub" color="muted">
              {greeting(t)}
            </AppText>
            <AppText variant="title">{householdName}</AppText>
          </View>
          <Row gap={10}>
            <PropertyButton />
            <Tap onPress={() => router.navigate('/more')} accessibilityLabel={t('tabMore')}>
              <Avatar name={name || email.split('@')[0] || 'Me'} hue={5} size={42} />
            </Tap>
          </Row>
        </Row>
      </Pad>

      <Pad>
        <SectionHeader title={t('needsAttention')} />
      </Pad>
      {cards.length === 0 ? (
        <Pad>
          <View style={{ borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, padding: 16 }}>
            <ListRow left={<IconTile icon="check" tone="success" />} title={t('allClearTitle')} subtitle={t('allClearBody')} />
          </View>
        </Pad>
      ) : (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: SCREEN_PADDING, gap: 14 }}>
          {cards.map((c) => {
            const [g1, g2] = PHOTO_GRADIENTS[c.hue % PHOTO_GRADIENTS.length];
            return (
              <Tap key={c.key} onPress={() => go(c.go)} accessibilityLabel={c.title} style={{ width: 230 }}>
                <LinearGradient colors={[g1, g2]} start={{ x: 0.2, y: 0 }} end={{ x: 0.8, y: 1 }} style={{ height: 150, borderRadius: RADIUS.photo, alignItems: 'center', justifyContent: 'center' }}>
                  <Icon name={c.icon} size={52} color="rgba(255,255,255,0.92)" strokeWidth={1.3} />
                  <View style={{ position: 'absolute', top: 10, start: 10, maxWidth: 210 }}>
                    <View style={{ backgroundColor: colors.badge, borderRadius: 999, paddingHorizontal: 10, paddingVertical: 4 }}>
                      <AppText variant="caption" weight={700} style={{ color: c.tone === 'danger' ? '#C62F2F' : c.tone === 'warning' ? '#9A5800' : colors.badgeInk }} numberOfLines={1}>
                        {c.badge}
                      </AppText>
                    </View>
                  </View>
                </LinearGradient>
                <View style={{ paddingTop: 8, gap: 1 }}>
                  <AppText variant="bodyStrong" numberOfLines={1}>
                    {c.title}
                  </AppText>
                  <AppText variant="sub" color="muted" numberOfLines={1}>
                    {c.line}
                  </AppText>
                </View>
              </Tap>
            );
          })}
        </ScrollView>
      )}

      <Pad>
        <SectionHeader title={t('thisMonth')} />
        <ListRow
          left={<IconTile icon="receipt" />}
          title={t('spendingThisMonth')}
          subtitle={atRisk.length ? atRisk.map((b) => `${labels.category(b.budget.categoryId)} ${Math.round(b.fraction * 100)}%`).join(' · ') : month(thisMonth)}
          right={<AppText variant="bodyStrong" tabular>{money(spent)}</AppText>}
          onPress={() => router.navigate('/expenses')}
        />
        <ListRow divider left={<IconTile icon="wallet" />} title={t('payrollThisMonth')} right={<AppText variant="bodyStrong" tabular>{money(payroll)}</AppText>} onPress={() => router.navigate('/staff')} />
        <ListRow
          divider
          left={<IconTile icon="check" />}
          title={t('salariesPaid')}
          right={<Badge label={t('paidOfTotal', { paid: paidCount, total: staffHere.length })} tone={paidCount === staffHere.length ? 'success' : 'warning'} />}
          onPress={() => router.navigate('/staff')}
        />
        <ListRow divider left={<IconTile icon="coins" />} title={t('loansOutstanding')} right={<AppText variant="bodyStrong" tabular>{money(loans)}</AppText>} onPress={() => router.navigate('/staff')} />
        {offToday.length ? (
          <ListRow divider left={<IconTile icon="plane" />} title={t('onLeaveToday')} subtitle={offToday.map((s) => s.name).join(', ')} chevron onPress={() => go('/staff/calendar')} />
        ) : null}

        <SectionHeader title={t('quickActions')} />
        <Row gap={18} style={{ flexWrap: 'wrap' }}>
          {[
            { icon: 'plus', label: t('addExpense'), go: '/expenses/new' },
            { icon: 'scan', label: t('scanReceipt'), go: '/expenses/scan' },
            { icon: 'alert', label: t('reportProblem'), go: '/reports/new' },
            { icon: 'cart', label: t('segShopping'), go: '/shopping' },
          ].map((a) => (
            <View key={a.go} style={{ alignItems: 'center', gap: 6, width: 72 }}>
              <RoundButton icon={a.icon as never} label={a.label} variant="soft" size={52} onPress={() => (a.go === '/shopping' ? router.navigate('/shopping') : go(a.go))} />
              <AppText variant="caption" align="center" numberOfLines={2}>
                {a.label}
              </AppText>
            </View>
          ))}
        </Row>
      </Pad>
    </Screen>
  );
}

function StaffHome() {
  const { t, money, date } = useI18n();
  const router = useRouter();
  const { me, staffId } = useRole();
  const tasks = useStore((s) => s.tasks);
  const cash = useStore((s) => s.cash);
  const leaves = useStore((s) => s.leaves);
  const today = todayISO();
  const mine = tasksForDay(tasks, today, staffId);
  const myLeave = leaves.filter((l) => l.staffId === staffId && l.end >= today).sort((a, b) => a.start.localeCompare(b.start));
  return (
    <Screen>
      <Pad style={{ paddingTop: 8, gap: 4 }}>
        <AppText variant="sub" color="muted">
          {greeting(t)}
        </AppText>
        <AppText variant="title">{t('staffHello', { name: me?.name.split(' ')[0] ?? '' })}</AppText>
      </Pad>
      <Pad>
        <SectionHeader title={t('myTasks')} />
        <TaskList tasks={mine} />
        <View style={{ marginTop: 20 }}>
          <Card soft onPress={() => router.navigate('/expenses')}>
            <AppText variant="caption" color="muted" weight={500}>
              {t('myCash')}
            </AppText>
            <AppText variant="h2" tabular>
              {money(staffId ? cashBalance(cash, staffId) : 0)}
            </AppText>
          </Card>
        </View>
        <SectionHeader title={t('quickActions')} />
        <ListRow left={<IconTile icon="receipt" />} title={t('logPurchase')} chevron onPress={() => router.push('/expenses/new')} />
        <ListRow divider left={<IconTile icon="alert" />} title={t('reportProblem')} chevron onPress={() => router.push('/reports/new')} />
        <ListRow divider left={<IconTile icon="cart" />} title={t('segShopping')} chevron onPress={() => router.navigate('/shopping')} />
        {myLeave.length ? (
          <>
            <SectionHeader title={t('upcomingLeave')} />
            {myLeave.map((l, i) => (
              <ListRow key={l.id} divider={i > 0} left={<IconTile icon="plane" />} title={t(`leave_${l.type}`)} subtitle={`${date(l.start)} – ${date(l.end)}`} />
            ))}
          </>
        ) : null}
      </Pad>
    </Screen>
  );
}
