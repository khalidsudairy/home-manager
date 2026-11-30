// The data contract shared by the web app, the iOS app and the Android app.
// Every type here is stored as JSON in Supabase `records.data` (see docs/DATA_MODEL.md).
// Field names are camelCase; dates are 'YYYY-MM-DD'; months are 'YYYY-MM'; money is SAR as a number.

import type { ISODate, MonthKey } from '@/lib/dates';

export type ID = string;

/**
 * A stored file or photo. With an account connected the file lives in Supabase storage at `path`
 * (bucket `household-files`); in sample-data mode a small copy is kept on the device as `dataUrl`
 * and is never synced.
 */
export type StoredFile = { path?: string; dataUrl?: string; mime?: string; size?: number };

/* ========== Properties ========== */

export type PropertyKind = 'home' | 'farm' | 'apartment' | 'restHouse' | 'other';
export const PROPERTY_KINDS: PropertyKind[] = ['home', 'farm', 'apartment', 'restHouse', 'other'];

export type Property = {
  id: ID;
  /** Empty means "show the kind in the current language". */
  name: string;
  kind: PropertyKind;
};

/* ========== Household staff ========== */

export type StaffRole = 'driver' | 'cook' | 'nanny' | 'housekeeper' | 'gardener' | 'security' | 'farmWorker' | 'other';
export const STAFF_ROLES: StaffRole[] = ['driver', 'cook', 'nanny', 'housekeeper', 'gardener', 'security', 'farmWorker', 'other'];

/** One entry per salary level. The first entry is the starting salary; later entries are raises. */
export type SalaryLevel = { id: ID; effectiveMonth: MonthKey; amount: number; note?: string };

export type ContractExtension = { id: ID; newEnd: ISODate; addedOn: ISODate; note?: string };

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
  /** All employment costs count toward this property. */
  mainPropertyId: ID;
  salaryLevels: SalaryLevel[];
  iqama?: { number: string; expiry: ISODate };
  passport?: { number: string; expiry: ISODate };
  contract?: { start: ISODate; end: ISODate; extensions: ContractExtension[] };
  /** Paid annual leave days per year. */
  leaveAllowanceDays?: number;
  /** Salary was already paid, outside the app, up to and including this month ("YYYY-MM"). Those months never show as unpaid. */
  paidThrough?: MonthKey;
  /** Profile photo (replaces the initials). */
  photo?: StoredFile;
  /** Staff login, if one was created (Supabase auth user id). */
  userId?: string;
  username?: string;
  /** Picks the avatar gradient. */
  hue: number;
};

export type PaymentMethod = 'cash' | 'bank';

export type SalaryPayment = { id: ID; staffId: ID; month: MonthKey; amount: number; paidOn: ISODate; method: PaymentMethod };

export type Deduction = { id: ID; staffId: ID; month: MonthKey; amount: number; reason: string };

export type Loan = { id: ID; staffId: ID; date: ISODate; amount: number; installment: number; startMonth: MonthKey; reason?: string };

export type BenefitType = 'ticket' | 'insurance' | 'medical' | 'iqama' | 'visa' | 'other';
export const BENEFIT_TYPES: BenefitType[] = ['ticket', 'insurance', 'medical', 'iqama', 'visa', 'other'];

export type Benefit = { id: ID; staffId: ID; date: ISODate; type: BenefitType; amount: number; note?: string };

export type LeaveType = 'annual' | 'sick' | 'emergency' | 'unpaid';
export const LEAVE_TYPES: LeaveType[] = ['annual', 'sick', 'emergency', 'unpaid'];

/** Both dates inclusive. */
export type Leave = { id: ID; staffId: ID; type: LeaveType; start: ISODate; end: ISODate; note?: string };

export type ClearanceLine = { id: ID; labelEn: string; labelAr: string; amount: number; kind: 'owed' | 'deducted' };

/** Final clearance (مخالصة نهائية) signed on screen by both sides. */
export type Clearance = {
  id: ID;
  staffId: ID;
  createdOn: ISODate;
  lastDay: ISODate;
  lines: ClearanceLine[];
  notes?: string;
  /** SVG path data of each signature, drawn on a 300×120 box. */
  employerSignature?: string;
  workerSignature?: string;
  signedOn?: ISODate;
};

export type StaffTaskRepeat = 'daily' | 'weekly' | 'once';

export type StaffTask = {
  id: ID;
  staffId: ID;
  propertyId: ID;
  title: string;
  repeat: StaffTaskRepeat;
  /** For weekly tasks: 0 = Sunday … 6 = Saturday. */
  weekdays?: number[];
  /** For one-off tasks. */
  dueDate?: ISODate;
  active: boolean;
  /** 'stockCheck' tasks open the quick stock count when ticked. */
  kind?: 'normal' | 'stockCheck';
};

export type TaskCompletion = { id: ID; taskId: ID; date: ISODate; doneBy: string };

/* ========== Documents (staff papers, asset papers, property papers, project files) ========== */

export type DocumentOwner = 'staff' | 'asset' | 'property' | 'project';
export type DocumentType = 'passport' | 'iqama' | 'contract' | 'medical' | 'receipt' | 'warranty' | 'manual' | 'registration' | 'insurance' | 'drawing' | 'other';
export const STAFF_DOCUMENT_TYPES: DocumentType[] = ['passport', 'iqama', 'contract', 'medical', 'other'];
export const ASSET_DOCUMENT_TYPES: DocumentType[] = ['receipt', 'warranty', 'manual', 'registration', 'insurance', 'drawing', 'contract', 'other'];

export type StaffDocument = {
  id: ID;
  ownerType: DocumentOwner;
  ownerId: ID;
  name: string;
  type: DocumentType;
  addedOn: ISODate;
  expiry?: ISODate;
  pages?: number;
  fileName?: string;
  /** Path in the Supabase storage bucket `household-files`. */
  path?: string;
  /** Sample-data mode only: the file itself, kept on the device. */
  dataUrl?: string;
  mime?: string;
  size?: number;
};

/* ========== Expenses ========== */

export type Category = { id: ID; name: string; nameAr?: string; icon: string; builtIn?: boolean };

export type Store = {
  id: ID;
  name: string;
  /** Icon name from the shared icon set, used when there is no logo. */
  icon: string;
  /** Hex color for the store tile. */
  color: string;
  defaultCategoryId?: ID;
  vatNumber?: string;
  /** Other spellings that should match this store (from receipts or typing). */
  aliases?: string[];
};

export type ExpenseMethod = 'cash' | 'mada' | 'credit' | 'applePay' | 'bank' | 'staffCash';
export const EXPENSE_METHODS: ExpenseMethod[] = ['mada', 'credit', 'applePay', 'cash', 'bank', 'staffCash'];

export type ExpenseStatus = 'approved' | 'pending' | 'rejected';

export type ReceiptQR = { seller: string; vatNumber: string; timestamp: string; total: number; vat: number };

export type Expense = {
  id: ID;
  date: ISODate;
  amount: number;
  vat?: number;
  storeId?: ID;
  categoryId: ID;
  propertyId: ID;
  method: ExpenseMethod;
  /** Who paid: a household member's name, or the staff member when staffId is set. */
  paidByName: string;
  paidByStaffId?: ID;
  note?: string;
  /** Text as typed before auto-correct. */
  noteOriginal?: string;
  status: ExpenseStatus;
  source: 'manual' | 'qr' | 'photo' | 'bill' | 'subscription';
  receipt?: { fileName?: string; path?: string; qr?: ReceiptQR };
  links?: { assetId?: ID; staffId?: ID; room?: string; projectId?: ID; billStatementId?: ID; subscriptionId?: ID; jobId?: ID };
  createdBy?: string;
};

export type BillKind = 'electricity' | 'water' | 'internet' | 'mobile' | 'gas' | 'rent' | 'other';
export const BILL_KINDS: BillKind[] = ['electricity', 'water', 'internet', 'mobile', 'gas', 'rent', 'other'];

/** A recurring bill account, such as the electricity account of a property. */
export type Bill = { id: ID; kind: BillKind; name: string; propertyId: ID; provider?: string; accountNumber?: string; dueDay?: number };

/** One month's bill. Paying it creates an Expense linked back to it. */
export type BillStatement = { id: ID; billId: ID; month: MonthKey; amount: number; dueDate: ISODate; paidOn?: ISODate; expenseId?: ID };

export type Subscription = {
  id: ID;
  name: string;
  amount: number;
  cycle: 'monthly' | 'yearly';
  nextRenewal: ISODate;
  categoryId: ID;
  method: ExpenseMethod;
  active: boolean;
  storeId?: ID;
};

export type Budget = { id: ID; categoryId: ID; monthlyLimit: number };

/** Cash given to a staff member and spent by them. Top-ups are positive, spending negative. */
export type CashTransaction = { id: ID; staffId: ID; date: ISODate; amount: number; kind: 'topup' | 'expense' | 'return'; expenseId?: ID; note?: string };

/* ========== Assets ========== */

export type AssetType = 'vehicle' | 'system' | 'appliance' | 'electronics' | 'smartDevice' | 'valuable' | 'property' | 'other';
export const ASSET_TYPES: AssetType[] = ['vehicle', 'system', 'appliance', 'electronics', 'smartDevice', 'valuable', 'property', 'other'];

export type AssetStatus = 'working' | 'needsRepair' | 'broken' | 'sold' | 'disposed' | 'wishlist';
export const ASSET_STATUSES: AssetStatus[] = ['working', 'needsRepair', 'broken', 'sold', 'disposed', 'wishlist'];

export type SparePart = { id: ID; name: string; spec?: string };

export type VehicleInfo = {
  plate?: string;
  vin?: string;
  istimaraExpiry?: ISODate;
  insuranceCompany?: string;
  insuranceExpiry?: ISODate;
  fahasExpiry?: ISODate;
  mileage: { date: ISODate; km: number }[];
  oilEveryKm?: number;
  oilEveryMonths?: number;
  lastOil?: { date: ISODate; km: number };
  driverStaffId?: ID;
};

/** A photo of an asset. The first one in `Asset.photos` is the cover. */
export type AssetPhoto = StoredFile & { id: ID; addedOn: ISODate };

export type Asset = {
  id: ID;
  propertyId: ID;
  type: AssetType;
  name: string;
  location?: string;
  brand?: string;
  model?: string;
  serial?: string;
  purchaseDate?: ISODate;
  storeId?: ID;
  warrantyEnd?: ISODate;
  status: AssetStatus;
  specs?: string;
  notes?: string;
  vehicle?: VehicleInfo;
  smart?: { app?: string; hub?: string };
  spareParts?: SparePart[];
  wishlist?: { link?: string; expectedPrice?: number };
  /** Years over which the estimated value falls to zero. */
  lifeYears?: number;
  photos?: AssetPhoto[];
  hue: number;
};

/** Money about an asset, kept apart so staff (who can see assets) never see prices. Admins only. */
export type AssetCost = { id: ID; assetId: ID; purchasePrice?: number; valueOverride?: number };

export type VehicleEvent = { id: ID; assetId: ID; kind: 'fine' | 'accident'; date: ISODate; amount?: number; note?: string };

/* ========== Maintenance, providers, projects ========== */

export type JobKind = 'recurring' | 'repair';
export type JobStatus = 'open' | 'scheduled' | 'done';

export type MaintenanceJob = {
  id: ID;
  propertyId: ID;
  assetId?: ID;
  title: string;
  kind: JobKind;
  everyMonths?: number;
  nextDue?: ISODate;
  status: JobStatus;
  providerId?: ID;
  notes?: string;
  reportId?: ID;
};

export type MaintenanceLog = { id: ID; jobId: ID; date: ISODate; cost?: number; providerId?: ID; note?: string; expenseId?: ID };

export type ProblemReport = {
  id: ID;
  propertyId: ID;
  assetId?: ID;
  description: string;
  descriptionOriginal?: string;
  reportedByName: string;
  reportedByStaffId?: ID;
  date: ISODate;
  status: 'new' | 'converted' | 'dismissed';
  jobId?: ID;
  /** Optional photo of the problem. Saved under receipts/<userId>/ because staff may only upload there. */
  photo?: StoredFile;
};

export type ProviderTrade = 'plumber' | 'electrician' | 'ac' | 'pest' | 'cleaning' | 'carpenter' | 'painter' | 'mechanic' | 'landscaping' | 'contractor' | 'other';
export const PROVIDER_TRADES: ProviderTrade[] = ['plumber', 'electrician', 'ac', 'pest', 'cleaning', 'carpenter', 'painter', 'mechanic', 'landscaping', 'contractor', 'other'];

export type Provider = { id: ID; name: string; company?: string; trade: ProviderTrade; phone?: string; rating?: number; notes?: string };

export type ProjectKind = 'landscape' | 'facelift' | 'roof' | 'interior' | 'renovation' | 'other';
export const PROJECT_KINDS: ProjectKind[] = ['landscape', 'facelift', 'roof', 'interior', 'renovation', 'other'];
export type ProjectStatus = 'idea' | 'planning' | 'inProgress' | 'done';
export const PROJECT_STATUSES: ProjectStatus[] = ['idea', 'planning', 'inProgress', 'done'];

export type Quote = { id: ID; providerId?: ID; amount: number; note?: string; accepted?: boolean };

export type Project = {
  id: ID;
  propertyId: ID;
  name: string;
  kind: ProjectKind;
  status: ProjectStatus;
  budget?: number;
  start?: ISODate;
  end?: ISODate;
  quotes: Quote[];
  notes?: string;
};

/* ========== Inventory and shopping ========== */

export type InventoryItem = { id: ID; propertyId: ID; name: string; nameOriginal?: string; unit?: string; quantity: number; lowAt: number; assetId?: ID };

export type ShoppingItem = {
  id: ID;
  propertyId: ID;
  name: string;
  nameOriginal?: string;
  quantity?: string;
  addedByName: string;
  done: boolean;
  inventoryItemId?: ID;
};

/** A finished stock count at a property (shown as "Stock checked 2 hours ago by Lakshmi"). */
export type StockCheck = { id: ID; propertyId: ID; at: string; byName: string; staffId?: ID };

/* ========== Local activity log (the server keeps its own, tamper-proof) ========== */

export type ActivityEntry = { id: ID; at: string; who: string; collection: string; action: 'add' | 'change' | 'delete'; label: string };

/* ========== Collections ========== */

export type StaffData = {
  staff: Staff[];
  payments: SalaryPayment[];
  deductions: Deduction[];
  loans: Loan[];
  benefits: Benefit[];
  documents: StaffDocument[];
};

/** State key → the `collection` value used in Supabase `records`. */
export const COLLECTIONS = {
  properties: 'properties',
  staff: 'staff',
  payments: 'salary_payments',
  deductions: 'deductions',
  loans: 'loans',
  benefits: 'benefits',
  documents: 'documents',
  leaves: 'leaves',
  clearances: 'clearances',
  tasks: 'staff_tasks',
  taskCompletions: 'task_completions',
  categories: 'categories',
  stores: 'stores',
  expenses: 'expenses',
  bills: 'bills',
  billStatements: 'bill_statements',
  subscriptions: 'subscriptions',
  budgets: 'budgets',
  cash: 'cash_transactions',
  assets: 'assets',
  assetCosts: 'asset_costs',
  vehicleEvents: 'vehicle_events',
  jobs: 'maintenance_jobs',
  jobLogs: 'maintenance_logs',
  reports: 'problem_reports',
  providers: 'providers',
  projects: 'projects',
  inventory: 'inventory_items',
  shopping: 'shopping_items',
  stockChecks: 'stock_checks',
} as const;

export type CollectionKey = keyof typeof COLLECTIONS;

export type CollectionTypes = {
  properties: Property;
  staff: Staff;
  payments: SalaryPayment;
  deductions: Deduction;
  loans: Loan;
  benefits: Benefit;
  documents: StaffDocument;
  leaves: Leave;
  clearances: Clearance;
  tasks: StaffTask;
  taskCompletions: TaskCompletion;
  categories: Category;
  stores: Store;
  expenses: Expense;
  bills: Bill;
  billStatements: BillStatement;
  subscriptions: Subscription;
  budgets: Budget;
  cash: CashTransaction;
  assets: Asset;
  assetCosts: AssetCost;
  vehicleEvents: VehicleEvent;
  jobs: MaintenanceJob;
  jobLogs: MaintenanceLog;
  reports: ProblemReport;
  providers: Provider;
  projects: Project;
  inventory: InventoryItem;
  shopping: ShoppingItem;
  stockChecks: StockCheck;
};

export type AllData = { [K in CollectionKey]: CollectionTypes[K][] };
