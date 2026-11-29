// Stock rules: low items go onto the shopping list by themselves; stock checks are recorded.
import { daysBetween, todayISO } from '@/lib/dates';
import { newId, useStore } from './store';
import type { InventoryItem } from './types';

/** Set a stock count. If it falls to the item's low level, the item is added to the shopping list (once). */
export function setStockQuantity(item: InventoryItem, quantity: number, byName: string) {
  const s = useStore.getState();
  const next = { ...item, quantity: Math.max(0, quantity) };
  s.put('inventory', next, item.name);
  if (next.quantity <= item.lowAt) addToShoppingIfMissing(next, byName);
}

export function addToShoppingIfMissing(item: InventoryItem, byName: string) {
  const s = useStore.getState();
  const open = s.shopping.find(
    (x) => !x.done && x.propertyId === item.propertyId && (x.inventoryItemId === item.id || x.name.trim().toLowerCase() === item.name.trim().toLowerCase()),
  );
  if (!open) s.put('shopping', { id: newId('sh'), propertyId: item.propertyId, name: item.name, addedByName: byName, done: false, inventoryItemId: item.id }, item.name);
}

export function recordStockCheck(propertyId: string, byName: string, staffId?: string) {
  useStore.getState().put('stockChecks', { id: newId('chk'), propertyId, at: new Date().toISOString(), byName, staffId }, byName);
}

/** Latest stock check at a property (or any property for 'all'). */
export function lastStockCheck(propertyId: string | 'all') {
  const checks = useStore.getState().stockChecks.filter((c) => propertyId === 'all' || c.propertyId === propertyId);
  return checks.sort((a, b) => b.at.localeCompare(a.at))[0];
}

/**
 * "I'm going shopping": ask whoever does the stock check at this property to do one now.
 * Picks the staff member with a stock-check task there, else the cook, else anyone working there.
 * Returns the person asked, or null.
 */
export function requestStockCheck(propertyId: string, title: string) {
  const s = useStore.getState();
  const today = todayISO();
  const here = s.staff.filter((x) => x.status === 'active' && x.propertyIds.includes(propertyId));
  const checker =
    here.find((x) => s.tasks.some((t) => t.active && t.kind === 'stockCheck' && t.staffId === x.id && t.propertyId === propertyId)) ??
    here.find((x) => x.role === 'cook') ??
    here[0];
  if (!checker) return null;
  const already = s.tasks.find((t) => t.kind === 'stockCheck' && t.repeat === 'once' && t.dueDate === today && t.staffId === checker.id && t.active);
  if (!already) {
    s.put('tasks', { id: newId('task'), staffId: checker.id, propertyId, title, repeat: 'once', dueDate: today, active: true, kind: 'stockCheck' }, title);
  }
  return checker;
}

/** Hours since a timestamp, for "checked 2 hours ago". */
export function hoursSince(iso: string, now: Date = new Date()) {
  return Math.max(0, Math.floor((now.getTime() - new Date(iso).getTime()) / 3_600_000));
}

export function daysSinceDate(isoDate: string) {
  return daysBetween(isoDate.slice(0, 10), todayISO());
}
