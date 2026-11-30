import { StaffAvatar } from '@/components/StoredImage';
import { LinearGradient } from 'expo-linear-gradient';
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useMemo, useState } from 'react';
import { ScrollView, View } from 'react-native';
import { useInsets as useSafeAreaInsets } from '@/lib/insets';

import { Card } from '@/components/more-ui';
import { SalaryChart } from '@/components/SalaryChart';
import { TaskList } from '@/components/TaskList';
import { useStore } from '@/data/store';
import { LEAVE_TYPES } from '@/data/types';
import { daysTakenInYear, leaveDays, tasksForDay } from '@/lib/staffExtras';
import { BENEFIT_ICON, DOCUMENT_ICON, expiryText, toneForDays } from '@/components/status';
import {
  AppText,
  Avatar,
  Badge,
  ChoiceChips,
  Divider,
  EmptyState,
  IconTile,
  ListRow,
  MAX_CONTENT_WIDTH,
  Pad,
  PrimaryButton,
  ProgressBar,
  Row,
  RoundButton,
  SecondaryButton,
  SectionHeader,
  StatStrip,
  UnderlineTabs,
} from '@/components/ui';
import { usePropertyName, useStaffData, useStaffMember } from '@/data/hooks';
import type { Staff, StaffData } from '@/data/types';
import { useI18n, type I18n } from '@/i18n';
import { nationalityLabel } from '@/lib/nationalities';
import { currentMonthKey, daysBetween, lengthOfService, monthKeyOf, todayISO, yearOf } from '@/lib/dates';
import {
  benefitsTotal,
  contractEnd,
  deductionsFor,
  employedMonths,
  loanBalance,
  loanLastMonth,
  loanRepaid,
  monthBreakdown,
  paidAllTime,
  paidInYear,
  isMonthPaid,
  paidBeforeApp,
  paymentFor,
  salaryForMonth,
  sortedLevels,
  totalLoanBalance,
} from '@/lib/payroll';
import { useTheme } from '@/theme/ThemeProvider';
import { PHOTO_GRADIENTS, RADIUS, SCREEN_PADDING } from '@/theme/tokens';

type Segment = 'pay' | 'raises' | 'loans' | 'benefits' | 'leave' | 'tasks' | 'papers';

export default function StaffProfileScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const data = useStaffData();
  const i18n = useI18n();
  const { t, money, month, duration, date } = i18n;
  const { colors } = useTheme();
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const propertyName = usePropertyName();
  const [segment, setSegment] = useState<Segment>('pay');

  if (!staff) return <Redirect href="/staff" />;

  const today = todayISO();
  const thisMonth = currentMonthKey();
  const months = employedMonths(staff);
  const unpaidMonths = staff.status === 'active' ? months.filter((m) => !isMonthPaid(staff, data.payments, m)) : [];
  const firstUnpaid = unpaidMonths[0];
  const serviceEnd = staff.status === 'left' && staff.endDate ? staff.endDate : today;
  const places = staff.propertyIds
    .map((pid) => (pid === staff.mainPropertyId && staff.propertyIds.length > 1 ? `${propertyName(pid)} (${t('mainTag')})` : propertyName(pid)))
    .join(' · ');
  const [g1, g2] = PHOTO_GRADIENTS[staff.hue % PHOTO_GRADIENTS.length];
  const go = (path: string) => router.push(path as never);

  return (
    <View style={{ flex: 1, backgroundColor: colors.bg }}>
      <ScrollView style={{ flex: 1 }} contentContainerStyle={{ paddingBottom: 40 }}>
        <View style={{ width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' }}>
          {/* Hero */}
          <LinearGradient colors={[g1, g2]} start={{ x: 0.15, y: 0 }} end={{ x: 0.85, y: 1 }} style={{ height: 230 + insets.top, paddingTop: insets.top }}>
            <Row style={{ justifyContent: 'space-between', paddingHorizontal: 16, paddingTop: 10 }}>
              <RoundButton icon="chevronLeft" label={t('back')} variant="float" onPress={() => (router.canGoBack() ? router.back() : router.replace('/staff'))} />
              <RoundButton icon="edit" label={t('editProfile')} variant="float" onPress={() => go(`/staff/${staff.id}/edit`)} />
            </Row>
            <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', paddingBottom: 26 }}>
              <View style={{ borderRadius: 60, borderWidth: 3, borderColor: 'rgba(255,255,255,0.7)' }}>
                <StaffAvatar staff={staff} size={96} />
              </View>
            </View>
          </LinearGradient>

          {/* Sheet */}
          <View style={{ marginTop: -22, backgroundColor: colors.bg, borderTopLeftRadius: RADIUS.sheet, borderTopRightRadius: RADIUS.sheet, paddingTop: 22 }}>
            <Pad style={{ alignItems: 'center', gap: 4 }}>
              <AppText variant="h2" align="center">
                {staff.name}
              </AppText>
              <AppText variant="sub" color="muted" align="center">
                {`${t(`role_${staff.role}`)} · ${nationalityLabel(staff.nationality, i18n.lang)}`}
              </AppText>
              <AppText variant="sub" color="muted" align="center">
                {t('worksAt', { places })}
              </AppText>
              <View style={{ marginTop: 6 }}>
                <Badge
                  icon="clock"
                  tone="neutral"
                  label={
                    staff.status === 'active'
                      ? t('serviceLength', { duration: duration(lengthOfService(staff.startDate, serviceEnd)) })
                      : `${t('status_left')} · ${staff.endDate ? date(staff.endDate) : ''}`
                  }
                />
              </View>
            </Pad>

            <Pad style={{ marginTop: 18 }}>
              <StatStrip
                items={[
                  { label: t('monthlySalary'), value: money(salaryForMonth(staff, thisMonth)) },
                  { label: t('paidInYear', { year: yearOf(thisMonth) }), value: money(paidInYear(data.payments, staff.id, yearOf(thisMonth))) },
                  {
                    label: t('loanBalance'),
                    value: money(totalLoanBalance(data.loans, data.payments, staff.id)),
                    tone: totalLoanBalance(data.loans, data.payments, staff.id) > 0 ? 'danger' : undefined,
                  },
                ]}
              />
            </Pad>

            <View style={{ marginTop: 18 }}>
              <UnderlineTabs<Segment>
                value={segment}
                onChange={setSegment}
                items={[
                  { value: 'pay', label: t('segPay'), icon: 'wallet' },
                  { value: 'raises', label: t('segRaises'), icon: 'chart' },
                  { value: 'loans', label: t('segLoans'), icon: 'coins' },
                  { value: 'benefits', label: t('segBenefits'), icon: 'gift' },
                  { value: 'leave', label: t('segLeave'), icon: 'plane' },
                  { value: 'tasks', label: t('segTasks'), icon: 'clipboard' },
                  { value: 'papers', label: t('segPapers'), icon: 'doc' },
                ]}
              />
            </View>

            <Pad>
              {segment === 'pay' ? <PayTab staff={staff} data={data} i18n={i18n} go={go} /> : null}
              {segment === 'raises' ? <RaisesTab staff={staff} i18n={i18n} go={go} /> : null}
              {segment === 'loans' ? <LoansTab staff={staff} data={data} i18n={i18n} go={go} /> : null}
              {segment === 'benefits' ? <BenefitsTab staff={staff} data={data} i18n={i18n} go={go} /> : null}
              {segment === 'leave' ? <LeaveTab staff={staff} i18n={i18n} go={go} /> : null}
              {segment === 'tasks' ? <TasksTab staff={staff} i18n={i18n} go={go} /> : null}
              {segment === 'papers' ? <PapersTab staff={staff} data={data} i18n={i18n} go={go} /> : null}
            </Pad>
          </View>
        </View>
      </ScrollView>

      {/* Bottom action bar */}
      <View style={{ borderTopWidth: 1, borderTopColor: colors.line, backgroundColor: colors.bg, paddingBottom: Math.max(insets.bottom, 12) + 4 }}>
        <Row style={{ justifyContent: 'space-between', paddingHorizontal: SCREEN_PADDING, paddingTop: 12, width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' }} gap={12}>
          {firstUnpaid ? (
            <>
              <View style={{ flexShrink: 1 }}>
                <AppText variant="bodyStrong" tabular>
                  {money(monthBreakdown(staff, firstUnpaid, data).net)}
                </AppText>
                <AppText variant="sub" color="muted" style={{ textDecorationLine: 'underline' }} numberOfLines={1}>
                  {t('salaryFor', { month: month(firstUnpaid) })}
                </AppText>
              </View>
              <PrimaryButton label={t('markPaid')} onPress={() => go(`/staff/${staff.id}/pay?month=${firstUnpaid}`)} />
            </>
          ) : (
            <>
              <View style={{ flexShrink: 1 }}>
                <AppText variant="bodyStrong">{staff.status === 'active' ? t('allPaid') : t('status_left')}</AppText>
                {staff.status === 'active' ? (
                  <AppText variant="sub" color="muted" numberOfLines={1}>
                    {t('nextSalary', { month: month(nextMonth(thisMonth)) })}
                  </AppText>
                ) : null}
              </View>
              <SecondaryButton label={t('editProfile')} icon="edit" onPress={() => go(`/staff/${staff.id}/edit`)} />
            </>
          )}
        </Row>
      </View>
    </View>
  );
}

function nextMonth(key: string) {
  const [y, m] = key.split('-').map(Number);
  return m === 12 ? `${y + 1}-01` : `${y}-${String(m + 1).padStart(2, '0')}`;
}

type TabProps = { staff: Staff; data: StaffData; i18n: I18n; go: (path: string) => void };

/* ---------- Pay ---------- */

function PayTab({ staff, data, i18n, go }: TabProps) {
  const { t, money, month, date } = i18n;
  const months = employedMonths(staff);
  const years = Array.from(new Set(months.map((m) => String(yearOf(m))))).sort().reverse();
  const [year, setYear] = useState(years[0] ?? String(new Date().getFullYear()));
  const shown = months.filter((m) => m.startsWith(year)).reverse();

  return (
    <View>
      <View style={{ marginTop: 16 }}>
        <ChoiceChips options={years.map((y) => ({ value: y, label: y }))} value={year} onChange={setYear} />
      </View>
      <View style={{ marginTop: 8 }}>
        {shown.map((m, i) => {
          const payment = paymentFor(data.payments, staff.id, m);
          const before = !payment && paidBeforeApp(staff, m);
          const b = monthBreakdown(staff, m, data);
          const minus = b.deductions + b.loanInstallments;
          const subtitle = payment
            ? `${t('paidOn', { date: date(payment.paidOn) })} · ${t(`method_${payment.method}`)}`
            : before
              ? t('paidBeforeApp')
              : minus > 0
                ? t('netBreakdown', { gross: money(b.gross), minus: money(minus) })
                : t('unpaid');
          return (
            <ListRow
              key={m}
              divider={i > 0}
              title={month(m, 'long', false)}
              subtitle={subtitle}
              onPress={() => go(`/staff/${staff.id}/pay?month=${m}`)}
              right={
                <View style={{ alignItems: 'flex-end', gap: 4 }}>
                  <AppText variant="bodyStrong" tabular>
                    {money(payment ? payment.amount : b.net)}
                  </AppText>
                  <Badge label={payment || before ? t('paid') : t('unpaid')} tone={payment ? 'success' : before ? 'neutral' : 'danger'} icon={payment || before ? 'check' : undefined} />
                </View>
              }
            />
          );
        })}
      </View>
      <SectionHeader title={t('totalCost')} />
      <ListRow left={<IconTile icon="calendar" />} title={t('paidInYear', { year })} right={<AppText variant="bodyStrong" tabular>{money(paidInYear(data.payments, staff.id, Number(year)))}</AppText>} />
      <ListRow
        divider
        left={<IconTile icon="wallet" />}
        title={t('paidSince', { date: date(staff.startDate) })}
        right={<AppText variant="bodyStrong" tabular>{money(paidAllTime(data.payments, staff.id))}</AppText>}
      />
      <ListRow
        divider
        left={<IconTile icon="gift" />}
        title={t('totalCost')}
        right={<AppText variant="bodyStrong" tabular>{money(paidAllTime(data.payments, staff.id) + benefitsTotal(data.benefits, staff.id))}</AppText>}
      />
    </View>
  );
}

/* ---------- Raises ---------- */

function RaisesTab({ staff, i18n, go }: Omit<TabProps, 'data'>) {
  const { t, money, month, percent } = i18n;
  const levels = sortedLevels(staff);
  const from = monthKeyOf(staff.startDate);
  const to = currentMonthKey();
  return (
    <View>
      <SectionHeader title={t('salaryOverYears')} />
      <SalaryChart levels={levels} from={from} to={to < from ? from : to} />
      <View style={{ marginTop: 8 }}>
        {[...levels].reverse().map((l, i, arr) => {
          const prev = arr[i + 1];
          return (
            <ListRow
              key={l.id}
              divider={i > 0}
              left={<IconTile icon={prev ? 'chart' : 'flag'} tone={prev ? 'accent' : 'neutral'} />}
              title={`${money(l.amount)} ${t('perMonth')}`}
              subtitle={[month(l.effectiveMonth), l.note].filter(Boolean).join(' · ')}
              right={prev ? <Badge label={percent((l.amount - prev.amount) / prev.amount)} tone="success" /> : <Badge label={t('startingSalary')} />}
            />
          );
        })}
      </View>
      {staff.status === 'active' ? <PrimaryButton label={t('addRaise')} icon="plus" onPress={() => go(`/staff/${staff.id}/raise`)} style={{ marginTop: 16 }} /> : null}
    </View>
  );
}

/* ---------- Loans ---------- */

function LoansTab({ staff, data, i18n, go }: TabProps) {
  const { t, money, month } = i18n;
  const { colors } = useTheme();
  const loans = data.loans.filter((l) => l.staffId === staff.id).sort((a, b) => b.date.localeCompare(a.date));
  const deductions = deductionsFor(data.deductions, staff.id);
  return (
    <View>
      <SectionHeader title={t('loansTitle')} />
      {loans.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noLoans')}
        </AppText>
      ) : (
        <View style={{ gap: 12 }}>
          {loans.map((loan) => {
            const repaid = loanRepaid(loan, data.payments);
            const left = loanBalance(loan, data.payments);
            return (
              <View key={loan.id} style={{ borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, padding: 16, gap: 10 }}>
                <Row style={{ justifyContent: 'space-between' }} align="flex-start">
                  <View style={{ flex: 1, gap: 2 }}>
                    <AppText variant="bodyStrong">{t('loanOf', { amount: money(loan.amount) })}</AppText>
                    <AppText variant="sub" color="muted">
                      {[loan.reason, t('installmentPlan', { amount: money(loan.installment), month: month(loan.startMonth) })].filter(Boolean).join(' · ')}
                    </AppText>
                  </View>
                  {left === 0 ? <Badge label={t('fullyRepaid')} tone="success" icon="check" /> : <Badge label={t('amountLeft', { amount: money(left) })} tone="warning" />}
                </Row>
                <ProgressBar fraction={loan.amount ? repaid / loan.amount : 0} />
                <AppText variant="caption" color="muted" weight={500}>
                  {`${t('paidBackOf', { paid: money(repaid), total: money(loan.amount) })} · ${t('loanPlanPreview', { month: month(loanLastMonth(loan)), n: Math.ceil(loan.amount / loan.installment) })}`}
                </AppText>
              </View>
            );
          })}
        </View>
      )}

      <SectionHeader title={t('deductionsTitle')} />
      {deductions.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noDeductions')}
        </AppText>
      ) : (
        deductions.map((d, i) => (
          <ListRow
            key={d.id}
            divider={i > 0}
            left={<IconTile icon="minus" />}
            title={d.reason}
            subtitle={t('salaryFor', { month: month(d.month) })}
            right={<AppText variant="bodyStrong" tabular>{`−${money(d.amount)}`}</AppText>}
          />
        ))
      )}
      {staff.status === 'active' ? (
        <Row gap={10} style={{ marginTop: 18 }}>
          <SecondaryButton label={t('newLoan')} icon="plus" onPress={() => go(`/staff/${staff.id}/loan`)} style={{ flex: 1 }} />
          <SecondaryButton label={t('newDeduction')} icon="minus" onPress={() => go(`/staff/${staff.id}/deduction`)} style={{ flex: 1 }} />
        </Row>
      ) : null}
    </View>
  );
}

/* ---------- Benefits ---------- */

function BenefitsTab({ staff, data, i18n, go }: TabProps) {
  const { t, money, date } = i18n;
  const { colors } = useTheme();
  const items = useMemo(() => data.benefits.filter((b) => b.staffId === staff.id).sort((a, b) => b.date.localeCompare(a.date)), [data.benefits, staff.id]);
  return (
    <View>
      <View style={{ marginTop: 20, borderRadius: RADIUS.card, backgroundColor: colors.soft, padding: 16, gap: 2 }}>
        <AppText variant="caption" color="muted" weight={500}>
          {t('benefitsTotal')}
        </AppText>
        <AppText variant="h2" tabular>
          {money(benefitsTotal(data.benefits, staff.id))}
        </AppText>
      </View>
      <View style={{ marginTop: 8 }}>
        {items.length === 0 ? (
          <EmptyState icon="gift" title={t('noBenefits')} body="" />
        ) : (
          items.map((b, i) => (
            <ListRow
              key={b.id}
              divider={i > 0}
              left={<IconTile icon={BENEFIT_ICON[b.type]} />}
              title={t(`benefit_${b.type}`)}
              subtitle={[date(b.date), b.note].filter(Boolean).join(' · ')}
              right={<AppText variant="bodyStrong" tabular>{money(b.amount)}</AppText>}
            />
          ))
        )}
      </View>
      <PrimaryButton label={t('addBenefit')} icon="plus" onPress={() => go(`/staff/${staff.id}/benefit`)} style={{ marginTop: 16 }} />
    </View>
  );
}

/* ---------- Papers ---------- */

function PapersTab({ staff, data, i18n, go }: TabProps) {
  const { t, date, hijri, pagesCount } = { ...i18n, pagesCount: (n: number) => i18n.t('pagesCount', { n }) };
  const today = todayISO();
  const docs = data.documents.filter((d) => d.ownerType === 'staff' && d.ownerId === staff.id).sort((a, b) => b.addedOn.localeCompare(a.addedOn));
  const end = contractEnd(staff);

  const dated = (label: string, icon: 'idCard' | 'passport', value?: { number: string; expiry: string }, showHijri = false) => {
    if (!value) return <ListRow left={<IconTile icon={icon} />} title={label} subtitle={t('notSet')} />;
    const days = daysBetween(today, value.expiry);
    const h = showHijri ? hijri(value.expiry) : null;
    return (
      <ListRow
        left={<IconTile icon={icon} tone={toneForDays(days) === 'success' ? 'neutral' : toneForDays(days)} />}
        title={label}
        subtitle={[t('numberLabel', { value: value.number }), date(value.expiry)].join(' · ')}
        below={
          <View style={{ gap: 4, marginTop: 6 }}>
            <Badge tone={toneForDays(days)} label={expiryText(i18n, days, value.expiry)} />
            {h ? (
              <AppText variant="caption" color="muted" weight={400}>
                {t('hijri', { date: h })}
              </AppText>
            ) : null}
          </View>
        }
      />
    );
  };

  return (
    <View>
      <SectionHeader title={t('keyDates')} />
      {dated(t('iqama'), 'idCard', staff.iqama, true)}
      <Divider />
      {dated(t('passport'), 'passport', staff.passport)}
      <Divider />
      {staff.contract && end ? (
        <ListRow
          left={<IconTile icon="doc" tone={toneForDays(daysBetween(today, end)) === 'success' ? 'neutral' : toneForDays(daysBetween(today, end))} />}
          title={t('contract')}
          subtitle={[
            t('contractPeriod', { start: date(staff.contract.start), end: date(end) }),
            staff.contract.extensions.length ? t('extensionsCount', { n: staff.contract.extensions.length }) : null,
          ]
            .filter(Boolean)
            .join(' · ')}
          below={
            <View style={{ marginTop: 6 }}>
              <Badge tone={toneForDays(daysBetween(today, end))} label={expiryText(i18n, daysBetween(today, end), end, 'contract')} />
            </View>
          }
        />
      ) : (
        <ListRow left={<IconTile icon="doc" />} title={t('contract')} subtitle={t('notSet')} />
      )}
      {staff.contract && staff.status === 'active' ? (
        <SecondaryButton label={t('extendContract')} icon="calendar" onPress={() => go(`/staff/${staff.id}/extend`)} style={{ marginTop: 12 }} />
      ) : null}

      <SectionHeader title={t('clearanceTitle')} />
      <ListRow left={<IconTile icon="signature" />} title={t('clearanceTitle')} subtitle={t('clearanceSub', { name: staff.name })} chevron onPress={() => go(`/staff/${staff.id}/clearance`)} />
      <ListRow divider left={<IconTile icon="key" />} title={t('staffLogin')} subtitle={staff.username ? t('hasLogin', { username: staff.username }) : t('createLogin')} chevron onPress={() => go(`/staff/${staff.id}/login`)} />

      <SectionHeader title={t('documents')} />
      {docs.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noDocuments')}
        </AppText>
      ) : (
        docs.map((d, i) => {
          const days = d.expiry ? daysBetween(today, d.expiry) : null;
          return (
            <ListRow
              key={d.id}
              divider={i > 0}
              left={<IconTile icon={DOCUMENT_ICON[d.type]} />}
              title={d.name}
              subtitle={[t(`doc_${d.type}`), d.pages ? pagesCount(d.pages) : d.fileName, date(d.addedOn)].filter(Boolean).join(' · ')}
              right={days !== null && days <= 90 ? <Badge tone={toneForDays(days)} label={expiryText(i18n, days, d.expiry!)} /> : undefined}
              chevron
              onPress={() => go(`/documents/${d.id}`)}
            />
          );
        })
      )}
      <PrimaryButton label={t('addDocument')} icon="upload" onPress={() => go(`/staff/${staff.id}/document`)} style={{ marginTop: 16 }} />
    </View>
  );
}

/* ---------- Leave ---------- */

function LeaveTab({ staff, i18n, go }: Omit<TabProps, 'data'>) {
  const { t, date, plural } = i18n;
  const leaves = useStore((s) => s.leaves);
  const year = new Date().getFullYear();
  const taken = daysTakenInYear(leaves, staff.id, year);
  const mine = leaves.filter((l) => l.staffId === staff.id).sort((a, b) => b.start.localeCompare(a.start));
  const allowance = staff.leaveAllowanceDays;
  return (
    <View>
      {allowance ? (
        <View style={{ marginTop: 20 }}>
          <Card soft>
            <AppText variant="bodyStrong">{t('allowanceLeft', { year, n: Math.max(allowance - taken.annual, 0), total: allowance })}</AppText>
            <ProgressBar fraction={allowance ? taken.annual / allowance : 0} />
          </Card>
        </View>
      ) : null}
      <SectionHeader title={t('takenThisYear', { year })} />
      <Row gap={8} style={{ flexWrap: 'wrap' }}>
        {LEAVE_TYPES.map((type) => (
          <Badge key={type} label={`${t(`leave_${type}`)} · ${plural('days', taken[type])}`} tone={taken[type] ? 'accent' : 'neutral'} />
        ))}
      </Row>
      <SectionHeader title={t('segLeave')} />
      {mine.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noLeave')}
        </AppText>
      ) : (
        mine.map((l, i) => (
          <ListRow key={l.id} divider={i > 0} left={<IconTile icon="plane" />} title={`${t(`leave_${l.type}`)} · ${plural('days', leaveDays(l))}`} subtitle={[`${date(l.start)} – ${date(l.end)}`, l.note].filter(Boolean).join(' · ')} />
        ))
      )}
      <Row gap={10} style={{ marginTop: 16 }}>
        <PrimaryButton label={t('addLeave')} icon="plus" onPress={() => go(`/staff/leave?staffId=${staff.id}`)} style={{ flex: 1 }} />
        <SecondaryButton label={t('staffCalendar')} icon="calendar" onPress={() => go('/staff/calendar')} style={{ flex: 1 }} />
      </Row>
    </View>
  );
}

/* ---------- Tasks ---------- */

function TasksTab({ staff, i18n, go }: Omit<TabProps, 'data'>) {
  const { t } = i18n;
  const tasks = useStore((s) => s.tasks);
  const today = todayISO();
  const todays = tasksForDay(tasks, today, staff.id);
  const others = tasks.filter((x) => x.staffId === staff.id && x.active && !todays.includes(x));
  return (
    <View>
      <SectionHeader title={t('todayLabel')} />
      <TaskList tasks={todays} editable />
      {others.length ? <SectionHeader title={t('segTasks')} /> : null}
      {others.map((x, i) => (
        <ListRow key={x.id} divider={i > 0} left={<IconTile icon={x.kind === 'stockCheck' ? 'clipboard' : 'check'} />} title={x.title} subtitle={t(`repeat_${x.repeat}`)} chevron onPress={() => go(`/staff/task?id=${x.id}`)} />
      ))}
      <PrimaryButton label={t('addTask')} icon="plus" onPress={() => go(`/staff/task?staffId=${staff.id}`)} style={{ marginTop: 16 }} />
    </View>
  );
}
