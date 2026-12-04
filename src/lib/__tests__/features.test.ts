import { describe, expect, it } from 'vitest';

import type { Asset, BillStatement, Expense, Leave, Subscription } from '@/data/types';
import { assetDates, estimatedValue, nextDueAfter, oilChangeDue } from '@/lib/assets';
import { nationalityAdjective, nationalityLabel } from '@/lib/nationalities';
import { budgetStatus, expensesCSV, findDuplicate, isUnusual, monthlyTotals, nextRenewal } from '@/lib/expenses';
import { bestMatch, normalize, similarity } from '@/lib/match';
import { daysTakenInYear, leaveDays, leaveOverlaps, tasksForDay } from '@/lib/staffExtras';
import { decodeZatcaQR, encodeZatcaQR, qrDate } from '@/lib/zatca';

const exp = (p: Partial<Expense>): Expense => ({
  id: Math.random().toString(36), date: '2026-11-10', amount: 100, categoryId: 'cat-groceries', propertyId: 'p',
  method: 'mada', paidByName: 'You', status: 'approved', source: 'manual', ...p,
});

describe('ZATCA QR', () => {
  it('round-trips seller, VAT number, time and totals, including Arabic names', () => {
    const q = { seller: 'بنده للتجزئة', vatNumber: '300000000000003', timestamp: '2026-11-28T18:42:10Z', total: 115, vat: 15 };
    const decoded = decodeZatcaQR(encodeZatcaQR(q));
    expect(decoded).toEqual(q);
    expect(decoded && qrDate(decoded)).toBe('2026-11-28');
  });
  it('rejects text that is not a ZATCA payload', () => {
    expect(decodeZatcaQR('hello world')).toBeNull();
    expect(decodeZatcaQR('https://example.com')).toBeNull();
  });
});

describe('name matching', () => {
  const items = [{ name: 'Tomatoes' }, { name: 'Panda' }, { name: 'Dish soap' }, { name: 'طماطم' }];
  it('normalizes Arabic letter forms', () => {
    expect(normalize('أحمد')).toBe(normalize('احمد'));
  });
  it('matches small typos and longer store names', () => {
    expect(bestMatch('tomatos', items, (i) => [i.name])?.item.name).toBe('Tomatoes');
    expect(bestMatch('Panda supermarket', items, (i) => [i.name])?.item.name).toBe('Panda');
    expect(bestMatch('طماطيم', items, (i) => [i.name])?.item.name).toBe('طماطم');
    expect(bestMatch('Batteries', items, (i) => [i.name])).toBeNull();
  });
  it('scores identical names as 1', () => {
    expect(similarity('Dish Soap', 'dish soap')).toBe(1);
  });
});

describe('expenses', () => {
  it('totals months and checks budgets', () => {
    const list = [exp({ amount: 900 }), exp({ amount: 900 }), exp({ amount: 50, date: '2026-10-02' }), exp({ amount: 500, status: 'pending' })];
    expect(monthlyTotals(list.filter((e) => e.status === 'approved'), '2026-11', 2)).toEqual([
      { month: '2026-10', amount: 50 },
      { month: '2026-11', amount: 1800 },
    ]);
    const [b] = budgetStatus([{ id: 'b', categoryId: 'cat-groceries', monthlyLimit: 2000 }], list, '2026-11');
    expect(b.spent).toBe(1800);
    expect(b.level).toBe('warning');
  });
  it('finds the same receipt logged twice', () => {
    const a = exp({ storeId: 'st', amount: 96.5, date: '2026-11-28' });
    expect(findDuplicate([a], { storeId: 'st', amount: 96.5, date: '2026-11-28' })).toBe(a);
    expect(findDuplicate([a], { storeId: 'st', amount: 96.5, date: '2026-11-27' })).toBeUndefined();
  });
  it('spots an unusually high bill', () => {
    const mk = (month: string, amount: number): BillStatement => ({ id: month, billId: 'b', month, amount, dueDate: `${month}-20` });
    const history = [mk('2026-05', 300), mk('2026-06', 320), mk('2026-07', 310), mk('2026-08', 700)];
    expect(isUnusual(history[3], history)).toBe(true);
    expect(isUnusual(history[2], history)).toBe(false);
  });
  it('rolls subscriptions to the next renewal', () => {
    const sub: Subscription = { id: 's', name: 'x', amount: 10, cycle: 'monthly', nextRenewal: '2026-01-31', categoryId: 'c', method: 'credit', active: true };
    expect(nextRenewal(sub)).toBe('2026-02-28');
    expect(nextRenewal({ ...sub, cycle: 'yearly' })).toBe('2027-01-31');
  });
  it('writes CSV with quoting and a BOM for Excel', () => {
    const csv = expensesCSV({ stores: [], categories: [], properties: [] }, [exp({ note: 'Milk, eggs' })], { property: () => 'Home', category: () => 'Groceries' });
    expect(csv.startsWith('﻿Date,')).toBe(true);
    expect(csv).toContain('"Milk, eggs"');
  });
});

describe('assets', () => {
  const car: Asset = {
    id: 'a', propertyId: 'p', type: 'vehicle', name: 'Car', status: 'working', hue: 0, purchaseDate: '2024-11-01', lifeYears: 10,
    vehicle: { mileage: [{ date: '2026-08-01', km: 10000 }, { date: '2026-11-01', km: 19200 }], oilEveryKm: 5000, oilEveryMonths: 6, lastOil: { date: '2026-10-01', km: 18000 }, fahasExpiry: '2026-12-01' },
  };
  it('loses value in a straight line', () => {
    expect(estimatedValue(car, { id: 'c', assetId: 'a', purchasePrice: 120000 }, '2026-11-29')).toBe(96000);
  });
  it('predicts the oil change from distance driven', () => {
    // 9,200 km in 92 days = 100 km/day; 3,800 km left from 1 Nov → 9 Dec.
    expect(oilChangeDue(car)).toBe('2026-12-09');
  });
  it('lists dates soonest first', () => {
    expect(assetDates(car, '2026-11-29')[0].kind).toBe('fahas');
  });
  it('schedules the next recurring job', () => {
    expect(nextDueAfter({ id: 'j', propertyId: 'p', title: 't', kind: 'recurring', everyMonths: 6, status: 'open' }, '2026-11-29')).toBe('2027-05-29');
    // Shorter months use their last day, including leap years.
    expect(nextDueAfter({ id: 'j', propertyId: 'p', title: 't', kind: 'recurring', everyMonths: 6, status: 'open' }, '2026-08-31')).toBe('2027-02-28');
    expect(nextDueAfter({ id: 'j', propertyId: 'p', title: 't', kind: 'recurring', everyMonths: 6, status: 'open' }, '2027-08-31')).toBe('2028-02-29');
    expect(nextDueAfter({ id: 'j', propertyId: 'p', title: 't', kind: 'recurring', everyMonths: 1, status: 'open' }, '2026-03-31')).toBe('2026-04-30');
  });
});

describe('staff extras', () => {
  const leaves: Leave[] = [
    { id: '1', staffId: 'a', type: 'annual', start: '2026-12-20', end: '2027-01-05' },
    { id: '2', staffId: 'b', type: 'annual', start: '2027-01-03', end: '2027-01-10' },
    { id: '3', staffId: 'a', type: 'sick', start: '2026-03-01', end: '2026-03-02' },
  ];
  it('counts days including both ends and splits across years', () => {
    expect(leaveDays(leaves[0])).toBe(17);
    expect(daysTakenInYear(leaves, 'a', 2026)).toMatchObject({ annual: 12, sick: 2 });
  });
  it('warns when two people are off at the same time', () => {
    const o = leaveOverlaps(leaves, '2026-11-29');
    expect(o).toHaveLength(1);
    expect(o[0]).toMatchObject({ start: '2027-01-03', end: '2027-01-05' });
  });
  it('picks tasks for the weekday', () => {
    const tasks = [
      { id: 't1', staffId: 'a', propertyId: 'p', title: 'daily', repeat: 'daily' as const, active: true },
      { id: 't2', staffId: 'a', propertyId: 'p', title: 'fri', repeat: 'weekly' as const, weekdays: [5], active: true },
    ];
    expect(tasksForDay(tasks, '2026-11-27').map((t) => t.id)).toEqual(['t1', 't2']); // a Friday
    expect(tasksForDay(tasks, '2026-11-29').map((t) => t.id)).toEqual(['t1']);
  });
});

describe('nationalities', () => {
  it('reads a nationality typed in English or Arabic', () => {
    expect(nationalityAdjective('Philippines', 'en')).toBe('Filipino');
    expect(nationalityAdjective('Philippines', 'ar')).toBe('الفلبينية');
    expect(nationalityAdjective(' filipina ', 'ar')).toBe('الفلبينية');
    expect(nationalityAdjective('فلبينية', 'en')).toBe('Filipino');
    expect(nationalityAdjective('اندونيسيا', 'en')).toBe('Indonesian');
    expect(nationalityLabel('Sri Lankan', 'ar')).toBe('سريلانكا');
    expect(nationalityLabel('الهند', 'en')).toBe('India');
  });
  it('keeps anything it does not know as typed', () => {
    expect(nationalityAdjective('Atlantis', 'ar')).toBe('Atlantis');
    expect(nationalityLabel('', 'ar')).toBe('');
  });
});
