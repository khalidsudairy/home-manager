import { useMemo } from 'react';
import { useShallow } from 'zustand/react/shallow';

import { makeI18n, useI18n, type I18n } from '@/i18n';
import type { Property, StaffData } from './types';
import { useStore } from './store';

/** A property's display name: what the user typed, or its type in the current language. */
export function propertyLabel(p: Property, t: I18n['t']) {
  return p.name || t(`kind_${p.kind}`);
}

export function useStaffData(): StaffData {
  return useStore(
    useShallow((s) => ({
      staff: s.staff,
      payments: s.payments,
      deductions: s.deductions,
      loans: s.loans,
      benefits: s.benefits,
      documents: s.documents,
    })),
  );
}

export function useStaffMember(id: string | undefined) {
  return useStore((s) => s.staff.find((st) => st.id === id));
}

export function usePropertyName() {
  const properties = useStore((s) => s.properties);
  const { t } = useI18n();
  return (id: string) => {
    const p = properties.find((x) => x.id === id);
    return p ? propertyLabel(p, t) : '—';
  };
}

export function useHouseholdName() {
  const name = useStore((s) => s.householdName);
  const nameAr = useStore((s) => s.householdNameAr);
  const { t, lang } = useI18n();
  return (lang === 'ar' && nameAr) || name || t('ourHome');
}

/** The household's name for English and for Arabic text (the Arabic name falls back to the English one). */
export function useHouseholdNames(): { en: string; ar: string } {
  const name = useStore((s) => s.householdName);
  const nameAr = useStore((s) => s.householdNameAr);
  return useMemo(() => ({ en: name || makeI18n('en').t('ourHome'), ar: nameAr || name || makeI18n('ar').t('ourHome') }), [name, nameAr]);
}

/** Every collection at once, for screens that combine several. */
export function useAllData() {
  return useStore(
    useShallow((s) => ({
      properties: s.properties,
      staff: s.staff,
      payments: s.payments,
      deductions: s.deductions,
      loans: s.loans,
      benefits: s.benefits,
      documents: s.documents,
      leaves: s.leaves,
      clearances: s.clearances,
      tasks: s.tasks,
      taskCompletions: s.taskCompletions,
      categories: s.categories,
      stores: s.stores,
      expenses: s.expenses,
      bills: s.bills,
      billStatements: s.billStatements,
      subscriptions: s.subscriptions,
      budgets: s.budgets,
      cash: s.cash,
      assets: s.assets,
      assetCosts: s.assetCosts,
      vehicleEvents: s.vehicleEvents,
      jobs: s.jobs,
      jobLogs: s.jobLogs,
      reports: s.reports,
      providers: s.providers,
      projects: s.projects,
      inventory: s.inventory,
      shopping: s.shopping,
      stockChecks: s.stockChecks,
    })),
  );
}

/** Display names for ids, in the current language. */
export function useLabels() {
  const { t, lang } = useI18n();
  const properties = useStore((s) => s.properties);
  const categories = useStore((s) => s.categories);
  const stores = useStore((s) => s.stores);
  const staff = useStore((s) => s.staff);
  const assets = useStore((s) => s.assets);
  const providers = useStore((s) => s.providers);
  return {
    property: (id?: string) => {
      const p = properties.find((x) => x.id === id);
      return p ? propertyLabel(p, t) : '—';
    },
    category: (id?: string) => {
      const c = categories.find((x) => x.id === id);
      return c ? (lang === 'ar' && c.nameAr ? c.nameAr : c.name) : '—';
    },
    categoryIcon: (id?: string) => categories.find((x) => x.id === id)?.icon ?? 'tag',
    store: (id?: string) => stores.find((x) => x.id === id),
    staffName: (id?: string) => staff.find((x) => x.id === id)?.name ?? '',
    asset: (id?: string) => assets.find((x) => x.id === id),
    provider: (id?: string) => providers.find((x) => x.id === id),
  };
}

/** The signed-in person's role and, for staff, their record. */
export function useRole() {
  const role = useStore((s) => s.session.role);
  const staffId = useStore((s) => s.session.staffId);
  const me = useStore((s) => s.staff.find((x) => x.id === staffId));
  return { isAdmin: role === 'admin', isStaff: role === 'staff', staffId, me };
}

/** Name used for "added by" fields. */
export function useMyName() {
  const { t } = useI18n();
  const session = useStore((s) => s.session);
  const me = useStore((s) => s.staff.find((x) => x.id === s.session.staffId));
  if (session.role === 'staff' && me) return me.name;
  return session.name || t('you');
}
