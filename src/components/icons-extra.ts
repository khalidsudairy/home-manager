import type { ProjectKind, ProviderTrade } from '@/data/types';

export const TRADE_ICON: Record<ProviderTrade, string> = {
  plumber: 'droplet',
  electrician: 'bolt',
  ac: 'snowflake',
  pest: 'shield',
  cleaning: 'sparkles',
  carpenter: 'hammer',
  painter: 'palette',
  mechanic: 'car',
  landscaping: 'leaf',
  contractor: 'building',
  other: 'wrench',
};

export const PROJECT_ICON: Record<ProjectKind, string> = { landscape: 'leaf', facelift: 'building', roof: 'home', interior: 'palette', renovation: 'hammer', other: 'clipboard' };

export function projectSpent(expenses: { amount: number; status: string; links?: { projectId?: string } }[], projectId: string) {
  return expenses.filter((e) => e.links?.projectId === projectId && e.status === 'approved').reduce((s, e) => s + e.amount, 0);
}

