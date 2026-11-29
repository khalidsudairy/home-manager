import { useShallow } from 'zustand/react/shallow';

import { useI18n, type I18n } from '@/i18n';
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
  const { t } = useI18n();
  return name || t('ourHome');
}
