// App state. For now it lives on the device (localStorage on the web, AsyncStorage on phones).
// The shape mirrors the planned database tables so it can move to a server without UI changes.

import AsyncStorage from '@react-native-async-storage/async-storage';
import { create } from 'zustand';
import { createJSONStorage, persist, type StateStorage } from 'zustand/middleware';

import type { Lang } from '@/i18n';
import { monthKeyOf, todayISO, type ISODate, type MonthKey } from '@/lib/dates';
import type { AccentKey, ModePreference } from '@/theme/tokens';
import { buildSeed } from './seed';
import type {
  Benefit,
  BenefitType,
  Deduction,
  DocumentType,
  ID,
  Loan,
  PaymentMethod,
  Property,
  PropertyKind,
  SalaryPayment,
  Staff,
  StaffDocument,
  StaffRole,
} from './types';

export const newId = (prefix: string) =>
  `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;

const HUE_COUNT = 8;

export type StaffInput = {
  name: string;
  role: StaffRole;
  nationality: string;
  phone?: string;
  startDate: ISODate;
  salary: number;
  propertyIds: ID[];
  mainPropertyId: ID;
  status: 'active' | 'left';
  endDate?: ISODate;
  iqama?: { number: string; expiry: ISODate };
  passport?: { number: string; expiry: ISODate };
  contract?: { start: ISODate; end: ISODate };
};

type Settings = { accent: AccentKey; mode: ModePreference; lang: Lang };

type State = {
  session: { signedIn: boolean; email?: string };
  settings: Settings;
  householdName: string;
  properties: Property[];
  activeProperty: ID | 'all';
  staff: Staff[];
  payments: SalaryPayment[];
  deductions: Deduction[];
  loans: Loan[];
  benefits: Benefit[];
  documents: StaffDocument[];
};

type Actions = {
  signIn: (email: string) => void;
  signOut: () => void;
  setAccent: (accent: AccentKey) => void;
  setMode: (mode: ModePreference) => void;
  setLang: (lang: Lang) => void;
  setActiveProperty: (id: ID | 'all') => void;
  addProperty: (name: string, kind: PropertyKind) => void;
  addStaff: (input: StaffInput) => ID;
  updateStaff: (id: ID, input: StaffInput) => void;
  markPaid: (p: { staffId: ID; month: MonthKey; amount: number; paidOn: ISODate; method: PaymentMethod }) => void;
  unmarkPaid: (paymentId: ID) => void;
  addRaise: (staffId: ID, effectiveMonth: MonthKey, amount: number, note?: string) => void;
  addLoan: (l: Omit<Loan, 'id'>) => void;
  addDeduction: (d: Omit<Deduction, 'id'>) => void;
  addBenefit: (b: { staffId: ID; date: ISODate; type: BenefitType; amount: number; note?: string }) => void;
  addDocument: (d: { staffId: ID; name: string; type: DocumentType; expiry?: ISODate; fileName?: string }) => void;
  extendContract: (staffId: ID, newEnd: ISODate, note?: string) => void;
  resetSampleData: () => void;
};

export type AppState = State & Actions;

function seededData() {
  const seed = buildSeed();
  return {
    properties: seed.properties,
    staff: seed.staff,
    payments: seed.payments,
    deductions: seed.deductions,
    loans: seed.loans,
    benefits: seed.benefits,
    documents: seed.documents,
  };
}

/** Storage that never throws: private windows and blocked storage just mean nothing is saved. */
const safeStorage: StateStorage = {
  getItem: async (name) => {
    try {
      return await AsyncStorage.getItem(name);
    } catch {
      return null;
    }
  },
  setItem: async (name, value) => {
    try {
      await AsyncStorage.setItem(name, value);
    } catch {
      // ignore
    }
  },
  removeItem: async (name) => {
    try {
      await AsyncStorage.removeItem(name);
    } catch {
      // ignore
    }
  },
};

function applyInput(base: Staff, input: StaffInput): Staff {
  const levels = [...base.salaryLevels].sort((a, b) => a.effectiveMonth.localeCompare(b.effectiveMonth));
  const startMonth = monthKeyOf(input.startDate);
  if (levels.length === 0) {
    levels.push({ id: newId('sl'), effectiveMonth: startMonth, amount: input.salary });
  } else {
    // The form edits the starting salary; raises stay as they are.
    levels[0] = { ...levels[0], effectiveMonth: startMonth, amount: levels.length === 1 ? input.salary : levels[0].amount };
  }
  return {
    ...base,
    name: input.name.trim(),
    role: input.role,
    nationality: input.nationality.trim(),
    phone: input.phone?.trim() || undefined,
    startDate: input.startDate,
    status: input.status,
    endDate: input.status === 'left' ? input.endDate : undefined,
    propertyIds: input.propertyIds,
    mainPropertyId: input.propertyIds.includes(input.mainPropertyId) ? input.mainPropertyId : input.propertyIds[0],
    salaryLevels: levels,
    iqama: input.iqama,
    passport: input.passport,
    contract: input.contract
      ? { start: input.contract.start, end: input.contract.end, extensions: base.contract?.extensions ?? [] }
      : undefined,
  };
}

export const useStore = create<AppState>()(
  persist(
    (set, get) => ({
      session: { signedIn: false },
      settings: { accent: 'coral', mode: 'system', lang: 'en' },
      householdName: '',
      activeProperty: 'all',
      ...seededData(),

      signIn: (email) => set({ session: { signedIn: true, email: email.trim() } }),
      signOut: () => set({ session: { signedIn: false } }),
      setAccent: (accent) => set((s) => ({ settings: { ...s.settings, accent } })),
      setMode: (mode) => set((s) => ({ settings: { ...s.settings, mode } })),
      setLang: (lang) => set((s) => ({ settings: { ...s.settings, lang } })),
      setActiveProperty: (id) => set({ activeProperty: id }),
      addProperty: (name, kind) =>
        set((s) => ({ properties: [...s.properties, { id: newId('prop'), name: name.trim(), kind }] })),

      addStaff: (input) => {
        const id = newId('staff');
        const base: Staff = {
          id,
          name: '',
          role: input.role,
          nationality: '',
          startDate: input.startDate,
          status: 'active',
          propertyIds: [],
          mainPropertyId: input.mainPropertyId,
          salaryLevels: [],
          hue: get().staff.length % HUE_COUNT,
        };
        set((s) => ({ staff: [...s.staff, applyInput(base, input)] }));
        return id;
      },
      updateStaff: (id, input) =>
        set((s) => ({ staff: s.staff.map((st) => (st.id === id ? applyInput(st, input) : st)) })),

      markPaid: ({ staffId, month, amount, paidOn, method }) =>
        set((s) => ({
          payments: [
            ...s.payments.filter((p) => !(p.staffId === staffId && p.month === month)),
            { id: newId('pay'), staffId, month, amount, paidOn, method },
          ],
        })),
      unmarkPaid: (paymentId) => set((s) => ({ payments: s.payments.filter((p) => p.id !== paymentId) })),

      addRaise: (staffId, effectiveMonth, amount, note) =>
        set((s) => ({
          staff: s.staff.map((st) =>
            st.id === staffId
              ? {
                  ...st,
                  salaryLevels: [
                    ...st.salaryLevels.filter((l) => l.effectiveMonth !== effectiveMonth),
                    { id: newId('sl'), effectiveMonth, amount, note: note?.trim() || undefined },
                  ],
                }
              : st,
          ),
        })),
      addLoan: (l) => set((s) => ({ loans: [...s.loans, { ...l, id: newId('loan') }] })),
      addDeduction: (d) => set((s) => ({ deductions: [...s.deductions, { ...d, id: newId('ded') }] })),
      addBenefit: (b) =>
        set((s) => ({ benefits: [...s.benefits, { ...b, note: b.note?.trim() || undefined, id: newId('ben') }] })),
      addDocument: (d) =>
        set((s) => ({
          documents: [...s.documents, { ...d, name: d.name.trim(), id: newId('doc'), addedOn: todayISO() }],
        })),
      extendContract: (staffId, newEnd, note) =>
        set((s) => ({
          staff: s.staff.map((st) =>
            st.id === staffId && st.contract
              ? {
                  ...st,
                  contract: {
                    ...st.contract,
                    extensions: [
                      ...st.contract.extensions,
                      { id: newId('ext'), newEnd, addedOn: todayISO(), note: note?.trim() || undefined },
                    ],
                  },
                }
              : st,
          ),
        })),
      resetSampleData: () => set({ ...seededData(), activeProperty: 'all' }),
    }),
    {
      name: 'home-manager-v1',
      version: 1,
      storage: createJSONStorage(() => safeStorage),
    },
  ),
);

/** Staff visible under the property switcher. */
export function inProperty(staff: Staff, active: ID | 'all') {
  return active === 'all' || staff.propertyIds.includes(active);
}
