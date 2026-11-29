import type { BenefitType, DocumentType } from '@/data/types';
import type { I18n } from '@/i18n';
import { expiryLevel } from '@/lib/payroll';
import type { IconName } from './Icon';
import type { Tone } from './ui';

export function toneForDays(days: number): Tone {
  const level = expiryLevel(days);
  if (level === 'expired' || level === 'soon') return 'danger';
  if (level === 'upcoming') return 'warning';
  return 'success';
}

/** "Expires in 21 days", "Expired 3 days ago", or "Valid until 12 Mar 2027" when far away. */
export function expiryText(i18n: I18n, days: number, date: string, kind: 'document' | 'contract' = 'document') {
  if (days === 0) return i18n.t('expiresToday');
  if (days < 0) return i18n.plural(kind === 'contract' ? 'endedDaysAgo' : 'expiredDaysAgo', -days);
  if (days > 90) return i18n.t('validUntil', { date: i18n.date(date) });
  return i18n.plural(kind === 'contract' ? 'endsInDays' : 'expiresInDays', days);
}

/** Asset dates: oil changes are "due/overdue"; papers and warranties "expire". */
export function assetDateText(i18n: I18n, kind: string, days: number, date: string) {
  if (kind !== 'oil') return expiryText(i18n, days, date);
  if (days < 0) return i18n.plural('overdueDays', -days);
  if (days === 0) return i18n.t('dueToday');
  if (days > 90) return i18n.t('validUntil', { date: i18n.date(date) });
  return i18n.plural('dueInDays', days);
}

/** Parse a typed amount like "2,500" → 2500. Returns NaN for anything else. */
export function parseAmount(value: string): number {
  const cleaned = value.replace(/[,\s]/g, '').replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)));
  if (!/^\d+(\.\d+)?$/.test(cleaned)) return NaN;
  return Number(cleaned);
}

export const BENEFIT_ICON: Record<BenefitType, IconName> = {
  ticket: 'plane',
  insurance: 'shield',
  medical: 'pulse',
  iqama: 'idCard',
  visa: 'stamp',
  other: 'gift',
};

export const DOCUMENT_ICON: Record<DocumentType, IconName> = {
  passport: 'passport',
  iqama: 'idCard',
  contract: 'doc',
  medical: 'pulse',
  receipt: 'receipt',
  warranty: 'shield',
  manual: 'book',
  registration: 'car',
  insurance: 'shield',
  drawing: 'ruler',
  other: 'doc',
};
