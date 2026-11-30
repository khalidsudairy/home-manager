// App state. It lives on the device (localStorage on the web, AsyncStorage on phones) and, when a
// Supabase account is connected, syncs with the `records` table (see src/sync/ and docs/DATA_MODEL.md).

import AsyncStorage from '@react-native-async-storage/async-storage';
import { create } from 'zustand';
import { createJSONStorage, persist, type StateStorage } from 'zustand/middleware';

import type { Lang } from '@/i18n';
import { monthKeyOf, todayISO, type ISODate, type MonthKey } from '@/lib/dates';
import type { AccentKey, ModePreference } from '@/theme/tokens';
import { buildSeed, emptyData } from './seed';
import {
  COLLECTIONS,
  type ActivityEntry,
  type AllData,
  type BenefitType,
  type CollectionKey,
  type CollectionTypes,
  type Deduction,
  type DocumentOwner,
  type DocumentType,
  type ID,
  type Loan,
  type PaymentMethod,
  type PropertyKind,
  type Staff,
  type StaffRole,
} from './types';

export const newId = (prefix: string) => `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;

const HUE_COUNT = 8;
const COLLECTION_KEYS = Object.keys(COLLECTIONS) as CollectionKey[];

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
  leaveAllowanceDays?: number;
  paidThrough?: string;
  iqama?: { number: string; expiry: ISODate };
  passport?: { number: string; expiry: ISODate };
  contract?: { start: ISODate; end: ISODate };
};

export type Role = 'admin' | 'staff';

type Settings = { accent: AccentKey; mode: ModePreference; lang: Lang };

/** Local changes waiting to be pushed to the server: collection → id → 'put' | 'del'. */
export type Dirty = Partial<Record<CollectionKey, Record<string, 'put' | 'del'>>>;

type Session = {
  signedIn: boolean;
  email?: string;
  name?: string;
  role: Role;
  /** When signed in as staff (or previewing as staff), which staff record this is. */
  staffId?: string;
  /** 'local' = sample data on this device; 'cloud' = a Supabase account. */
  mode: 'local' | 'cloud';
  userId?: string;
  householdId?: string;
};

type SyncState = { lastPulledAt?: string; status: 'idle' | 'syncing' | 'error' | 'offline'; message?: string; lastSyncedAt?: string };

type State = AllData & {
  session: Session;
  settings: Settings;
  householdName: string;
  /** Optional Arabic name, used in Arabic text such as the clearance letter. */
  householdNameAr: string;
  activeProperty: ID | 'all';
  dirty: Dirty;
  activity: ActivityEntry[];
  sync: SyncState;
};

type Actions = {
  /* generic */
  put: <K extends CollectionKey>(key: K, item: CollectionTypes[K], label?: string) => void;
  remove: <K extends CollectionKey>(key: K, id: ID, label?: string) => void;
  /** Apply server rows without marking them dirty (used by sync). */
  applyRemote: (rows: { key: CollectionKey; id: string; data: unknown; deleted: boolean }[]) => void;
  clearDirty: (pushed: Dirty) => void;
  setSync: (patch: Partial<SyncState>) => void;
  replaceAll: (data: AllData, householdName?: string) => void;

  /* session and settings */
  signInLocal: (email: string) => void;
  signInCloud: (s: { email: string; userId: string; householdId: string; role: Role; staffId?: string; name?: string; householdName?: string; householdNameAr?: string }) => void;
  signOut: () => void;
  previewAsStaff: (staffId: string | null) => void;
  setAccent: (accent: AccentKey) => void;
  setMode: (mode: ModePreference) => void;
  setLang: (lang: Lang) => void;
  setActiveProperty: (id: ID | 'all') => void;
  setHouseholdName: (name: string, nameAr?: string) => void;

  /* staff helpers (kept as named actions because several screens use them) */
  addProperty: (name: string, kind: PropertyKind) => void;
  addStaff: (input: StaffInput) => ID;
  updateStaff: (id: ID, input: StaffInput) => void;
  markPaid: (p: { staffId: ID; month: MonthKey; amount: number; paidOn: ISODate; method: PaymentMethod }) => void;
  unmarkPaid: (paymentId: ID) => void;
  addRaise: (staffId: ID, effectiveMonth: MonthKey, amount: number, note?: string) => void;
  addLoan: (l: Omit<Loan, 'id'>) => void;
  addDeduction: (d: Omit<Deduction, 'id'>) => void;
  addBenefit: (b: { staffId: ID; date: ISODate; type: BenefitType; amount: number; note?: string }) => void;
  addDocument: (d: { ownerType: DocumentOwner; ownerId: ID; name: string; type: DocumentType; expiry?: ISODate; fileName?: string; path?: string }) => void;
  extendContract: (staffId: ID, newEnd: ISODate, note?: string) => void;
  resetSampleData: () => void;
};

export type AppState = State & Actions;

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
    // The form edits the starting salary only while there are no raises.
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
    leaveAllowanceDays: input.leaveAllowanceDays,
    paidThrough: input.paidThrough,
    iqama: input.iqama,
    passport: input.passport,
    contract: input.contract ? { start: input.contract.start, end: input.contract.end, extensions: base.contract?.extensions ?? [] } : undefined,
  };
}

const MAX_ACTIVITY = 300;

export const useStore = create<AppState>()(
  persist(
    (set, get) => {
      const who = () => {
        const s = get().session;
        if (s.role === 'staff' && s.staffId) return get().staff.find((x) => x.id === s.staffId)?.name ?? 'Staff';
        return s.name || s.email || 'You';
      };

      const log = (collection: string, action: ActivityEntry['action'], label?: string): ActivityEntry[] => {
        const entry: ActivityEntry = { id: newId('act'), at: new Date().toISOString(), who: who(), collection, action, label: label ?? '' };
        return [entry, ...get().activity].slice(0, MAX_ACTIVITY);
      };

      const markDirty = (key: CollectionKey, id: string, op: 'put' | 'del'): Dirty => {
        const d = get().dirty;
        return { ...d, [key]: { ...(d[key] ?? {}), [id]: op } };
      };

      function put<K extends CollectionKey>(key: K, item: CollectionTypes[K], label?: string) {
        const list = get()[key] as CollectionTypes[K][];
        const exists = list.some((x) => (x as { id: string }).id === (item as { id: string }).id);
        const next = exists ? list.map((x) => ((x as { id: string }).id === (item as { id: string }).id ? item : x)) : [...list, item];
        set({ [key]: next, dirty: markDirty(key, (item as { id: string }).id, 'put'), activity: log(key, exists ? 'change' : 'add', label) } as unknown as Partial<State>);
      }

      function remove<K extends CollectionKey>(key: K, id: ID, label?: string) {
        const list = get()[key] as { id: string }[];
        set({ [key]: list.filter((x) => x.id !== id), dirty: markDirty(key, id, 'del'), activity: log(key, 'delete', label) } as unknown as Partial<State>);
      }

      const staffById = (id: ID) => get().staff.find((s) => s.id === id);

      return {
        session: { signedIn: false, role: 'admin', mode: 'local' },
        settings: { accent: 'coral', mode: 'system', lang: 'en' },
        householdName: '',
        householdNameAr: '',
        activeProperty: 'all',
        dirty: {},
        activity: [],
        sync: { status: 'idle' },
        ...buildSeed(),

        put,
        remove,
        applyRemote: (rows) => {
          const state = get();
          const patch: Partial<Record<CollectionKey, { id: string }[]>> = {};
          for (const row of rows) {
            const list = (patch[row.key] ?? (state[row.key] as { id: string }[])).filter((x) => x.id !== row.id);
            patch[row.key] = row.deleted ? list : [...list, row.data as { id: string }];
          }
          set(patch as unknown as Partial<State>);
        },
        clearDirty: (pushed) => {
          const d = { ...get().dirty };
          for (const key of Object.keys(pushed) as CollectionKey[]) {
            const left = { ...(d[key] ?? {}) };
            for (const id of Object.keys(pushed[key] ?? {})) {
              if (left[id] === pushed[key]?.[id]) delete left[id];
            }
            d[key] = left;
          }
          set({ dirty: d });
        },
        setSync: (patch) => set({ sync: { ...get().sync, ...patch } }),
        replaceAll: (data, householdName) => set({ ...data, dirty: {}, householdName: householdName ?? get().householdName }),

        signInLocal: (email) => set({ session: { signedIn: true, email: email.trim(), role: 'admin', mode: 'local' } }),
        signInCloud: (s) =>
          set({
            session: { signedIn: true, email: s.email, name: s.name, role: s.role, staffId: s.staffId, mode: 'cloud', userId: s.userId, householdId: s.householdId },
            householdName: s.householdName ?? get().householdName,
            householdNameAr: s.householdNameAr ?? get().householdNameAr,
            // A cloud household starts empty and fills from the server.
            ...(get().session.mode === 'local' || get().session.householdId !== s.householdId ? { ...emptyData(), dirty: {}, sync: { status: 'idle' as const } } : {}),
          }),
        signOut: () => set({ session: { signedIn: false, role: 'admin', mode: 'local' } }),
        previewAsStaff: (staffId) =>
          set((s) => ({ session: { ...s.session, role: staffId ? 'staff' : 'admin', staffId: staffId ?? undefined }, activeProperty: 'all' })),
        setAccent: (accent) => set((s) => ({ settings: { ...s.settings, accent } })),
        setMode: (mode) => set((s) => ({ settings: { ...s.settings, mode } })),
        setLang: (lang) => set((s) => ({ settings: { ...s.settings, lang } })),
        setActiveProperty: (id) => set({ activeProperty: id }),
        setHouseholdName: (name, nameAr) => set({ householdName: name.trim(), ...(nameAr !== undefined ? { householdNameAr: nameAr.trim() } : {}) }),

        addProperty: (name, kind) => put('properties', { id: newId('prop'), name: name.trim(), kind }, name),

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
          put('staff', applyInput(base, input), input.name);
          return id;
        },
        updateStaff: (id, input) => {
          const s = staffById(id);
          if (s) put('staff', applyInput(s, input), input.name);
        },

        markPaid: ({ staffId, month, amount, paidOn, method }) => {
          const existing = get().payments.find((p) => p.staffId === staffId && p.month === month);
          if (existing) remove('payments', existing.id);
          put('payments', { id: newId('pay'), staffId, month, amount, paidOn, method }, `${staffById(staffId)?.name ?? ''} · ${month}`);
        },
        unmarkPaid: (paymentId) => remove('payments', paymentId),

        addRaise: (staffId, effectiveMonth, amount, note) => {
          const st = staffById(staffId);
          if (!st) return;
          put(
            'staff',
            {
              ...st,
              salaryLevels: [...st.salaryLevels.filter((l) => l.effectiveMonth !== effectiveMonth), { id: newId('sl'), effectiveMonth, amount, note: note?.trim() || undefined }],
            },
            st.name,
          );
        },
        addLoan: (l) => put('loans', { ...l, id: newId('loan') }, staffById(l.staffId)?.name),
        addDeduction: (d) => put('deductions', { ...d, id: newId('ded') }, staffById(d.staffId)?.name),
        addBenefit: (b) => put('benefits', { ...b, note: b.note?.trim() || undefined, id: newId('ben') }, staffById(b.staffId)?.name),
        addDocument: (d) => put('documents', { ...d, name: d.name.trim(), id: newId('doc'), addedOn: todayISO() }, d.name),
        extendContract: (staffId, newEnd, note) => {
          const st = staffById(staffId);
          if (!st?.contract) return;
          put(
            'staff',
            { ...st, contract: { ...st.contract, extensions: [...st.contract.extensions, { id: newId('ext'), newEnd, addedOn: todayISO(), note: note?.trim() || undefined }] } },
            st.name,
          );
        },
        resetSampleData: () => set({ ...buildSeed(), activeProperty: 'all', dirty: {}, activity: [] }),
      };
    },
    {
      name: 'home-manager-v2',
      version: 2,
      storage: createJSONStorage(() => safeStorage),
      // Older saves (before all features existed) are replaced with fresh sample data.
      migrate: () => ({ ...buildSeed() }) as unknown as AppState,
    },
  ),
);

/** Staff visible under the property switcher. */
export function inProperty(staff: Staff, active: ID | 'all') {
  return active === 'all' || staff.propertyIds.includes(active);
}

/** Records with a propertyId visible under the property switcher. */
export function atProperty(item: { propertyId: ID }, active: ID | 'all') {
  return active === 'all' || item.propertyId === active;
}

export { COLLECTION_KEYS };
