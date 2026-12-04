// Asset maths: estimated value, total cost of ownership, and the dates that need attention.

import type { Asset, AssetCost, Expense, MaintenanceLog, MaintenanceJob } from '@/data/types';
import { addDays, addMonths, daysBetween, monthKeyOf, monthsBetween, type ISODate } from './dates';

/** Straight-line value: purchase price falling to zero over `lifeYears` (default 10). */
export function estimatedValue(asset: Asset, cost: AssetCost | undefined, today: ISODate): number | null {
  if (!cost) return null;
  if (cost.valueOverride !== undefined) return cost.valueOverride;
  if (!cost.purchasePrice || !asset.purchaseDate) return cost.purchasePrice ?? null;
  const life = Math.max(asset.lifeYears ?? 10, 1);
  const months = Math.max(monthsBetween(monthKeyOf(asset.purchaseDate), monthKeyOf(today)), 0);
  const left = Math.max(1 - months / (life * 12), 0);
  return Math.round(cost.purchasePrice * left);
}

/** Price plus every linked expense and maintenance cost. */
export function totalCostOfOwnership(asset: Asset, cost: AssetCost | undefined, expenses: Expense[], jobs: MaintenanceJob[], logs: MaintenanceLog[]): number {
  const linked = expenses.filter((e) => e.links?.assetId === asset.id && e.status === 'approved').reduce((s, e) => s + e.amount, 0);
  const jobIds = new Set(jobs.filter((j) => j.assetId === asset.id).map((j) => j.id));
  // Logs that already created a linked expense are counted once, through the expense.
  const logCosts = logs.filter((l) => jobIds.has(l.jobId) && !l.expenseId).reduce((s, l) => s + (l.cost ?? 0), 0);
  return Math.round((cost?.purchasePrice ?? 0) + linked + logCosts);
}

export type AssetDate = { kind: 'warranty' | 'istimara' | 'insurance' | 'fahas' | 'oil'; date: ISODate; days: number };

export function oilChangeDue(asset: Asset): ISODate | undefined {
  const v = asset.vehicle;
  if (!v?.lastOil || !v.oilEveryMonths) return undefined;
  const byTime = `${addMonths(monthKeyOf(v.lastOil.date), v.oilEveryMonths)}-${v.lastOil.date.slice(8, 10)}`;
  // Estimate when the km limit is reached from the average distance per day.
  if (v.oilEveryKm && v.mileage.length >= 2) {
    const sorted = [...v.mileage].sort((a, b) => a.date.localeCompare(b.date));
    const first = sorted[0];
    const last = sorted[sorted.length - 1];
    const days = Math.max(daysBetween(first.date, last.date), 1);
    const perDay = (last.km - first.km) / days;
    if (perDay > 0) {
      const kmLeft = v.lastOil.km + v.oilEveryKm - last.km;
      const byKm = addDays(last.date, Math.round(kmLeft / perDay));
      return byKm < byTime ? byKm : byTime;
    }
  }
  return byTime;
}

export function latestKm(asset: Asset): number | undefined {
  const m = asset.vehicle?.mileage;
  if (!m?.length) return undefined;
  return [...m].sort((a, b) => a.date.localeCompare(b.date))[m.length - 1].km;
}

/** Dates for one asset, soonest first. */
export function assetDates(asset: Asset, today: ISODate): AssetDate[] {
  const out: AssetDate[] = [];
  const push = (kind: AssetDate['kind'], date?: ISODate) => {
    if (date) out.push({ kind, date, days: daysBetween(today, date) });
  };
  if (asset.status !== 'wishlist' && asset.status !== 'sold' && asset.status !== 'disposed') {
    push('warranty', asset.warrantyEnd);
    push('istimara', asset.vehicle?.istimaraExpiry);
    push('insurance', asset.vehicle?.insuranceExpiry);
    push('fahas', asset.vehicle?.fahasExpiry);
    push('oil', oilChangeDue(asset));
  }
  return out.sort((a, b) => a.days - b.days);
}

/** Recurring job: the next due date after it is done on `doneOn`. */
export function nextDueAfter(job: MaintenanceJob, doneOn: ISODate): ISODate | undefined {
  if (job.kind !== 'recurring' || !job.everyMonths) return undefined;
  const key = addMonths(monthKeyOf(doneOn), job.everyMonths);
  const [y, m] = key.split('-').map(Number);
  // Same day of the month, or the last day when that month is shorter (31 Aug + 6 months = 28 Feb).
  const lastDay = new Date(Date.UTC(y, m, 0)).getUTCDate();
  const day = Math.min(Number(doneOn.slice(8, 10)), lastDay);
  return `${key}-${String(day).padStart(2, '0')}`;
}

export function jobLevel(job: MaintenanceJob, today: ISODate): 'overdue' | 'soon' | 'later' | 'none' {
  if (job.status === 'done' || !job.nextDue) return 'none';
  const d = daysBetween(today, job.nextDue);
  if (d < 0) return 'overdue';
  if (d <= 14) return 'soon';
  return 'later';
}
