// Spending maths: totals, breakdowns, budgets, duplicates, cash floats, bills and CSV export.

import type { AllData, Bill, BillStatement, Budget, CashTransaction, Expense, ID, Subscription } from '@/data/types';
import { addDays, addMonths, daysBetween, monthKeyOf, type ISODate, type MonthKey } from './dates';

/** Expenses that count in totals: approved ones (pending staff expenses wait for an Admin). */
export function counted(expenses: Expense[]): Expense[] {
  return expenses.filter((e) => e.status === 'approved');
}

export function inMonth(expenses: Expense[], month: MonthKey): Expense[] {
  return expenses.filter((e) => monthKeyOf(e.date) === month);
}

export function total(expenses: Expense[]): number {
  return round2(expenses.reduce((s, e) => s + e.amount, 0));
}

export function round2(n: number): number {
  return Math.round(n * 100) / 100;
}

export type Slice = { key: string; amount: number; count: number };

export function groupBy(expenses: Expense[], keyOf: (e: Expense) => string | undefined): Slice[] {
  const map = new Map<string, Slice>();
  for (const e of expenses) {
    const key = keyOf(e) ?? '';
    const s = map.get(key) ?? { key, amount: 0, count: 0 };
    s.amount += e.amount;
    s.count += 1;
    map.set(key, s);
  }
  return [...map.values()].map((s) => ({ ...s, amount: round2(s.amount) })).sort((a, b) => b.amount - a.amount);
}

/** Totals for the last `count` months ending at `end`, oldest first. */
export function monthlyTotals(expenses: Expense[], end: MonthKey, count: number): { month: MonthKey; amount: number }[] {
  const out: { month: MonthKey; amount: number }[] = [];
  for (let i = count - 1; i >= 0; i--) {
    const m = addMonths(end, -i);
    out.push({ month: m, amount: total(inMonth(expenses, m)) });
  }
  return out;
}

export type BudgetStatus = { budget: Budget; spent: number; fraction: number; level: 'ok' | 'warning' | 'over' };

export function budgetStatus(budgets: Budget[], expenses: Expense[], month: MonthKey): BudgetStatus[] {
  const monthExpenses = counted(inMonth(expenses, month));
  return budgets.map((budget) => {
    const spent = total(monthExpenses.filter((e) => e.categoryId === budget.categoryId));
    const fraction = budget.monthlyLimit > 0 ? spent / budget.monthlyLimit : 0;
    return { budget, spent, fraction, level: fraction >= 1 ? 'over' : fraction >= 0.8 ? 'warning' : 'ok' };
  });
}

/** Another expense that looks like the same receipt: same QR, or same store + date + amount. */
export function findDuplicate(expenses: Expense[], draft: Pick<Expense, 'date' | 'amount' | 'storeId' | 'receipt'> & { id?: ID }): Expense | undefined {
  return expenses.find((e) => {
    if (draft.id && e.id === draft.id) return false;
    const q1 = e.receipt?.qr;
    const q2 = draft.receipt?.qr;
    if (q1 && q2 && q1.vatNumber === q2.vatNumber && q1.timestamp === q2.timestamp && q1.total === q2.total) return true;
    return !!draft.storeId && e.storeId === draft.storeId && e.date === draft.date && Math.abs(e.amount - draft.amount) < 0.01;
  });
}

export function cashBalance(cash: CashTransaction[], staffId: ID): number {
  return round2(cash.filter((c) => c.staffId === staffId).reduce((s, c) => s + c.amount, 0));
}

/** Bill statements not yet paid, soonest due first. */
export function unpaidStatements(statements: BillStatement[]): BillStatement[] {
  return statements.filter((s) => !s.paidOn).sort((a, b) => a.dueDate.localeCompare(b.dueDate));
}

export function statementsFor(statements: BillStatement[], billId: ID): BillStatement[] {
  return statements.filter((s) => s.billId === billId).sort((a, b) => a.month.localeCompare(b.month));
}

/** Flags a statement that is much higher than the same bill's average (possible leak or fault). */
export function isUnusual(statement: BillStatement, history: BillStatement[]): boolean {
  const others = history.filter((s) => s.id !== statement.id && s.month < statement.month).slice(-6);
  if (others.length < 3) return false;
  const avg = others.reduce((s, x) => s + x.amount, 0) / others.length;
  return statement.amount > avg * 1.6;
}

export function nextRenewal(sub: Subscription): ISODate {
  if (sub.cycle === 'yearly') {
    const [y, m, d] = sub.nextRenewal.split('-').map(Number);
    return `${y + 1}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
  }
  const next = addMonths(monthKeyOf(sub.nextRenewal), 1);
  const day = Number(sub.nextRenewal.slice(8, 10));
  const [y, m] = next.split('-').map(Number);
  const last = new Date(y, m, 0).getDate();
  return `${next}-${String(Math.min(day, last)).padStart(2, '0')}`;
}

export function monthlyCost(sub: Subscription): number {
  return sub.cycle === 'yearly' ? round2(sub.amount / 12) : sub.amount;
}

export function dueSoon<T>(items: T[], dateOf: (t: T) => ISODate | undefined, today: ISODate, withinDays: number): T[] {
  return items.filter((t) => {
    const d = dateOf(t);
    return !!d && daysBetween(today, d) <= withinDays;
  });
}

export function billLabel(bill: Bill | undefined): string {
  return bill ? bill.name : '';
}

function csvCell(value: string | number | undefined): string {
  const s = value === undefined ? '' : String(value);
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}

/** CSV for a month of expenses (opens in Excel). */
export function expensesCSV(data: Pick<AllData, 'stores' | 'categories' | 'properties'>, expenses: Expense[], labels: { property: (id: string) => string; category: (id: string) => string }): string {
  const header = ['Date', 'Amount (SAR)', 'VAT', 'Store', 'Category', 'Property', 'Paid by', 'Method', 'Status', 'Note'];
  const rows = expenses
    .slice()
    .sort((a, b) => a.date.localeCompare(b.date))
    .map((e) => [
      e.date,
      e.amount.toFixed(2),
      e.vat?.toFixed(2),
      data.stores.find((s) => s.id === e.storeId)?.name,
      labels.category(e.categoryId),
      labels.property(e.propertyId),
      e.paidByName,
      e.method,
      e.status,
      e.note,
    ]);
  // A byte-order mark makes Excel read Arabic text correctly.
  return '﻿' + [header, ...rows].map((r) => r.map(csvCell).join(',')).join('\n');
}

export { addDays };
