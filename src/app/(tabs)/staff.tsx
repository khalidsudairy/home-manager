import { StaffAvatar } from '@/components/StoredImage';
import { useRouter } from 'expo-router';
import { View } from 'react-native';

import { PropertyButton } from '@/components/PropertySwitcher';
import { expiryText, toneForDays } from '@/components/status';
import { AppText, Avatar, Badge, EmptyState, ListRow, Pad, PrimaryButton, Row, RoundButton, Screen, SectionHeader, StatStrip } from '@/components/ui';
import { usePropertyName, useStaffData } from '@/data/hooks';
import { inProperty, useStore } from '@/data/store';
import type { Staff } from '@/data/types';
import { useI18n } from '@/i18n';
import { currentMonthKey, todayISO } from '@/lib/dates';
import { buildAlerts, paymentFor, salaryForMonth } from '@/lib/payroll';

export default function StaffListScreen() {
  const i18n = useI18n();
  const { t, money, month } = i18n;
  const router = useRouter();
  const data = useStaffData();
  const active = useStore((s) => s.activeProperty);
  const propertyName = usePropertyName();
  const thisMonth = currentMonthKey();
  const today = todayISO();

  const inView = data.staff.filter((s) => inProperty(s, active));
  const working = inView.filter((s) => s.status === 'active').sort((a, b) => a.name.localeCompare(b.name));
  const former = inView.filter((s) => s.status === 'left');
  const alerts = buildAlerts(data, today, (s) => inProperty(s, active));
  const payroll = working.reduce((sum, s) => sum + salaryForMonth(s, thisMonth), 0);
  const unpaid = working.filter((s) => !paymentFor(data.payments, s.id, thisMonth)).length;

  const placesOf = (s: Staff) => s.propertyIds.map((id) => propertyName(id)).join(i18n.lang === 'ar' ? '، ' : ', ');

  const badgesFor = (s: Staff) => {
    const mine = alerts.filter((a) => a.staffId === s.id).slice(0, 2);
    if (mine.length === 0) return null;
    return (
      <Row gap={6} style={{ flexWrap: 'wrap', marginTop: 6 }}>
        {mine.map((a) =>
          a.kind === 'salary' ? (
            <Badge key={`${a.kind}${a.month}`} tone="danger" label={`${month(a.month, 'short', false)} · ${t('unpaid')}`} />
          ) : (
            <Badge
              key={a.kind}
              tone={toneForDays(a.days)}
              label={`${a.kind === 'iqama' ? t('alertIqama') : a.kind === 'passport' ? t('alertPassport') : t('alertContract')} · ${expiryText(i18n, a.days, a.date, a.kind === 'contract' ? 'contract' : 'document')}`}
            />
          ),
        )}
      </Row>
    );
  };

  const row = (s: Staff, i: number) => (
    <ListRow
      key={s.id}
      divider={i > 0}
      left={<StaffAvatar staff={s} size={52} />}
      title={s.name}
      subtitle={`${t(`role_${s.role}`)} · ${placesOf(s)}`}
      below={s.status === 'active' ? badgesFor(s) : null}
      right={
        <View style={{ alignItems: 'flex-end' }}>
          <AppText variant="bodyStrong" tabular>
            {money(salaryForMonth(s, thisMonth))}
          </AppText>
          <AppText variant="caption" color="muted" weight={400}>
            {t('perMonth')}
          </AppText>
        </View>
      }
      onPress={() => router.push(`/staff/${s.id}`)}
    />
  );

  return (
    <Screen>
      <Pad style={{ paddingTop: 8, paddingBottom: 10 }}>
        <Row style={{ justifyContent: 'space-between' }}>
          <AppText variant="title">{t('staffTitle')}</AppText>
          <Row gap={8}>
            <PropertyButton />
            <RoundButton icon="plus" label={t('addStaff')} onPress={() => router.push('/staff/new')} variant="outline" />
          </Row>
        </Row>
      </Pad>
      <Pad style={{ paddingTop: 8 }}>
        {working.length > 0 ? (
          <StatStrip
            items={[
              { label: t('monthlyPayroll'), value: money(payroll) },
              { label: t('staffCount'), value: String(working.length) },
              { label: `${t('unpaidThisMonth')} · ${month(thisMonth, 'short', false)}`, value: String(unpaid), tone: unpaid > 0 ? 'danger' : 'success' },
            ]}
          />
        ) : null}
        <View style={{ marginTop: 8 }}>{working.map(row)}</View>
        {working.length === 0 ? (
          <EmptyState
            icon="users"
            title={t('noStaffTitle')}
            body={t('noStaffBody')}
            action={<PrimaryButton label={t('addStaff')} icon="plus" onPress={() => router.push('/staff/new')} style={{ marginTop: 8 }} />}
          />
        ) : null}
        {former.length > 0 ? (
          <>
            <SectionHeader title={t('formerStaff')} />
            {former.map(row)}
          </>
        ) : null}
      </Pad>
    </Screen>
  );
}
