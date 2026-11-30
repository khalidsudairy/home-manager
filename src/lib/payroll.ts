// Pure payroll and reminder logic. No React, no storage — easy to test.

import type { Benefit, Deduction, Loan, SalaryPayment, Staff, StaffData } from '@/data/types';
import {
  addMonths,
  currentMonthKey,
  daysBetween,
  type ISODate,
  monthKeyOf,
  monthRange,
  type MonthKey,
  yearOf,
} from './dates';

export function sortedLevels(staff: Staff) {
  return [...staff.salaryLevels].sort((a, b) => a.effectiveMonth.localeCompare(b.effectiveMonth));
}

/** Monthly salary in effect for a month. Months before the first level use the starting salary. */
export function salaryForMonth(staff: Staff, month: MonthKey): number {
  const levels = sortedLevels(staff);
  if (levels.length === 0) return 0;
  let amount = levels[0].amount;
  for (const level of levels) {
    if (level.effectiveMonth <= month) amount = level.amount;
  }
  return amount;
}

export function currentSalary(staff: Staff, now: Date = new Date()): number {
  return salaryForMonth(staff, currentMonthKey(now));
}

export function installmentCount(loan: Loan): number {
  if (loan.installment <= 0) return 0;
  return Math.ceil(loan.amount / loan.installment);
}

/** The installment taken from salary for a month (the last one may be smaller). */
export function loanInstallmentForMonth(loan: Loan, month: MonthKey): number {
  const count = installmentCount(loan);
  if (count === 0 || month < loan.startMonth) return 0;
  const index = monthRange(loan.startMonth, month).length - 1;
  if (index >= count) return 0;
  if (index === count - 1) return loan.amount - loan.installment * (count - 1);
  return loan.installment;
}

export function loanLastMonth(loan: Loan): MonthKey {
  return addMonths(loan.startMonth, Math.max(installmentCount(loan) - 1, 0));
}

export type MonthBreakdown = {
  month: MonthKey;
  gross: number;
  deductions: number;
  loanInstallments: number;
  net: number;
};

export function monthBreakdown(staff: Staff, month: MonthKey, data: Pick<StaffData, 'deductions' | 'loans'>): MonthBreakdown {
  const gross = salaryForMonth(staff, month);
  const deductions = data.deductions
    .filter((d) => d.staffId === staff.id && d.month === month)
    .reduce((sum, d) => sum + d.amount, 0);
  const loanInstallments = data.loans
    .filter((l) => l.staffId === staff.id)
    .reduce((sum, l) => sum + loanInstallmentForMonth(l, month), 0);
  return { month, gross, deductions, loanInstallments, net: Math.max(gross - deductions - loanInstallments, 0) };
}

/** Months the person has been employed, from their start month to their last month (or this month). */
export function employedMonths(staff: Staff, now: Date = new Date()): MonthKey[] {
  const end = staff.status === 'left' && staff.endDate ? monthKeyOf(staff.endDate) : currentMonthKey(now);
  return monthRange(monthKeyOf(staff.startDate), end);
}

export function paymentFor(payments: SalaryPayment[], staffId: string, month: MonthKey) {
  return payments.find((p) => p.staffId === staffId && p.month === month);
}

/** Paid outside the app, before the household started using it ("Salary paid up to" on the staff form). */
export function paidBeforeApp(staff: Pick<Staff, 'paidThrough'>, month: MonthKey): boolean {
  return !!staff.paidThrough && month <= staff.paidThrough;
}

/** A month needs no payment: it was paid in the app, or before the app. */
export function isMonthPaid(staff: Pick<Staff, 'id' | 'paidThrough'>, payments: SalaryPayment[], month: MonthKey): boolean {
  return paidBeforeApp(staff, month) || !!paymentFor(payments, staff.id, month);
}

/** Unpaid salary alerts grouped per person: one entry with every unpaid month and the total, oldest month first. */
export function groupSalaryAlerts(alerts: Alert[]): { staffId: string; months: MonthKey[]; amount: number }[] {
  const out = new Map<string, { staffId: string; months: MonthKey[]; amount: number }>();
  for (const a of alerts) {
    if (a.kind !== 'salary') continue;
    const g = out.get(a.staffId) ?? { staffId: a.staffId, months: [], amount: 0 };
    g.months.push(a.month);
    g.amount += a.amount;
    out.set(a.staffId, g);
  }
  return [...out.values()].map((g) => ({ ...g, months: g.months.sort() }));
}

export function paidInYear(payments: SalaryPayment[], staffId: string, year: number): number {
  return payments
    .filter((p) => p.staffId === staffId && yearOf(p.month) === year)
    .reduce((sum, p) => sum + p.amount, 0);
}

export function paidAllTime(payments: SalaryPayment[], staffId: string): number {
  return payments.filter((p) => p.staffId === staffId).reduce((sum, p) => sum + p.amount, 0);
}

export function benefitsTotal(benefits: Benefit[], staffId: string): number {
  return benefits.filter((b) => b.staffId === staffId).reduce((sum, b) => sum + b.amount, 0);
}

/** Amount of a loan already recovered: installments for months whose salary was paid. */
export function loanRepaid(loan: Loan, payments: SalaryPayment[]): number {
  return payments
    .filter((p) => p.staffId === loan.staffId)
    .reduce((sum, p) => sum + loanInstallmentForMonth(loan, p.month), 0);
}

export function loanBalance(loan: Loan, payments: SalaryPayment[]): number {
  return Math.max(loan.amount - loanRepaid(loan, payments), 0);
}

export function totalLoanBalance(loans: Loan[], payments: SalaryPayment[], staffId?: string): number {
  return loans
    .filter((l) => !staffId || l.staffId === staffId)
    .reduce((sum, l) => sum + loanBalance(l, payments), 0);
}

export function deductionsFor(deductions: Deduction[], staffId: string) {
  return deductions.filter((d) => d.staffId === staffId).sort((a, b) => b.month.localeCompare(a.month));
}

/** Effective contract end, after extensions. */
export function contractEnd(staff: Staff): ISODate | undefined {
  if (!staff.contract) return undefined;
  const ext = [...staff.contract.extensions].sort((a, b) => a.newEnd.localeCompare(b.newEnd));
  return ext.length ? ext[ext.length - 1].newEnd : staff.contract.end;
}

export type ExpiryLevel = 'expired' | 'soon' | 'upcoming' | 'ok';

export function expiryLevel(days: number): ExpiryLevel {
  if (days < 0) return 'expired';
  if (days <= 30) return 'soon';
  if (days <= 90) return 'upcoming';
  return 'ok';
}

export type Alert =
  | { kind: 'salary'; staffId: string; month: MonthKey; amount: number; sortKey: number }
  | { kind: 'iqama' | 'passport' | 'contract'; staffId: string; date: ISODate; days: number; sortKey: number };

/**
 * Things that need the Admin's attention:
 * - this month's salary not paid yet (shown from the 25th) and any earlier unpaid month,
 * - iqama, passport or contract ending within 60 days or already past.
 */
export function buildAlerts(data: StaffData, today: ISODate, staffFilter: (s: Staff) => boolean = () => true): Alert[] {
  const alerts: Alert[] = [];
  const thisMonth = monthKeyOf(today);
  const day = Number(today.slice(8, 10));
  for (const s of data.staff) {
    if (s.status !== 'active' || !staffFilter(s)) continue;
    const months = employedMonths(s, new Date(today + 'T12:00:00'));
    for (const m of months) {
      if (m === thisMonth && day < 25) continue;
      if (!isMonthPaid(s, data.payments, m)) {
        const b = monthBreakdown(s, m, data);
        alerts.push({ kind: 'salary', staffId: s.id, month: m, amount: b.net, sortKey: m < thisMonth ? -1000 : 0 });
      }
    }
    const dated: { kind: 'iqama' | 'passport' | 'contract'; date?: ISODate }[] = [
      { kind: 'iqama', date: s.iqama?.expiry },
      { kind: 'passport', date: s.passport?.expiry },
      { kind: 'contract', date: contractEnd(s) },
    ];
    for (const item of dated) {
      if (!item.date) continue;
      const days = daysBetween(today, item.date);
      if (days <= 60) alerts.push({ kind: item.kind, staffId: s.id, date: item.date, days, sortKey: days });
    }
  }
  return alerts.sort((a, b) => a.sortKey - b.sortKey);
}
