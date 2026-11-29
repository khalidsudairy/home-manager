// Leave, the staff calendar, daily tasks and the clearance letter.

import type { Clearance, ClearanceLine, Leave, LeaveType, Loan, SalaryPayment, Staff, StaffData, StaffTask, TaskCompletion } from '@/data/types';
import { addDays, daysBetween, parseISODate, type ISODate } from './dates';
import { loanBalance, monthBreakdown, employedMonths, paymentFor, salaryForMonth } from './payroll';

/** Days in a leave, both ends included. */
export function leaveDays(l: Pick<Leave, 'start' | 'end'>): number {
  return Math.max(daysBetween(l.start, l.end) + 1, 0);
}

/** Days of each leave type taken within a calendar year (leaves crossing the year are split). */
export function daysTakenInYear(leaves: Leave[], staffId: string, year: number): Record<LeaveType, number> {
  const out: Record<LeaveType, number> = { annual: 0, sick: 0, emergency: 0, unpaid: 0 };
  const yStart = `${year}-01-01`;
  const yEnd = `${year}-12-31`;
  for (const l of leaves) {
    if (l.staffId !== staffId) continue;
    const s = l.start > yStart ? l.start : yStart;
    const e = l.end < yEnd ? l.end : yEnd;
    if (s <= e) out[l.type] += leaveDays({ start: s, end: e });
  }
  return out;
}

export function overlaps(a: Pick<Leave, 'start' | 'end'>, b: Pick<Leave, 'start' | 'end'>): boolean {
  return a.start <= b.end && b.start <= a.end;
}

export type Overlap = { a: Leave; b: Leave; start: ISODate; end: ISODate };

/** Pairs of leaves by different people that share at least one day, upcoming or current only. */
export function leaveOverlaps(leaves: Leave[], today: ISODate): Overlap[] {
  const live = leaves.filter((l) => l.end >= today).sort((x, y) => x.start.localeCompare(y.start));
  const out: Overlap[] = [];
  for (let i = 0; i < live.length; i++) {
    for (let j = i + 1; j < live.length; j++) {
      const a = live[i];
      const b = live[j];
      if (a.staffId !== b.staffId && overlaps(a, b)) {
        out.push({ a, b, start: a.start > b.start ? a.start : b.start, end: a.end < b.end ? a.end : b.end });
      }
    }
  }
  return out;
}

export function onLeave(leaves: Leave[], staffId: string, date: ISODate): Leave | undefined {
  return leaves.find((l) => l.staffId === staffId && l.start <= date && date <= l.end);
}

/** Tasks a staff member should do on a date. */
export function tasksForDay(tasks: StaffTask[], date: ISODate, staffId?: string): StaffTask[] {
  const weekday = parseISODate(date).getDay();
  return tasks.filter((t) => {
    if (!t.active || (staffId && t.staffId !== staffId)) return false;
    if (t.repeat === 'daily') return true;
    if (t.repeat === 'weekly') return (t.weekdays ?? []).includes(weekday);
    return t.dueDate === date;
  });
}

export function isDone(completions: TaskCompletion[], taskId: string, date: ISODate): TaskCompletion | undefined {
  return completions.find((c) => c.taskId === taskId && c.date === date);
}

/**
 * Starting lines for a clearance letter, from the records. Amounts the law decides (end-of-service
 * award, leave pay) are left for the Admin to fill in, because the rules must be checked, not guessed.
 */
export function defaultClearanceLines(staff: Staff, data: StaffData & { leaves: Leave[] }, lastDay: ISODate, newId: () => string): ClearanceLine[] {
  const lines: ClearanceLine[] = [];
  const months = employedMonths({ ...staff, status: 'left', endDate: lastDay });
  const unpaid = months.filter((m) => !paymentFor(data.payments, staff.id, m));
  for (const m of unpaid) {
    const b = monthBreakdown(staff, m, data);
    lines.push({ id: newId(), labelEn: `Salary for ${m}`, labelAr: `راتب ${m}`, amount: b.gross, kind: 'owed' });
  }
  lines.push({ id: newId(), labelEn: 'End-of-service award', labelAr: 'مكافأة نهاية الخدمة', amount: 0, kind: 'owed' });
  lines.push({ id: newId(), labelEn: 'Unused annual leave', labelAr: 'رصيد الإجازة السنوية', amount: 0, kind: 'owed' });
  lines.push({ id: newId(), labelEn: 'Return ticket', labelAr: 'تذكرة العودة', amount: 0, kind: 'owed' });
  const loansLeft = data.loans
    .filter((l: Loan) => l.staffId === staff.id)
    .reduce((sum, l) => sum + loanBalance(l, data.payments as SalaryPayment[]), 0);
  // Installments for the unpaid months are part of those months' gross; deduct what is left on loans.
  if (loansLeft > 0) lines.push({ id: newId(), labelEn: 'Outstanding loan balance', labelAr: 'المتبقي من السلف', amount: loansLeft, kind: 'deducted' });
  return lines;
}

export function clearanceTotal(c: Pick<Clearance, 'lines'>): number {
  return c.lines.reduce((s, l) => s + (l.kind === 'owed' ? l.amount : -l.amount), 0);
}

/** Salary for the day rate used to suggest leave pay (monthly ÷ 30). */
export function dailyRate(staff: Staff, date: ISODate): number {
  return Math.round((salaryForMonth(staff, date.slice(0, 7)) / 30) * 100) / 100;
}

export { addDays };
