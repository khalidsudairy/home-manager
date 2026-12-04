import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { AppText, ChoiceChips, Divider, FieldLabel, ListRow, Note, PrimaryButton, Row, SecondaryButton, TextField } from '@/components/ui';
import { useStaffData, useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import type { PaymentMethod } from '@/data/types';
import { useI18n } from '@/i18n';
import { currentMonthKey, isValidISODate, isValidMonthKey, todayISO } from '@/lib/dates';
import { monthBreakdown, paymentFor } from '@/lib/payroll';

export default function PaySheet() {
  const params = useLocalSearchParams<{ id: string; month?: string }>();
  const staff = useStaffMember(params.id);
  const data = useStaffData();
  const { t, money, month: monthName, date } = useI18n();
  const router = useRouter();
  const markPaid = useStore((s) => s.markPaid);
  const unmarkPaid = useStore((s) => s.unmarkPaid);
  const month = isValidMonthKey(params.month) ? params.month : currentMonthKey();
  const b = staff ? monthBreakdown(staff, month, data) : null;
  const [amount, setAmount] = useState(b ? String(b.net) : '');
  const [paidOn, setPaidOn] = useState(todayISO());
  const [method, setMethod] = useState<PaymentMethod>('bank');
  const [error, setError] = useState<string>();

  if (!staff || !b) return <Redirect href="/staff" />;
  const existing = paymentFor(data.payments, staff.id, month);

  const confirm = () => {
    const value = parseAmount(amount);
    if (!(value > 0)) return setError(t('invalidAmount'));
    if (!isValidISODate(paidOn)) return setError(t('invalidDate'));
    markPaid({ staffId: staff.id, month, amount: value, paidOn, method });
    router.back();
  };

  const line = (label: string, value: string, strong = false) => (
    <Row style={{ justifyContent: 'space-between', paddingVertical: 6 }}>
      <AppText variant={strong ? 'bodyStrong' : 'body'} color={strong ? 'ink' : 'muted'}>
        {label}
      </AppText>
      <AppText variant={strong ? 'bodyStrong' : 'body'} tabular>
        {value}
      </AppText>
    </Row>
  );

  return (
    <Sheet
      title={t('payTitle', { month: monthName(month) })}
      footer={
        existing ? (
          <SecondaryButton
            label={t('markUnpaid')}
            tone="danger"
            onPress={() => {
              unmarkPaid(existing.id);
              router.back();
            }}
          />
        ) : (
          <PrimaryButton label={t('confirmPaid')} icon="check" onPress={confirm} />
        )
      }
    >
      <ListRow title={staff.name} subtitle={t('salaryFor', { month: monthName(month) })} />
      <View>
        {line(t('baseSalary'), money(b.gross))}
        {b.deductions > 0 ? line(t('deductionsLabel'), `−${money(b.deductions)}`) : null}
        {b.loanInstallments > 0 ? line(t('loanInstallment'), `−${money(b.loanInstallments)}`) : null}
        <Divider style={{ marginVertical: 6 }} />
        {line(t('amountToPay'), money(b.net), true)}
      </View>

      {existing ? (
        <Note>{t('alreadyPaid', { amount: money(existing.amount), date: date(existing.paidOn), method: t(`method_${existing.method}`) })}</Note>
      ) : (
        <>
          <TextField nativeID="pay-amount" label={t('amount')} value={amount} onChangeText={setAmount} keyboardType="numeric" suffix={t('sar')} error={error} />
          <DateField nativeID="pay-date" label={t('paidOnDate')} value={paidOn} onChange={setPaidOn} />
          <View>
            <FieldLabel label={t('method')} />
            <ChoiceChips
              options={[
                { value: 'bank' as const, label: t('method_bank') },
                { value: 'cash' as const, label: t('method_cash') },
              ]}
              value={method}
              onChange={setMethod}
            />
          </View>
        </>
      )}
    </Sheet>
  );
}
