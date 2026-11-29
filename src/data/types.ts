import type { ISODate, MonthKey } from '@/lib/dates';

export type ID = string;

export type PropertyKind = 'home' | 'farm' | 'apartment' | 'restHouse' | 'other';

export type Property = {
  id: ID;
  name: string;
  kind: PropertyKind;
};

export type StaffRole =
  | 'driver'
  | 'cook'
  | 'nanny'
  | 'housekeeper'
  | 'gardener'
  | 'security'
  | 'farmWorker'
  | 'other';

export const STAFF_ROLES: StaffRole[] = [
  'driver',
  'cook',
  'nanny',
  'housekeeper',
  'gardener',
  'security',
  'farmWorker',
  'other',
];

/** One entry per salary level. The first entry is the starting salary; later entries are raises. */
export type SalaryLevel = {
  id: ID;
  effectiveMonth: MonthKey;
  amount: number;
  note?: string;
};

export type ContractExtension = {
  id: ID;
  newEnd: ISODate;
  addedOn: ISODate;
  note?: string;
};

export type Staff = {
  id: ID;
  name: string;
  role: StaffRole;
  nationality: string;
  phone?: string;
  startDate: ISODate;
  status: 'active' | 'left';
  endDate?: ISODate;
  propertyIds: ID[];
  mainPropertyId: ID;
  salaryLevels: SalaryLevel[];
  iqama?: { number: string; expiry: ISODate };
  passport?: { number: string; expiry: ISODate };
  contract?: { start: ISODate; end: ISODate; extensions: ContractExtension[] };
  /** Picks the avatar gradient. */
  hue: number;
};

export type PaymentMethod = 'cash' | 'bank';

export type SalaryPayment = {
  id: ID;
  staffId: ID;
  month: MonthKey;
  amount: number;
  paidOn: ISODate;
  method: PaymentMethod;
};

export type Deduction = {
  id: ID;
  staffId: ID;
  month: MonthKey;
  amount: number;
  reason: string;
};

export type Loan = {
  id: ID;
  staffId: ID;
  date: ISODate;
  amount: number;
  installment: number;
  startMonth: MonthKey;
  reason?: string;
};

export type BenefitType = 'ticket' | 'insurance' | 'medical' | 'iqama' | 'visa' | 'other';

export const BENEFIT_TYPES: BenefitType[] = ['ticket', 'insurance', 'medical', 'iqama', 'visa', 'other'];

export type Benefit = {
  id: ID;
  staffId: ID;
  date: ISODate;
  type: BenefitType;
  amount: number;
  note?: string;
};

export type DocumentType = 'passport' | 'iqama' | 'contract' | 'medical' | 'other';

export const DOCUMENT_TYPES: DocumentType[] = ['passport', 'iqama', 'contract', 'medical', 'other'];

export type StaffDocument = {
  id: ID;
  staffId: ID;
  name: string;
  type: DocumentType;
  addedOn: ISODate;
  expiry?: ISODate;
  pages?: number;
  fileName?: string;
};

export type StaffData = {
  staff: Staff[];
  payments: SalaryPayment[];
  deductions: Deduction[];
  loans: Loan[];
  benefits: Benefit[];
  documents: StaffDocument[];
};
