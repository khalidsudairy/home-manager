// Example household used by the preview. Dates are relative to "today" so reminders always look realistic.
// These are invented people and numbers, not real records.

import {
  addDays,
  addMonths,
  currentMonthKey,
  lastDayOfMonth,
  monthKeyOf,
  monthRange,
  toISODate,
  type ISODate,
} from '@/lib/dates';
import { monthBreakdown } from '@/lib/payroll';
import type { Property, SalaryPayment, Staff, StaffData } from './types';

export type SeedResult = StaffData & { properties: Property[] };

export function buildSeed(now: Date = new Date()): SeedResult {
  const today = toISODate(now);
  const thisMonth = currentMonthKey(now);
  const yearsAgo = (y: number, monthsExtra = 0, day = 1): ISODate => {
    const k = addMonths(thisMonth, -(y * 12 + monthsExtra));
    return `${k}-${String(day).padStart(2, '0')}`;
  };

  const properties: Property[] = [
    { id: 'prop-home', name: '', kind: 'home' },
    { id: 'prop-farm', name: '', kind: 'farm' },
  ];

  const driverStart = yearsAgo(4, 7, 10);
  const nannyStart = yearsAgo(3, 2, 1);
  const cookStart = yearsAgo(5, 9, 15);
  const farmStart = yearsAgo(2, 0, 20);

  const staff: Staff[] = [
    {
      id: 'staff-driver',
      name: 'Rahim Uddin',
      role: 'driver',
      nationality: 'Bangladesh',
      phone: '050 123 4567',
      startDate: driverStart,
      status: 'active',
      propertyIds: ['prop-home', 'prop-farm'],
      mainPropertyId: 'prop-home',
      salaryLevels: [
        { id: 'sl-d1', effectiveMonth: monthKeyOf(driverStart), amount: 1800 },
        { id: 'sl-d2', effectiveMonth: addMonths(monthKeyOf(driverStart), 14), amount: 2000, note: 'After first year' },
        { id: 'sl-d3', effectiveMonth: addMonths(monthKeyOf(driverStart), 33), amount: 2300, note: 'Took on farm trips' },
      ],
      iqama: { number: '2451 8890 12', expiry: addDays(today, 21) },
      passport: { number: 'BX0912734', expiry: addDays(today, 410) },
      contract: {
        start: addDays(driverStart, 730),
        end: addDays(driverStart, 1459),
        extensions: [{ id: 'ext-d1', newEnd: addDays(today, 132), addedOn: addDays(today, -230), note: 'Extended one year' }],
      },
      hue: 0,
    },
    {
      id: 'staff-nanny',
      name: 'Maria Santos',
      role: 'nanny',
      nationality: 'Philippines',
      phone: '055 987 6543',
      startDate: nannyStart,
      status: 'active',
      propertyIds: ['prop-home'],
      mainPropertyId: 'prop-home',
      salaryLevels: [
        { id: 'sl-n1', effectiveMonth: monthKeyOf(nannyStart), amount: 2000 },
        { id: 'sl-n2', effectiveMonth: addMonths(monthKeyOf(nannyStart), 12), amount: 2200 },
        { id: 'sl-n3', effectiveMonth: addMonths(monthKeyOf(nannyStart), 24), amount: 2500, note: 'Second child' },
      ],
      iqama: { number: '2398 1102 77', expiry: addDays(today, 140) },
      passport: { number: 'P4471209B', expiry: addDays(today, 74) },
      contract: {
        start: nannyStart,
        end: addDays(nannyStart, 729),
        extensions: [{ id: 'ext-n1', newEnd: addDays(today, 640), addedOn: addDays(today, -95) }],
      },
      hue: 3,
    },
    {
      id: 'staff-cook',
      name: 'Lakshmi Perera',
      role: 'cook',
      nationality: 'Sri Lanka',
      phone: '053 444 2210',
      startDate: cookStart,
      status: 'active',
      propertyIds: ['prop-home'],
      mainPropertyId: 'prop-home',
      salaryLevels: [
        { id: 'sl-c1', effectiveMonth: monthKeyOf(cookStart), amount: 1700 },
        { id: 'sl-c2', effectiveMonth: addMonths(monthKeyOf(cookStart), 13), amount: 1900 },
        { id: 'sl-c3', effectiveMonth: addMonths(monthKeyOf(cookStart), 25), amount: 2100 },
        { id: 'sl-c4', effectiveMonth: addMonths(monthKeyOf(cookStart), 37), amount: 2300 },
        { id: 'sl-c5', effectiveMonth: addMonths(monthKeyOf(cookStart), 49), amount: 2500 },
        { id: 'sl-c6', effectiveMonth: addMonths(monthKeyOf(cookStart), 61), amount: 2700, note: 'Yearly raise' },
      ],
      iqama: { number: '2310 5567 40', expiry: addDays(today, -3) },
      passport: { number: 'N8834521', expiry: addDays(today, 820) },
      contract: { start: addDays(today, -685), end: addDays(today, 45), extensions: [] },
      hue: 1,
    },
    {
      id: 'staff-farm',
      name: 'Abdul Kareem',
      role: 'farmWorker',
      nationality: 'Pakistan',
      phone: '058 300 7781',
      startDate: farmStart,
      status: 'active',
      propertyIds: ['prop-farm'],
      mainPropertyId: 'prop-farm',
      salaryLevels: [
        { id: 'sl-f1', effectiveMonth: monthKeyOf(farmStart), amount: 1500 },
        { id: 'sl-f2', effectiveMonth: addMonths(monthKeyOf(farmStart), 13), amount: 1650 },
      ],
      iqama: { number: '2477 0031 85', expiry: addDays(today, 300) },
      passport: { number: 'AK5510293', expiry: addDays(today, 900) },
      contract: { start: farmStart, end: addDays(farmStart, 729), extensions: [{ id: 'ext-f1', newEnd: addDays(farmStart, 1459), addedOn: addDays(today, -40) }] },
      hue: 2,
    },
  ];

  const loans = [
    {
      id: 'loan-d1',
      staffId: 'staff-driver',
      date: `${addMonths(thisMonth, -5)}-15`,
      amount: 3000,
      installment: 500,
      startMonth: addMonths(thisMonth, -4),
      reason: 'Family emergency at home',
    },
  ];

  const deductions = [
    { id: 'ded-n1', staffId: 'staff-nanny', month: addMonths(thisMonth, -1), amount: 160, reason: '2 days unpaid leave' },
  ];

  const benefits = [
    { id: 'ben-d1', staffId: 'staff-driver', date: `${addMonths(thisMonth, -16)}-03`, type: 'ticket' as const, amount: 2450, note: 'Dhaka return ticket' },
    { id: 'ben-d2', staffId: 'staff-driver', date: `${addMonths(thisMonth, -10)}-12`, type: 'insurance' as const, amount: 1200 },
    { id: 'ben-d3', staffId: 'staff-driver', date: `${addMonths(thisMonth, -8)}-21`, type: 'medical' as const, amount: 380, note: 'Dental' },
    { id: 'ben-d4', staffId: 'staff-driver', date: `${addMonths(thisMonth, -11)}-02`, type: 'iqama' as const, amount: 650 },
    { id: 'ben-n1', staffId: 'staff-nanny', date: `${addMonths(thisMonth, -11)}-18`, type: 'ticket' as const, amount: 2900, note: 'Manila return ticket' },
    { id: 'ben-n2', staffId: 'staff-nanny', date: `${addMonths(thisMonth, -9)}-05`, type: 'insurance' as const, amount: 1200 },
    { id: 'ben-c1', staffId: 'staff-cook', date: `${addMonths(thisMonth, -6)}-09`, type: 'visa' as const, amount: 200, note: 'Vacation to Colombo' },
    { id: 'ben-c2', staffId: 'staff-cook', date: `${addMonths(thisMonth, -6)}-09`, type: 'ticket' as const, amount: 2100 },
    { id: 'ben-f1', staffId: 'staff-farm', date: `${addMonths(thisMonth, -3)}-27`, type: 'medical' as const, amount: 540, note: 'Clinic visit' },
  ];

  const documents = staff.flatMap((s, i) => [
    { id: `doc-${s.id}-p`, staffId: s.id, name: 'Passport', type: 'passport' as const, addedOn: s.startDate, expiry: s.passport?.expiry, pages: 2 },
    { id: `doc-${s.id}-i`, staffId: s.id, name: 'Iqama', type: 'iqama' as const, addedOn: addDays(today, -120 - i * 30), expiry: s.iqama?.expiry, pages: 2 },
    { id: `doc-${s.id}-c`, staffId: s.id, name: 'Employment contract', type: 'contract' as const, addedOn: s.contract?.start ?? s.startDate, pages: 3 },
  ]);

  // Salary payments: every month up to last month is paid. This month is paid only for the nanny.
  const payments: SalaryPayment[] = [];
  for (const s of staff) {
    const months = monthRange(monthKeyOf(s.startDate), thisMonth);
    for (const m of months) {
      if (m === thisMonth && s.id !== 'staff-nanny') continue;
      const b = monthBreakdown(s, m, { deductions, loans });
      const paidOn = m === thisMonth ? addDays(today, -1) : addDays(lastDayOfMonth(m), -1);
      payments.push({
        id: `pay-${s.id}-${m}`,
        staffId: s.id,
        month: m,
        amount: b.net,
        paidOn,
        method: s.role === 'farmWorker' ? 'cash' : 'bank',
      });
    }
  }

  return { properties, staff, payments, deductions, loans, benefits, documents };
}
