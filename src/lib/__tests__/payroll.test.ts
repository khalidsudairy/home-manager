import { describe, expect, it } from 'vitest';

import { buildSeed } from '@/data/seed';
import type { Loan, Staff } from '@/data/types';
import { lengthOfService, monthRange, addMonths, daysBetween } from '@/lib/dates';
import { buildAlerts, groupSalaryAlerts, isMonthPaid, loanBalance, loanInstallmentForMonth, monthBreakdown, salaryForMonth } from '@/lib/payroll';

const staff: Staff = {
  id: 's1', name: 'Test', role: 'driver', nationality: 'X', startDate: '2024-03-10', status: 'active',
  propertyIds: ['p'], mainPropertyId: 'p', hue: 0,
  salaryLevels: [
    { id: 'a', effectiveMonth: '2024-03', amount: 1800 },
    { id: 'b', effectiveMonth: '2025-01', amount: 2000 },
  ],
};

describe('dates', () => {
  it('builds month ranges across years', () => {
    expect(monthRange('2025-11', '2026-02')).toEqual(['2025-11', '2025-12', '2026-01', '2026-02']);
    expect(addMonths('2026-01', -2)).toBe('2025-11');
  });
  it('measures length of service in completed months', () => {
    expect(lengthOfService('2022-04-10', '2026-11-29')).toEqual({ years: 4, months: 7 });
    expect(lengthOfService('2022-04-30', '2022-05-29')).toEqual({ years: 0, months: 0 });
  });
  it('counts days between dates', () => {
    expect(daysBetween('2026-02-27', '2026-03-01')).toBe(2);
  });
});

describe('payroll', () => {
  it('uses the salary in effect for each month', () => {
    expect(salaryForMonth(staff, '2024-12')).toBe(1800);
    expect(salaryForMonth(staff, '2025-01')).toBe(2000);
    expect(salaryForMonth(staff, '2023-01')).toBe(1800);
  });

  it('splits a loan into installments with a smaller last one', () => {
    const loan: Loan = { id: 'l', staffId: 's1', date: '2025-01-01', amount: 1100, installment: 500, startMonth: '2025-02' };
    expect(loanInstallmentForMonth(loan, '2025-01')).toBe(0);
    expect(loanInstallmentForMonth(loan, '2025-02')).toBe(500);
    expect(loanInstallmentForMonth(loan, '2025-03')).toBe(500);
    expect(loanInstallmentForMonth(loan, '2025-04')).toBe(100);
    expect(loanInstallmentForMonth(loan, '2025-05')).toBe(0);
  });

  it('takes deductions and installments off the net pay', () => {
    const loan: Loan = { id: 'l', staffId: 's1', date: '2025-01-01', amount: 1000, installment: 500, startMonth: '2025-02' };
    const b = monthBreakdown(staff, '2025-02', { loans: [loan], deductions: [{ id: 'd', staffId: 's1', month: '2025-02', amount: 100, reason: 'x' }] });
    expect(b).toMatchObject({ gross: 2000, deductions: 100, loanInstallments: 500, net: 1400 });
  });

  it('counts a loan as repaid only for paid months', () => {
    const loan: Loan = { id: 'l', staffId: 's1', date: '2025-01-01', amount: 1000, installment: 500, startMonth: '2025-02' };
    const paid = [{ id: 'p', staffId: 's1', month: '2025-02', amount: 1500, paidOn: '2025-02-28', method: 'bank' as const }];
    expect(loanBalance(loan, paid)).toBe(500);
  });

  it('raises alerts for the sample household', () => {
    const now = new Date(2026, 10, 29);
    const seed = buildSeed(now);
    const alerts = buildAlerts(seed, '2026-11-29');
    const kinds = alerts.map((a) => `${a.kind}:${a.staffId}`);
    expect(kinds).toContain('iqama:staff-cook');
    expect(kinds).toContain('salary:staff-driver');
    expect(kinds).not.toContain('salary:staff-nanny');
  });
});

describe('salary paid before the app', () => {
  const empty = { staff: [] as Staff[], payments: [], deductions: [], loans: [], benefits: [], documents: [] };
  it('treats months up to "paid up to" as paid', () => {
    const s = { ...staff, paidThrough: '2026-09' };
    expect(isMonthPaid(s, [], '2026-09')).toBe(true);
    expect(isMonthPaid(s, [], '2026-10')).toBe(false);
    expect(isMonthPaid(staff, [], '2024-03')).toBe(false);
    expect(isMonthPaid(staff, [{ id: 'p', staffId: 's1', month: '2024-03', amount: 1800, paidOn: '2024-03-28', method: 'cash' }], '2024-03')).toBe(true);
  });
  it('raises no alerts for those months, and groups the rest per person', () => {
    const all = buildAlerts({ ...empty, staff: [staff] }, '2026-11-29').filter((a) => a.kind === 'salary');
    expect(all.length).toBe(33); // March 2024 to November 2026 (shown from the 25th)
    const grouped = groupSalaryAlerts(all);
    expect(grouped).toHaveLength(1);
    expect(grouped[0].months[0]).toBe('2024-03');
    expect(grouped[0].amount).toBe(all.reduce((n, a) => n + (a.kind === 'salary' ? a.amount : 0), 0));
    const settled = buildAlerts({ ...empty, staff: [{ ...staff, paidThrough: '2026-10' }] }, '2026-11-29').filter((a) => a.kind === 'salary');
    expect(settled.map((a) => (a.kind === 'salary' ? a.month : ''))).toEqual(['2026-11']);
  });
});
