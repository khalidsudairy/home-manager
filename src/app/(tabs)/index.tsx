import { LinearGradient } from 'expo-linear-gradient';
import { useRouter } from 'expo-router';
import { ScrollView, View } from 'react-native';

import { Icon, type IconName } from '@/components/Icon';
import { PropertySwitcher } from '@/components/PropertySwitcher';
import { expiryText, toneForDays } from '@/components/status';
import { AppText, Avatar, Badge, IconTile, ListRow, Pad, Row, Screen, SectionHeader, Tap } from '@/components/ui';
import { useHouseholdName, useStaffData } from '@/data/hooks';
import { inProperty, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { currentMonthKey, todayISO } from '@/lib/dates';
import { buildAlerts, paymentFor, salaryForMonth, totalLoanBalance, type Alert } from '@/lib/payroll';
import { useTheme } from '@/theme/ThemeProvider';
import { PHOTO_GRADIENTS, RADIUS, SCREEN_PADDING } from '@/theme/tokens';

const ALERT_ICON: Record<Alert['kind'], IconName> = {
  salary: 'wallet',
  iqama: 'idCard',
  passport: 'passport',
  contract: 'doc',
};

const ALERT_GRADIENT: Record<Alert['kind'], number> = { salary: 3, iqama: 0, passport: 4, contract: 1 };

export default function HomeScreen() {
  const i18n = useI18n();
  const { t, money, month } = i18n;
  const { colors } = useTheme();
  const router = useRouter();
  const data = useStaffData();
  const active = useStore((s) => s.activeProperty);
  const householdName = useHouseholdName();
  const email = useStore((s) => s.session.email ?? '');

  const hour = new Date().getHours();
  const greeting = hour < 12 ? t('greetMorning') : hour < 17 ? t('greetAfternoon') : t('greetEvening');

  const today = todayISO();
  const thisMonth = currentMonthKey();
  const visible = data.staff.filter((s) => s.status === 'active' && inProperty(s, active));
  const alerts = buildAlerts(data, today, (s) => inProperty(s, active));
  const payroll = visible.reduce((sum, s) => sum + salaryForMonth(s, thisMonth), 0);
  const paidCount = visible.filter((s) => paymentFor(data.payments, s.id, thisMonth)).length;
  const loans = visible.reduce((sum, s) => sum + totalLoanBalance(data.loans, data.payments, s.id), 0);
  const nameOf = (id: string) => data.staff.find((s) => s.id === id)?.name ?? '';

  const alertCopy = (a: Alert) => {
    if (a.kind === 'salary') {
      return {
        badge: t('unpaid'),
        tone: 'danger' as const,
        line: `${t('alertSalary', { month: month(a.month, 'long', a.month.slice(0, 4) !== thisMonth.slice(0, 4)) })} · ${money(a.amount)}`,
      };
    }
    const label = a.kind === 'iqama' ? t('alertIqama') : a.kind === 'passport' ? t('alertPassport') : t('alertContract');
    const text = expiryText(i18n, a.days, a.date, a.kind === 'contract' ? 'contract' : 'document');
    return { badge: text, tone: toneForDays(a.days), line: label };
  };

  return (
    <Screen>
      <Pad style={{ paddingTop: 8, paddingBottom: 14 }}>
        <Row style={{ justifyContent: 'space-between' }} align="flex-start">
          <View style={{ flex: 1, gap: 2 }}>
            <AppText variant="sub" color="muted">
              {greeting}
            </AppText>
            <AppText variant="title">{householdName}</AppText>
          </View>
          <Tap onPress={() => router.navigate('/profile')} accessibilityLabel={t('tabProfile')}>
            <Avatar name={email.split('@')[0] || 'Me'} hue={5} size={42} />
          </Tap>
        </Row>
      </Pad>

      <PropertySwitcher />

      <Pad>
        <SectionHeader title={t('needsAttention')} />
      </Pad>
      {alerts.length === 0 ? (
        <Pad>
          <View style={{ borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, padding: 16 }}>
            <ListRow left={<IconTile icon="check" tone="success" />} title={t('allClearTitle')} subtitle={t('allClearBody')} />
          </View>
        </Pad>
      ) : (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: SCREEN_PADDING, gap: 14 }}>
          {alerts.map((a) => {
            const copy = alertCopy(a);
            const [g1, g2] = PHOTO_GRADIENTS[ALERT_GRADIENT[a.kind]];
            const key = a.kind === 'salary' ? `${a.kind}-${a.staffId}-${a.month}` : `${a.kind}-${a.staffId}`;
            return (
              <Tap key={key} onPress={() => router.push(`/staff/${a.staffId}`)} accessibilityLabel={nameOf(a.staffId)} style={{ width: 230 }}>
                <LinearGradient colors={[g1, g2]} start={{ x: 0.2, y: 0 }} end={{ x: 0.8, y: 1 }} style={{ height: 150, borderRadius: RADIUS.photo, alignItems: 'center', justifyContent: 'center' }}>
                  <Icon name={ALERT_ICON[a.kind]} size={52} color="rgba(255,255,255,0.92)" strokeWidth={1.3} />
                  <View style={{ position: 'absolute', top: 10, start: 10, maxWidth: 200 }}>
                    <View style={{ backgroundColor: colors.badge, borderRadius: 999, paddingHorizontal: 10, paddingVertical: 4 }}>
                      <AppText variant="caption" weight={700} style={{ color: copy.tone === 'danger' ? '#C62F2F' : copy.tone === 'warning' ? '#9A5800' : colors.badgeInk }} numberOfLines={1}>
                        {copy.badge}
                      </AppText>
                    </View>
                  </View>
                </LinearGradient>
                <View style={{ paddingTop: 8, gap: 1 }}>
                  <AppText variant="bodyStrong" numberOfLines={1}>
                    {nameOf(a.staffId)}
                  </AppText>
                  <AppText variant="sub" color="muted" numberOfLines={1}>
                    {copy.line}
                  </AppText>
                </View>
              </Tap>
            );
          })}
        </ScrollView>
      )}

      <Pad>
        <SectionHeader title={t('thisMonth')} action={t('seeAll')} onAction={() => router.navigate('/staff')} />
        <ListRow
          left={<IconTile icon="wallet" />}
          title={t('payrollThisMonth')}
          subtitle={month(thisMonth)}
          right={<AppText variant="bodyStrong" tabular>{money(payroll)}</AppText>}
          onPress={() => router.navigate('/staff')}
        />
        <ListRow
          divider
          left={<IconTile icon="check" />}
          title={t('salariesPaid')}
          right={<Badge label={t('paidOfTotal', { paid: paidCount, total: visible.length })} tone={paidCount === visible.length ? 'success' : 'warning'} />}
          onPress={() => router.navigate('/staff')}
        />
        <ListRow
          divider
          left={<IconTile icon="coins" />}
          title={t('loansOutstanding')}
          right={<AppText variant="bodyStrong" tabular>{money(loans)}</AppText>}
          onPress={() => router.navigate('/staff')}
        />

        <SectionHeader title={t('comingNext')} />
        <ListRow left={<IconTile icon="receipt" />} title={t('tabExpenses')} subtitle={t('expensesBody')} chevron onPress={() => router.navigate('/expenses')} />
        <ListRow divider left={<IconTile icon="box" />} title={t('tabAssets')} subtitle={t('assetsBody')} chevron onPress={() => router.navigate('/assets')} />
      </Pad>
    </Screen>
  );
}
