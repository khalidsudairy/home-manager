// Example household used until a real account is connected. Dates are relative to "today" so
// reminders always look realistic. These are invented people, places and numbers, not real records.

import { addDays, addMonths, currentMonthKey, lastDayOfMonth, monthKeyOf, monthRange, toISODate, type ISODate } from '@/lib/dates';
import { monthBreakdown } from '@/lib/payroll';
import type {
  AllData,
  Asset,
  AssetCost,
  Benefit,
  Bill,
  BillStatement,
  Budget,
  CashTransaction,
  Category,
  Deduction,
  Expense,
  InventoryItem,
  Leave,
  Loan,
  MaintenanceJob,
  MaintenanceLog,
  ProblemReport,
  Project,
  Property,
  Provider,
  SalaryPayment,
  ShoppingItem,
  Staff,
  StaffDocument,
  StaffTask,
  Store,
  Subscription,
  TaskCompletion,
  VehicleEvent,
} from './types';

export const BUILT_IN_CATEGORIES: Category[] = [
  { id: 'cat-groceries', name: 'Groceries', nameAr: 'بقالة', icon: 'cart', builtIn: true },
  { id: 'cat-utilities', name: 'Utilities', nameAr: 'فواتير', icon: 'bolt', builtIn: true },
  { id: 'cat-maintenance', name: 'Maintenance', nameAr: 'صيانة', icon: 'wrench', builtIn: true },
  { id: 'cat-fuel', name: 'Fuel', nameAr: 'وقود', icon: 'fuel', builtIn: true },
  { id: 'cat-household', name: 'Household supplies', nameAr: 'مستلزمات المنزل', icon: 'box', builtIn: true },
  { id: 'cat-dining', name: 'Dining', nameAr: 'مطاعم', icon: 'utensils', builtIn: true },
  { id: 'cat-health', name: 'Health', nameAr: 'صحة', icon: 'pulse', builtIn: true },
  { id: 'cat-kids', name: 'Kids', nameAr: 'الأطفال', icon: 'smile', builtIn: true },
  { id: 'cat-subscriptions', name: 'Subscriptions', nameAr: 'اشتراكات', icon: 'repeat', builtIn: true },
  { id: 'cat-garden', name: 'Garden and farm', nameAr: 'الحديقة والمزرعة', icon: 'leaf', builtIn: true },
  { id: 'cat-projects', name: 'Home projects', nameAr: 'مشاريع المنزل', icon: 'hammer', builtIn: true },
  { id: 'cat-other', name: 'Other', nameAr: 'أخرى', icon: 'tag', builtIn: true },
];

export function buildSeed(now: Date = new Date()): AllData {
  const today = toISODate(now);
  const thisMonth = currentMonthKey(now);
  const ago = (months: number, day: number): ISODate => `${addMonths(thisMonth, -months)}-${String(day).padStart(2, '0')}`;
  const yearsAgo = (y: number, monthsExtra = 0, day = 1): ISODate => ago(y * 12 + monthsExtra, day);
  const clampToday = (d: ISODate) => (d > today ? today : d);

  const properties: Property[] = [
    { id: 'prop-home', name: '', kind: 'home' },
    { id: 'prop-farm', name: '', kind: 'farm' },
  ];

  /* ---------- Staff ---------- */

  const driverStart = yearsAgo(4, 7, 10);
  const nannyStart = yearsAgo(3, 2, 1);
  const cookStart = yearsAgo(5, 9, 15);
  const farmStart = yearsAgo(2, 0, 20);

  const staff: Staff[] = [
    {
      id: 'staff-driver',
      name: 'Rahim Uddin',
      role: 'driver',
      nationality: 'Bangladesh',
      phone: '050 123 4567',
      startDate: driverStart,
      status: 'active',
      propertyIds: ['prop-home', 'prop-farm'],
      mainPropertyId: 'prop-home',
      salaryLevels: [
        { id: 'sl-d1', effectiveMonth: monthKeyOf(driverStart), amount: 1800 },
        { id: 'sl-d2', effectiveMonth: addMonths(monthKeyOf(driverStart), 14), amount: 2000, note: 'After first year' },
        { id: 'sl-d3', effectiveMonth: addMonths(monthKeyOf(driverStart), 33), amount: 2300, note: 'Took on farm trips' },
      ],
      iqama: { number: '2451 8890 12', expiry: addDays(today, 21) },
      passport: { number: 'BX0912734', expiry: addDays(today, 410) },
      contract: {
        start: addDays(driverStart, 730),
        end: addDays(driverStart, 1459),
        extensions: [{ id: 'ext-d1', newEnd: addDays(today, 132), addedOn: addDays(today, -230), note: 'Extended one year' }],
      },
      leaveAllowanceDays: 30,
      hue: 0,
    },
    {
      id: 'staff-nanny',
      name: 'Maria Santos',
      role: 'nanny',
      nationality: 'Philippines',
      phone: '055 987 6543',
      startDate: nannyStart,
      status: 'active',
      propertyIds: ['prop-home'],
      mainPropertyId: 'prop-home',
      salaryLevels: [
        { id: 'sl-n1', effectiveMonth: monthKeyOf(nannyStart), amount: 2000 },
        { id: 'sl-n2', effectiveMonth: addMonths(monthKeyOf(nannyStart), 12), amount: 2200 },
        { id: 'sl-n3', effectiveMonth: addMonths(monthKeyOf(nannyStart), 24), amount: 2500, note: 'Second child' },
      ],
      iqama: { number: '2398 1102 77', expiry: addDays(today, 140) },
      passport: { number: 'P4471209B', expiry: addDays(today, 74) },
      contract: { start: nannyStart, end: addDays(nannyStart, 729), extensions: [{ id: 'ext-n1', newEnd: addDays(today, 640), addedOn: addDays(today, -95) }] },
      leaveAllowanceDays: 30,
      hue: 3,
    },
    {
      id: 'staff-cook',
      name: 'Lakshmi Perera',
      role: 'cook',
      nationality: 'Sri Lanka',
      phone: '053 444 2210',
      startDate: cookStart,
      status: 'active',
      propertyIds: ['prop-home'],
      mainPropertyId: 'prop-home',
      salaryLevels: [
        { id: 'sl-c1', effectiveMonth: monthKeyOf(cookStart), amount: 1700 },
        { id: 'sl-c2', effectiveMonth: addMonths(monthKeyOf(cookStart), 13), amount: 1900 },
        { id: 'sl-c3', effectiveMonth: addMonths(monthKeyOf(cookStart), 25), amount: 2100 },
        { id: 'sl-c4', effectiveMonth: addMonths(monthKeyOf(cookStart), 37), amount: 2300 },
        { id: 'sl-c5', effectiveMonth: addMonths(monthKeyOf(cookStart), 49), amount: 2500 },
        { id: 'sl-c6', effectiveMonth: addMonths(monthKeyOf(cookStart), 61), amount: 2700, note: 'Yearly raise' },
      ],
      iqama: { number: '2310 5567 40', expiry: addDays(today, -3) },
      passport: { number: 'N8834521', expiry: addDays(today, 820) },
      contract: { start: addDays(today, -685), end: addDays(today, 45), extensions: [] },
      leaveAllowanceDays: 30,
      hue: 1,
    },
    {
      id: 'staff-farm',
      name: 'Abdul Kareem',
      role: 'farmWorker',
      nationality: 'Pakistan',
      phone: '058 300 7781',
      startDate: farmStart,
      status: 'active',
      propertyIds: ['prop-farm'],
      mainPropertyId: 'prop-farm',
      salaryLevels: [
        { id: 'sl-f1', effectiveMonth: monthKeyOf(farmStart), amount: 1500 },
        { id: 'sl-f2', effectiveMonth: addMonths(monthKeyOf(farmStart), 13), amount: 1650 },
      ],
      iqama: { number: '2477 0031 85', expiry: addDays(today, 300) },
      passport: { number: 'AK5510293', expiry: addDays(today, 900) },
      contract: { start: farmStart, end: addDays(farmStart, 729), extensions: [{ id: 'ext-f1', newEnd: addDays(farmStart, 1459), addedOn: addDays(today, -40) }] },
      leaveAllowanceDays: 30,
      hue: 2,
    },
  ];

  const loans: Loan[] = [
    { id: 'loan-d1', staffId: 'staff-driver', date: ago(5, 15), amount: 3000, installment: 500, startMonth: addMonths(thisMonth, -4), reason: 'Family emergency at home' },
  ];
  const deductions: Deduction[] = [
    { id: 'ded-n1', staffId: 'staff-nanny', month: addMonths(thisMonth, -1), amount: 160, reason: '2 days unpaid leave' },
  ];
  const benefits: Benefit[] = [
    { id: 'ben-d1', staffId: 'staff-driver', date: ago(16, 3), type: 'ticket', amount: 2450, note: 'Dhaka return ticket' },
    { id: 'ben-d2', staffId: 'staff-driver', date: ago(10, 12), type: 'insurance', amount: 1200 },
    { id: 'ben-d3', staffId: 'staff-driver', date: ago(8, 21), type: 'medical', amount: 380, note: 'Dental' },
    { id: 'ben-d4', staffId: 'staff-driver', date: ago(11, 2), type: 'iqama', amount: 650 },
    { id: 'ben-n1', staffId: 'staff-nanny', date: ago(11, 18), type: 'ticket', amount: 2900, note: 'Manila return ticket' },
    { id: 'ben-n2', staffId: 'staff-nanny', date: ago(9, 5), type: 'insurance', amount: 1200 },
    { id: 'ben-c1', staffId: 'staff-cook', date: ago(6, 9), type: 'visa', amount: 200, note: 'Vacation to Colombo' },
    { id: 'ben-c2', staffId: 'staff-cook', date: ago(6, 9), type: 'ticket', amount: 2100 },
    { id: 'ben-f1', staffId: 'staff-farm', date: ago(3, 27), type: 'medical', amount: 540, note: 'Clinic visit' },
  ];

  const documents: StaffDocument[] = staff.flatMap((s, i) => [
    { id: `doc-${s.id}-p`, ownerType: 'staff' as const, ownerId: s.id, name: 'Passport', type: 'passport' as const, addedOn: s.startDate, expiry: s.passport?.expiry, pages: 2 },
    { id: `doc-${s.id}-i`, ownerType: 'staff' as const, ownerId: s.id, name: 'Iqama', type: 'iqama' as const, addedOn: addDays(today, -120 - i * 30), expiry: s.iqama?.expiry, pages: 2 },
    { id: `doc-${s.id}-c`, ownerType: 'staff' as const, ownerId: s.id, name: 'Employment contract', type: 'contract' as const, addedOn: s.contract?.start ?? s.startDate, pages: 3 },
  ]);

  // Every month up to last month is paid. This month is paid only for the nanny.
  const payments: SalaryPayment[] = [];
  for (const s of staff) {
    for (const m of monthRange(monthKeyOf(s.startDate), thisMonth)) {
      if (m === thisMonth && s.id !== 'staff-nanny') continue;
      const b = monthBreakdown(s, m, { deductions, loans });
      payments.push({
        id: `pay-${s.id}-${m}`,
        staffId: s.id,
        month: m,
        amount: b.net,
        paidOn: m === thisMonth ? addDays(today, -1) : addDays(lastDayOfMonth(m), -1),
        method: s.role === 'farmWorker' ? 'cash' : 'bank',
      });
    }
  }

  // Leave: the cook and the driver overlap next month, so the calendar shows a warning.
  const leaves: Leave[] = [
    { id: 'lv-c1', staffId: 'staff-cook', type: 'annual', start: addDays(today, 20), end: addDays(today, 33), note: 'Visiting family' },
    { id: 'lv-d1', staffId: 'staff-driver', type: 'annual', start: addDays(today, 28), end: addDays(today, 37) },
    { id: 'lv-n1', staffId: 'staff-nanny', type: 'sick', start: addDays(today, -40), end: addDays(today, -39) },
    { id: 'lv-n2', staffId: 'staff-nanny', type: 'unpaid', start: ago(1, 10), end: ago(1, 11), note: 'Personal' },
    { id: 'lv-f1', staffId: 'staff-farm', type: 'annual', start: addDays(today, -120), end: addDays(today, -101) },
  ];

  const tasks: StaffTask[] = [
    { id: 'task-c1', staffId: 'staff-cook', propertyId: 'prop-home', title: 'Prepare lunch and dinner menu', repeat: 'daily', active: true },
    { id: 'task-c2', staffId: 'staff-cook', propertyId: 'prop-home', title: 'Fridge and pantry check', repeat: 'daily', active: true, kind: 'stockCheck' },
    { id: 'task-d1', staffId: 'staff-driver', propertyId: 'prop-home', title: 'School run at 6:45', repeat: 'weekly', weekdays: [0, 1, 2, 3, 4], active: true },
    { id: 'task-d2', staffId: 'staff-driver', propertyId: 'prop-home', title: 'Wash both cars', repeat: 'weekly', weekdays: [5], active: true },
    { id: 'task-n1', staffId: 'staff-nanny', propertyId: 'prop-home', title: "Kids' homework and reading", repeat: 'daily', active: true },
    { id: 'task-f1', staffId: 'staff-farm', propertyId: 'prop-farm', title: 'Water the palm trees', repeat: 'daily', active: true },
    { id: 'task-f2', staffId: 'staff-farm', propertyId: 'prop-farm', title: 'Check generator fuel level', repeat: 'weekly', weekdays: [6], active: true },
  ];
  const taskCompletions: TaskCompletion[] = [
    { id: 'tc-1', taskId: 'task-c1', date: today, doneBy: 'Lakshmi Perera' },
    { id: 'tc-2', taskId: 'task-f1', date: today, doneBy: 'Abdul Kareem' },
  ];

  /* ---------- Expenses ---------- */

  const categories = BUILT_IN_CATEGORIES;
  const stores: Store[] = [
    { id: 'st-panda', name: 'Panda', icon: 'cart', color: '#2F8F5B', defaultCategoryId: 'cat-groceries', vatNumber: '300000000000003' },
    { id: 'st-danube', name: 'Danube', icon: 'cart', color: '#B4472E', defaultCategoryId: 'cat-groceries' },
    { id: 'st-tamimi', name: 'Tamimi Markets', icon: 'cart', color: '#C0392B', defaultCategoryId: 'cat-groceries', aliases: ['Tamimi'] },
    { id: 'st-nahdi', name: 'Nahdi Pharmacy', icon: 'pulse', color: '#1F7A8C', defaultCategoryId: 'cat-health', aliases: ['Nahdi'] },
    { id: 'st-saco', name: 'SACO', icon: 'wrench', color: '#D9822B', defaultCategoryId: 'cat-maintenance' },
    { id: 'st-ikea', name: 'IKEA', icon: 'box', color: '#2C5AA0', defaultCategoryId: 'cat-household' },
    { id: 'st-aldrees', name: 'Aldrees', icon: 'fuel', color: '#5B6770', defaultCategoryId: 'cat-fuel' },
    { id: 'st-jarir', name: 'Jarir Bookstore', icon: 'box', color: '#C41E3A', defaultCategoryId: 'cat-kids', aliases: ['Jarir'] },
    { id: 'st-albaik', name: 'Albaik', icon: 'utensils', color: '#D62828', defaultCategoryId: 'cat-dining' },
    { id: 'st-nursery', name: 'Green Valley Nursery', icon: 'leaf', color: '#4F7A47', defaultCategoryId: 'cat-garden' },
  ];

  const expenses: Expense[] = [];
  let n = 0;
  const add = (e: Omit<Expense, 'id' | 'status' | 'source' | 'paidByName'> & Partial<Pick<Expense, 'status' | 'source' | 'paidByName'>>) => {
    expenses.push({ status: 'approved', source: 'manual', paidByName: 'You', ...e, id: `exp-${++n}` });
  };
  for (let m = 0; m < 6; m++) {
    const d = (day: number) => clampToday(ago(m, day));
    add({ date: d(3), amount: 842 + m * 31, storeId: 'st-panda', categoryId: 'cat-groceries', propertyId: 'prop-home', method: 'mada', vat: 109.8 });
    add({ date: d(11), amount: 615 - m * 12, storeId: 'st-danube', categoryId: 'cat-groceries', propertyId: 'prop-home', method: 'credit' });
    add({ date: d(19), amount: 488 + (m % 2) * 70, storeId: 'st-tamimi', categoryId: 'cat-groceries', propertyId: 'prop-home', method: 'applePay' });
    add({ date: d(7), amount: 260, storeId: 'st-aldrees', categoryId: 'cat-fuel', propertyId: 'prop-home', method: 'staffCash', paidByName: 'Rahim Uddin', paidByStaffId: 'staff-driver', links: { assetId: 'as-car1' } });
    add({ date: d(22), amount: 180, storeId: 'st-aldrees', categoryId: 'cat-fuel', propertyId: 'prop-farm', method: 'staffCash', paidByName: 'Rahim Uddin', paidByStaffId: 'staff-driver', links: { assetId: 'as-car2' } });
    add({ date: d(14), amount: 145 + m * 9, storeId: 'st-albaik', categoryId: 'cat-dining', propertyId: 'prop-home', method: 'applePay' });
    if (m % 2 === 0) add({ date: d(25), amount: 230, storeId: 'st-nahdi', categoryId: 'cat-health', propertyId: 'prop-home', method: 'mada' });
    if (m % 3 === 1) add({ date: d(9), amount: 390, storeId: 'st-nursery', categoryId: 'cat-garden', propertyId: 'prop-farm', method: 'cash', note: 'Fertilizer and seedlings' });
  }
  add({ date: ago(1, 16), amount: 1290, storeId: 'st-ikea', categoryId: 'cat-household', propertyId: 'prop-home', method: 'credit', note: 'Shelves for the storage room' });
  add({ date: ago(2, 5), amount: 340, storeId: 'st-jarir', categoryId: 'cat-kids', propertyId: 'prop-home', method: 'mada', note: 'School supplies' });
  add({ date: ago(0, 2) > today ? today : ago(0, 2), amount: 175, storeId: 'st-saco', categoryId: 'cat-maintenance', propertyId: 'prop-home', method: 'mada', note: 'AC filters 20×25', links: { assetId: 'as-ac1' } });
  add({ date: today, amount: 96.5, storeId: 'st-panda', categoryId: 'cat-groceries', propertyId: 'prop-home', method: 'staffCash', paidByName: 'Lakshmi Perera', paidByStaffId: 'staff-cook', status: 'pending', note: 'Vegetables and milk' });
  add({ date: ago(1, 21), amount: 4800, categoryId: 'cat-projects', propertyId: 'prop-farm', method: 'bank', note: 'Landscaping deposit', links: { projectId: 'prj-garden' } });

  /* ---------- Bills ---------- */

  const bills: Bill[] = [
    { id: 'bill-elec-home', kind: 'electricity', name: 'Electricity', propertyId: 'prop-home', provider: 'Saudi Electricity', accountNumber: '30 0123 4567', dueDay: 20 },
    { id: 'bill-elec-farm', kind: 'electricity', name: 'Electricity', propertyId: 'prop-farm', provider: 'Saudi Electricity', accountNumber: '30 0987 6543', dueDay: 20 },
    { id: 'bill-water-home', kind: 'water', name: 'Water', propertyId: 'prop-home', provider: 'National Water Company', dueDay: 15 },
    { id: 'bill-net-home', kind: 'internet', name: 'Home fiber', propertyId: 'prop-home', provider: 'Fiber provider', dueDay: 1 },
  ];
  // Electricity peaks in summer (June–September).
  const elecByMonth = (m: string, base: number) => {
    const month = Number(m.slice(5, 7));
    const factor = [0, 0.7, 0.7, 0.8, 1.1, 1.6, 2.4, 2.9, 3.0, 2.5, 1.5, 0.9, 0.75][month];
    return Math.round(base * factor);
  };
  const billStatements: BillStatement[] = [];
  for (let m = 11; m >= 0; m--) {
    const key = addMonths(thisMonth, -m);
    const mk = (bill: Bill, amount: number) => {
      const due = `${key}-${String(bill.dueDay ?? 20).padStart(2, '0')}`;
      const paid = m > 0 || due < today;
      const st: BillStatement = { id: `bs-${bill.id}-${key}`, billId: bill.id, month: key, amount, dueDate: due };
      if (paid) {
        const expenseId = `exp-bill-${bill.id}-${key}`;
        st.paidOn = due > today ? today : due;
        st.expenseId = expenseId;
        expenses.push({
          id: expenseId,
          date: st.paidOn,
          amount,
          categoryId: 'cat-utilities',
          propertyId: bill.propertyId,
          method: 'bank',
          paidByName: 'You',
          status: 'approved',
          source: 'bill',
          note: bill.name,
          links: { billStatementId: st.id },
        });
      }
      billStatements.push(st);
    };
    mk(bills[0], elecByMonth(key, 520));
    mk(bills[1], elecByMonth(key, 310));
    mk(bills[2], 140 + (m % 3) * 12);
    mk(bills[3], 299);
  }

  const subscriptions: Subscription[] = [
    { id: 'sub-1', name: 'Streaming service', amount: 49, cycle: 'monthly', nextRenewal: addDays(today, 6), categoryId: 'cat-subscriptions', method: 'credit', active: true },
    { id: 'sub-2', name: 'Cloud storage 2 TB', amount: 39.99, cycle: 'monthly', nextRenewal: addDays(today, 17), categoryId: 'cat-subscriptions', method: 'credit', active: true },
    { id: 'sub-3', name: 'Family gym', amount: 3600, cycle: 'yearly', nextRenewal: addDays(today, 54), categoryId: 'cat-health', method: 'bank', active: true },
    { id: 'sub-4', name: 'Car wash membership', amount: 120, cycle: 'monthly', nextRenewal: addDays(today, 2), categoryId: 'cat-fuel', method: 'mada', active: true },
  ];

  const budgets: Budget[] = [
    { id: 'bud-1', categoryId: 'cat-groceries', monthlyLimit: 2200 },
    { id: 'bud-2', categoryId: 'cat-dining', monthlyLimit: 600 },
    { id: 'bud-3', categoryId: 'cat-fuel', monthlyLimit: 900 },
    { id: 'bud-4', categoryId: 'cat-utilities', monthlyLimit: 1500 },
  ];

  // Cash given to the driver and the cook; their purchases come out of it.
  const cash: CashTransaction[] = [
    { id: 'cash-d1', staffId: 'staff-driver', date: ago(1, 1), amount: 1000, kind: 'topup' },
    { id: 'cash-d2', staffId: 'staff-driver', date: ago(0, 1) > today ? today : ago(0, 1), amount: 1000, kind: 'topup' },
    { id: 'cash-c1', staffId: 'staff-cook', date: ago(0, 1) > today ? today : ago(0, 1), amount: 500, kind: 'topup' },
  ];
  for (const e of expenses) {
    if (e.method === 'staffCash' && e.paidByStaffId && e.status === 'approved' && e.date >= ago(1, 1)) {
      cash.push({ id: `cash-${e.id}`, staffId: e.paidByStaffId, date: e.date, amount: -e.amount, kind: 'expense', expenseId: e.id });
    }
  }

  /* ---------- Assets ---------- */

  const assets: Asset[] = [
    {
      id: 'as-car1',
      propertyId: 'prop-home',
      type: 'vehicle',
      name: 'Family SUV',
      brand: 'Toyota',
      model: 'Land Cruiser 2022',
      purchaseDate: yearsAgo(3, 4, 12),
      warrantyEnd: addDays(today, 95),
      status: 'working',
      vehicle: {
        plate: 'ر س ط 4821',
        vin: 'JTMHV05J804123456',
        istimaraExpiry: addDays(today, 38),
        insuranceCompany: 'Motor insurer',
        insuranceExpiry: addDays(today, 160),
        fahasExpiry: addDays(today, 12),
        mileage: [
          { date: ago(6, 1), km: 58200 },
          { date: ago(3, 1), km: 61900 },
          { date: ago(0, 1) > today ? today : ago(0, 1), km: 65400 },
        ],
        oilEveryKm: 5000,
        oilEveryMonths: 6,
        lastOil: { date: ago(4, 10), km: 60800 },
        driverStaffId: 'staff-driver',
      },
      lifeYears: 10,
      hue: 0,
    },
    {
      id: 'as-car2',
      propertyId: 'prop-farm',
      type: 'vehicle',
      name: 'Farm pickup',
      brand: 'Toyota',
      model: 'Hilux 2019',
      purchaseDate: yearsAgo(6, 2, 3),
      status: 'working',
      vehicle: {
        plate: 'ح ق ن 1190',
        istimaraExpiry: addDays(today, 210),
        insuranceExpiry: addDays(today, 25),
        fahasExpiry: addDays(today, 140),
        mileage: [{ date: ago(1, 5), km: 148300 }],
        oilEveryKm: 5000,
        oilEveryMonths: 6,
        lastOil: { date: ago(2, 18), km: 146900 },
        driverStaffId: 'staff-driver',
      },
      lifeYears: 10,
      hue: 5,
    },
    { id: 'as-pump', propertyId: 'prop-home', type: 'system', name: 'Water pump', location: 'Roof', brand: 'Grundfos', model: 'CMB 5-46', specs: '1.5 HP booster pump', purchaseDate: yearsAgo(2, 6, 8), warrantyEnd: addDays(today, -40), status: 'needsRepair', lifeYears: 8, hue: 0 },
    { id: 'as-tank', propertyId: 'prop-home', type: 'system', name: 'Water tank', location: 'Roof', specs: '5,000 liters', status: 'working', hue: 6 },
    { id: 'as-heater', propertyId: 'prop-home', type: 'system', name: 'Water heater', location: 'Upstairs bathroom', brand: 'Ariston', specs: '80 liters', purchaseDate: yearsAgo(1, 9, 2), warrantyEnd: addDays(today, 400), status: 'working', lifeYears: 10, hue: 7 },
    {
      id: 'as-ac1',
      propertyId: 'prop-home',
      type: 'appliance',
      name: 'Living room AC',
      location: 'Living room',
      brand: 'Gree',
      model: 'Split unit',
      specs: '18,000 BTU',
      purchaseDate: yearsAgo(2, 8, 20),
      warrantyEnd: addDays(today, 480),
      status: 'working',
      spareParts: [{ id: 'sp-1', name: 'Filter', spec: '20×25×1 in' }],
      lifeYears: 12,
      hue: 4,
    },
    { id: 'as-fridge', propertyId: 'prop-home', type: 'appliance', name: 'Fridge', location: 'Kitchen', brand: 'Samsung', model: 'French door', purchaseDate: yearsAgo(1, 2, 14), warrantyEnd: addDays(today, 730), status: 'working', lifeYears: 12, hue: 1 },
    { id: 'as-washer', propertyId: 'prop-home', type: 'appliance', name: 'Washing machine', location: 'Laundry', brand: 'LG', specs: '9 kg', purchaseDate: yearsAgo(4, 1, 9), status: 'working', lifeYears: 10, hue: 7 },
    { id: 'as-gen', propertyId: 'prop-farm', type: 'system', name: 'Generator', location: 'Pump house', brand: 'Perkins', specs: '20 kVA diesel', purchaseDate: yearsAgo(5, 0, 1), status: 'working', lifeYears: 15, hue: 2 },
    { id: 'as-cctv', propertyId: 'prop-home', type: 'electronics', name: 'CCTV recorder', location: 'Majlis cabinet', brand: 'Hikvision', specs: '8 cameras', purchaseDate: yearsAgo(1, 0, 3), warrantyEnd: addDays(today, 360), status: 'working', lifeYears: 6, hue: 6 },
    { id: 'as-aqara', propertyId: 'prop-home', type: 'smartDevice', name: 'Smart home hub', brand: 'Aqara', model: 'Hub M3', smart: { app: 'Aqara Home', hub: 'Matter bridge' }, status: 'working', hue: 4 },
    { id: 'as-ha', propertyId: 'prop-home', type: 'smartDevice', name: 'Home Assistant', brand: 'Home Assistant', model: 'Green', smart: { app: 'Home Assistant' }, status: 'working', hue: 6 },
    { id: 'as-echo', propertyId: 'prop-home', type: 'smartDevice', name: 'Kitchen speaker', brand: 'Amazon', model: 'Echo', smart: { app: 'Alexa' }, location: 'Kitchen', status: 'working', hue: 3 },
    { id: 'as-house', propertyId: 'prop-home', type: 'property', name: 'The house', specs: 'Villa, 2 floors', notes: 'Deed and original drawings in Documents', status: 'working', hue: 1 },
    { id: 'as-wish1', propertyId: 'prop-home', type: 'appliance', name: 'Robot vacuum', brand: 'Roborock', status: 'wishlist', wishlist: { expectedPrice: 2400 }, hue: 7 },
  ];
  const assetCosts: AssetCost[] = [
    { id: 'ac-car1', assetId: 'as-car1', purchasePrice: 315000 },
    { id: 'ac-car2', assetId: 'as-car2', purchasePrice: 98000 },
    { id: 'ac-pump', assetId: 'as-pump', purchasePrice: 2800 },
    { id: 'ac-heater', assetId: 'as-heater', purchasePrice: 1150 },
    { id: 'ac-ac1', assetId: 'as-ac1', purchasePrice: 3400 },
    { id: 'ac-fridge', assetId: 'as-fridge', purchasePrice: 7900 },
    { id: 'ac-washer', assetId: 'as-washer', purchasePrice: 2300 },
    { id: 'ac-gen', assetId: 'as-gen', purchasePrice: 26000 },
    { id: 'ac-cctv', assetId: 'as-cctv', purchasePrice: 3900 },
  ];
  const vehicleEvents: VehicleEvent[] = [
    { id: 've-1', assetId: 'as-car1', kind: 'fine', date: ago(2, 13), amount: 300, note: 'Speed camera' },
  ];
  documents.push(
    { id: 'doc-car1-reg', ownerType: 'asset', ownerId: 'as-car1', name: 'Istimara', type: 'registration', addedOn: ago(9, 2), expiry: addDays(today, 38), pages: 1 },
    { id: 'doc-car1-ins', ownerType: 'asset', ownerId: 'as-car1', name: 'Insurance policy', type: 'insurance', addedOn: ago(7, 15), expiry: addDays(today, 160), pages: 4 },
    { id: 'doc-ac1-war', ownerType: 'asset', ownerId: 'as-ac1', name: 'Warranty card', type: 'warranty', addedOn: ago(31, 20), pages: 1 },
    { id: 'doc-ac1-man', ownerType: 'asset', ownerId: 'as-ac1', name: 'User manual', type: 'manual', addedOn: ago(31, 20), pages: 24 },
    { id: 'doc-house-deed', ownerType: 'asset', ownerId: 'as-house', name: 'Title deed', type: 'contract', addedOn: ago(40, 1), pages: 2 },
    { id: 'doc-house-dwg', ownerType: 'asset', ownerId: 'as-house', name: 'Original drawings (AutoCAD)', type: 'drawing', addedOn: ago(40, 1), fileName: 'villa-plans.dwg' },
  );

  /* ---------- Maintenance, providers, projects ---------- */

  const providers: Provider[] = [
    { id: 'pv-ac', name: 'Cool Air Co.', trade: 'ac', phone: '011 400 1122', rating: 5, notes: 'Ask for Imran' },
    { id: 'pv-pest', name: 'Shield Pest Control', trade: 'pest', phone: '011 455 9031', rating: 4 },
    { id: 'pv-plumb', name: 'Quick Plumbing', trade: 'plumber', phone: '055 210 7788', rating: 4 },
    { id: 'pv-gen', name: 'Farm Power Services', trade: 'mechanic', phone: '050 880 1234', rating: 3, notes: 'Generator and pumps' },
    { id: 'pv-land', name: 'Green Oasis Landscaping', trade: 'landscaping', phone: '056 777 2020', rating: 5 },
  ];
  const jobs: MaintenanceJob[] = [
    { id: 'job-ac', propertyId: 'prop-home', assetId: 'as-ac1', title: 'AC service and filter change', kind: 'recurring', everyMonths: 6, nextDue: addDays(today, 3), status: 'scheduled', providerId: 'pv-ac' },
    { id: 'job-tank', propertyId: 'prop-home', assetId: 'as-tank', title: 'Water tank cleaning', kind: 'recurring', everyMonths: 6, nextDue: addDays(today, -2), status: 'open', providerId: 'pv-plumb' },
    { id: 'job-pest', propertyId: 'prop-home', title: 'Pest control', kind: 'recurring', everyMonths: 12, nextDue: addDays(today, 13), status: 'open', providerId: 'pv-pest' },
    { id: 'job-gen', propertyId: 'prop-farm', assetId: 'as-gen', title: 'Generator service', kind: 'recurring', everyMonths: 6, nextDue: addDays(today, 41), status: 'open', providerId: 'pv-gen' },
    { id: 'job-pump', propertyId: 'prop-home', assetId: 'as-pump', title: 'Pump is noisy', kind: 'repair', status: 'open', reportId: 'rep-1', providerId: 'pv-plumb' },
  ];
  const jobLogs: MaintenanceLog[] = [
    { id: 'jl-1', jobId: 'job-ac', date: ago(6, 4), cost: 350, providerId: 'pv-ac', note: 'All units serviced' },
    { id: 'jl-2', jobId: 'job-tank', date: ago(6, 8), cost: 400, providerId: 'pv-plumb' },
    { id: 'jl-3', jobId: 'job-pest', date: ago(12, 1), cost: 650, providerId: 'pv-pest' },
    { id: 'jl-4', jobId: 'job-gen', date: ago(5, 3), cost: 900, providerId: 'pv-gen', note: 'Oil and filters' },
  ];
  const reports: ProblemReport[] = [
    { id: 'rep-1', propertyId: 'prop-home', assetId: 'as-pump', description: 'Water pump is making a loud noise at night', reportedByName: 'Rahim Uddin', reportedByStaffId: 'staff-driver', date: addDays(today, -2), status: 'converted', jobId: 'job-pump' },
    { id: 'rep-2', propertyId: 'prop-home', assetId: 'as-fridge', description: 'Fridge water dispenser is leaking', reportedByName: 'Lakshmi Perera', reportedByStaffId: 'staff-cook', date: today, status: 'new' },
  ];
  const projects: Project[] = [
    {
      id: 'prj-garden',
      propertyId: 'prop-farm',
      name: 'Farm garden landscaping',
      kind: 'landscape',
      status: 'inProgress',
      budget: 45000,
      start: ago(1, 20),
      end: addDays(today, 60),
      quotes: [
        { id: 'q-1', providerId: 'pv-land', amount: 42000, note: 'Includes irrigation', accepted: true },
        { id: 'q-2', amount: 51000, note: 'Second company' },
      ],
    },
    { id: 'prj-facelift', propertyId: 'prop-home', name: 'House facelift', kind: 'facelift', status: 'planning', budget: 120000, quotes: [], notes: 'New stone cladding and entrance lighting' },
    { id: 'prj-roof', propertyId: 'prop-home', name: 'Roof insulation', kind: 'roof', status: 'idea', quotes: [] },
  ];

  /* ---------- Inventory and shopping ---------- */

  const inventory: InventoryItem[] = [
    { id: 'inv-1', propertyId: 'prop-home', name: 'Dish soap', unit: 'bottles', quantity: 1, lowAt: 2 },
    { id: 'inv-2', propertyId: 'prop-home', name: 'AC filter 20×25', unit: 'pcs', quantity: 1, lowAt: 2, assetId: 'as-ac1' },
    { id: 'inv-3', propertyId: 'prop-home', name: 'E27 bulbs 9W', unit: 'pcs', quantity: 6, lowAt: 4 },
    { id: 'inv-4', propertyId: 'prop-home', name: 'Basmati rice 10 kg', unit: 'bags', quantity: 1, lowAt: 1 },
    { id: 'inv-5', propertyId: 'prop-home', name: 'Drinking water', unit: 'cartons', quantity: 5, lowAt: 2 },
    { id: 'inv-6', propertyId: 'prop-home', name: 'Laundry detergent', unit: 'bags', quantity: 3, lowAt: 1 },
    { id: 'inv-7', propertyId: 'prop-farm', name: 'Palm fertilizer', unit: 'bags', quantity: 1, lowAt: 2 },
    { id: 'inv-8', propertyId: 'prop-farm', name: 'Diesel', unit: 'jerry cans', quantity: 3, lowAt: 2 },
  ];
  const shopping: ShoppingItem[] = [
    { id: 'sh-1', propertyId: 'prop-home', name: 'Dish soap', quantity: '2', addedByName: 'Lakshmi Perera', done: false, inventoryItemId: 'inv-1' },
    { id: 'sh-2', propertyId: 'prop-home', name: 'Tomatoes', quantity: '2 kg', addedByName: 'Lakshmi Perera', done: false },
    { id: 'sh-3', propertyId: 'prop-home', name: 'Fresh milk', quantity: '4', addedByName: 'You', done: false },
    { id: 'sh-4', propertyId: 'prop-home', name: 'AC filter 20×25', quantity: '4', addedByName: 'You', done: false, inventoryItemId: 'inv-2' },
    { id: 'sh-5', propertyId: 'prop-farm', name: 'Palm fertilizer', quantity: '3 bags', addedByName: 'Abdul Kareem', done: false, inventoryItemId: 'inv-7' },
    { id: 'sh-6', propertyId: 'prop-home', name: 'Bread', addedByName: 'You', done: true },
  ];

  return {
    properties,
    staff,
    payments,
    deductions,
    loans,
    benefits,
    documents,
    leaves,
    clearances: [],
    tasks,
    taskCompletions,
    categories,
    stores,
    expenses,
    bills,
    billStatements,
    subscriptions,
    budgets,
    cash,
    assets,
    assetCosts,
    vehicleEvents,
    jobs,
    jobLogs,
    reports,
    providers,
    projects,
    inventory,
    shopping,
    stockChecks: [{ id: 'chk-1', propertyId: 'prop-home', at: new Date(now.getTime() - 26 * 3600 * 1000).toISOString(), byName: 'Lakshmi Perera', staffId: 'staff-cook' }],
  };
}

/** An empty household for a brand-new account: only the built-in categories. */
export function emptyData(): AllData {
  return {
    properties: [{ id: 'prop-home', name: '', kind: 'home' }],
    staff: [],
    payments: [],
    deductions: [],
    loans: [],
    benefits: [],
    documents: [],
    leaves: [],
    clearances: [],
    tasks: [],
    taskCompletions: [],
    categories: BUILT_IN_CATEGORIES,
    stores: [],
    expenses: [],
    bills: [],
    billStatements: [],
    subscriptions: [],
    budgets: [],
    cash: [],
    assets: [],
    assetCosts: [],
    vehicleEvents: [],
    jobs: [],
    jobLogs: [],
    reports: [],
    providers: [],
    projects: [],
    inventory: [],
    shopping: [],
    stockChecks: [],
  };
}
