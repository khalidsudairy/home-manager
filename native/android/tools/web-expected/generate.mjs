// Runs the web app's own logic and writes the results the Android unit tests compare against.
// Usage (from native/android): TZ=UTC node tools/web-expected/generate.mjs
// Output: app/src/test/resources/web-expected.json
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { transpileWebLogic } from './transpile.mjs';

const here = path.dirname(new URL(import.meta.url).pathname);
const out = path.join(os.tmpdir(), `hm-weblogic-${process.pid}`);
transpileWebLogic(out);
const load = (n) => import(path.join(out, `${n}.mjs`));
const { buildSeed } = await load('seed');
const dates = await load('dates');
const payroll = await load('payroll');
const X = await load('expenses');
const Z = await load('zatca');
const M = await load('match');
const A = await load('assets');
const S = await load('staffExtras');
const N = await load('nationalities');

const now = new Date(Date.UTC(2026, 10, 29, 12, 0, 0));
const today = '2026-11-29';
const thisMonth = '2026-11';
const data = buildSeed(now);

// ---- Home "Needs attention" (same rules and order as src/app/(tabs)/index.tsx, property = all) ----
const tier = (level, days) => level * 2000 + Math.max(-999, Math.min(999, days));
const cards = [];
const staffAlerts = payroll.buildAlerts(data, today);
// One card per person, however many months are unpaid.
for (const g of payroll.groupSalaryAlerts(staffAlerts)) cards.push({ key: `sal-${g.staffId}`, sort: g.months[0] < thisMonth ? -999 : -500 });
for (const a of staffAlerts) {
  if (a.kind !== 'salary') cards.push({ key: `${a.kind}-${a.staffId}`, sort: tier(0, a.days) });
}
for (const j of data.jobs) {
  const level = A.jobLevel(j, today);
  if ((level === 'overdue' || level === 'soon') && j.nextDue) cards.push({ key: `job-${j.id}`, sort: tier(1, dates.daysBetween(today, j.nextDue)) });
}
for (const s of X.unpaidStatements(data.billStatements)) {
  const days = dates.daysBetween(today, s.dueDate);
  if (days <= 7) cards.push({ key: `bill-${s.id}`, sort: tier(1, days) });
}
for (const sub of data.subscriptions.filter((s) => s.active)) {
  const days = dates.daysBetween(today, sub.nextRenewal);
  if (days <= 3) cards.push({ key: `sub-${sub.id}`, sort: tier(2, days) });
}
for (const a of data.assets) {
  for (const d of A.assetDates(a, today)) {
    if (d.days > 30 || (d.kind === 'warranty' && d.days < 0)) continue;
    cards.push({ key: `as-${a.id}-${d.kind}`, sort: tier(d.kind === 'warranty' ? 2 : 1, d.days) });
  }
}
const pending = data.expenses.filter((e) => e.status === 'pending');
if (pending.length) cards.push({ key: 'pending', sort: tier(1, 0) });
const reports = data.reports.filter((r) => r.status === 'new');
if (reports.length) cards.push({ key: 'reports', sort: tier(0, 0) });
const low = data.inventory.filter((i) => i.quantity <= i.lowAt);
if (low.length) cards.push({ key: 'low', sort: tier(2, 0) });
for (const o of S.leaveOverlaps(data.leaves, today).slice(0, 2)) cards.push({ key: `ov-${o.a.id}-${o.b.id}`, sort: tier(1, dates.daysBetween(today, o.start)) });
cards.sort((a, b) => a.sort - b.sort);

// ---- Spending ----
const approved = X.counted(data.expenses);
const monthExp = X.inMonth(approved, thisMonth);
const overview = {
  spent: X.total(monthExp),
  lastSpent: X.total(X.inMonth(approved, '2026-10')),
  byCategory: X.groupBy(monthExp, (e) => e.categoryId),
  byStore: X.groupBy(monthExp.filter((e) => e.storeId), (e) => e.storeId),
  byPerson: X.groupBy(monthExp, (e) => e.paidByName),
  byProperty: X.groupBy(monthExp, (e) => e.propertyId),
  monthly6: X.monthlyTotals(approved, thisMonth, 6),
  budgets: X.budgetStatus(data.budgets, data.expenses, thisMonth).map((b) => ({ id: b.budget.id, spent: b.spent, fraction: b.fraction, level: b.level })),
  unpaidStatements: X.unpaidStatements(data.billStatements).map((s) => s.id),
};
const bills = data.bills.map((b) => {
  const history = X.statementsFor(data.billStatements, b.id);
  return { id: b.id, statements: history.map((s) => s.id), unusual: history.filter((s) => X.isUnusual(s, history)).map((s) => s.id) };
});
const subscriptions = data.subscriptions.map((s) => ({ id: s.id, nextRenewal: X.nextRenewal(s), monthlyCost: X.monthlyCost(s) }));
const cash = data.staff.map((s) => ({ staffId: s.id, balance: X.cashBalance(data.cash, s.id) }));
const exp = (p) => ({ id: p.id ?? 'x', date: '2026-11-10', amount: 100, categoryId: 'cat-groceries', propertyId: 'p', method: 'mada', paidByName: 'You', status: 'approved', source: 'manual', ...p });
const duplicate = {
  sameStore: X.findDuplicate(data.expenses, { date: data.expenses[0].date, amount: data.expenses[0].amount, storeId: data.expenses[0].storeId })?.id ?? null,
  otherDay: X.findDuplicate(data.expenses, { date: '2020-01-01', amount: data.expenses[0].amount, storeId: data.expenses[0].storeId })?.id ?? null,
};
const csv = X.expensesCSV(data, X.inMonth(data.expenses, thisMonth), {
  property: (id) => ({ 'prop-home': 'Home', 'prop-farm': 'Farm' })[id] ?? '—',
  category: (id) => data.categories.find((c) => c.id === id)?.name ?? '—',
});
const csvQuoted = X.expensesCSV({ stores: [], categories: [], properties: [] }, [exp({ note: 'Milk, eggs "fresh"', vat: 1.005, amount: 10.125 })], { property: () => 'Home', category: () => 'Groceries' });
const yearlyLeap = X.nextRenewal({ id: 's', name: 'x', amount: 10, cycle: 'yearly', nextRenewal: '2028-02-29', categoryId: 'c', method: 'credit', active: true });
const monthlyEnd = X.nextRenewal({ id: 's', name: 'x', amount: 10, cycle: 'monthly', nextRenewal: '2026-01-31', categoryId: 'c', method: 'credit', active: true });

// ---- Assets and jobs ----
const assets = data.assets.map((a) => {
  const cost = data.assetCosts.find((c) => c.assetId === a.id);
  return {
    id: a.id,
    value: A.estimatedValue(a, cost, today),
    tco: A.totalCostOfOwnership(a, cost, data.expenses, data.jobs, data.jobLogs),
    oilDue: A.oilChangeDue(a) ?? null,
    latestKm: A.latestKm(a) ?? null,
    dates: A.assetDates(a, today),
  };
});
const jobs = data.jobs.map((j) => ({ id: j.id, level: A.jobLevel(j, today), nextDueAfter: A.nextDueAfter(j, today) ?? null, nextDueAfterMonthEnd: A.nextDueAfter(j, '2026-08-31') ?? null }));

// ---- Staff extras ----
const leave = {
  overlaps: S.leaveOverlaps(data.leaves, today).map((o) => ({ a: o.a.id, b: o.b.id, start: o.start, end: o.end })),
  taken2026: data.staff.map((s) => ({ staffId: s.id, ...S.daysTakenInYear(data.leaves, s.id, 2026) })),
  taken2027: data.staff.map((s) => ({ staffId: s.id, ...S.daysTakenInYear(data.leaves, s.id, 2027) })),
  onLeave: ['2026-12-20', '2026-12-26', today].map((d) => ({ date: d, staff: data.staff.filter((s) => S.onLeave(data.leaves, s.id, d)).map((s) => s.id) })),
};
const tasks = ['2026-11-27', '2026-11-28', today, '2026-12-03'].map((d) => ({ date: d, ids: S.tasksForDay(data.tasks, d).map((t) => t.id) }));
let n = 0;
const clearance = data.staff.map((s) => {
  const lines = S.defaultClearanceLines(s, data, today, () => `cl-${++n}`);
  return { staffId: s.id, lines: lines.map(({ id, ...rest }) => rest), total: S.clearanceTotal({ lines }), dailyRate: S.dailyRate(s, today) };
});

// ---- "Salary paid up to" (Staff.paidThrough) and one unpaid card per person ----
const paidThroughOf = { 'staff-cook': '2026-09', 'staff-farm': '2026-11', 'staff-driver': '2020-01' };
const withPaid = { ...data, staff: data.staff.map((s) => (paidThroughOf[s.id] ? { ...s, paidThrough: paidThroughOf[s.id] } : s)) };
// Nobody paid in the app since August, so several months are unpaid for some people.
const sparse = { ...withPaid, payments: withPaid.payments.filter((p) => p.month < '2026-09') };
const salaryOnly = (alerts) => alerts.filter((a) => a.kind === 'salary').map((a) => ({ staffId: a.staffId, month: a.month, amount: a.amount }));
let m = 0;
const paidThrough = {
  paidThroughOf,
  alerts: salaryOnly(payroll.buildAlerts(sparse, today)),
  groups: payroll.groupSalaryAlerts(payroll.buildAlerts(sparse, today)),
  seedGroups: payroll.groupSalaryAlerts(staffAlerts),
  months: sparse.staff.flatMap((s) =>
    ['2026-07', '2026-08', '2026-09', '2026-10', '2026-11', '2026-12'].map((mo) => ({
      staffId: s.id, month: mo, paid: payroll.isMonthPaid(s, sparse.payments, mo), before: payroll.paidBeforeApp(s, mo),
    })),
  ),
  clearance: sparse.staff.map((s) => {
    const lines = S.defaultClearanceLines(s, sparse, today, () => `cp-${++m}`);
    return { staffId: s.id, lines: lines.map(({ id, ...rest }) => rest), total: S.clearanceTotal({ lines }) };
  }),
};

// ---- ZATCA and matching ----
const sample = { seller: 'Panda Retail Co.', vatNumber: '300000000000003', timestamp: '2026-11-29T10:15:00Z', total: 128.75, vat: 16.79 };
const arabic = { seller: 'بنده للتجزئة', vatNumber: '300000000000003', timestamp: '2026-11-28T18:42:10Z', total: 115, vat: 15 };
const zatca = {
  sample: Z.encodeZatcaQR(sample),
  arabic: Z.encodeZatcaQR(arabic),
  decodedArabic: Z.decodeZatcaQR(Z.encodeZatcaQR(arabic)),
  emoji: Z.encodeZatcaQR({ ...sample, seller: 'Café 🍕 ☕' }),
  invalid: ['hello world', 'https://example.com', '', 'AQ=='].map((s) => Z.decodeZatcaQR(s)),
  bytes: Array.from(Z.base64ToBytes('AQVQYW5kYQ==') ?? []),
};
const items = ['Tomatoes', 'Panda', 'Dish soap', 'طماطم', 'Tamimi Markets', 'Fresh milk', 'AC filter 20×25'];
const typed = ['tomatos', 'Panda supermarket', 'طماطيم', 'Batteries', 'dish  SOAP!', 'tamimi', 'milk', 'fresh mlk', 'ac filter', 'أحمد', 'Pandaa', 'super panda'];
const match = {
  normalize: ['أحمد', 'إبراهيم', 'مَدْرَسَة', 'Hello, World!', '  Dish   Soap  ', 'مستشفى'].map((s) => M.normalize(s)),
  similarity: [['Dish Soap', 'dish soap'], ['tomatos', 'Tomatoes'], ['abc', ''], ['kitten', 'sitting']].map(([a, b]) => M.similarity(a, b)),
  levenshtein: M.levenshtein('kitten', 'sitting'),
  best: typed.map((t) => {
    const r = M.bestMatch(t, items, (i) => [i]);
    return r ? { item: r.item, score: r.score } : null;
  }),
  best85: typed.map((t) => M.bestMatch(t, items, (i) => [i], 0.85)?.item ?? null),
};

// Nationalities typed in English or Arabic (src/lib/nationalities.ts), plus every list entry's own spellings.
const natInputs = [
  'Philippines', ' filipina ', 'فلبينية', 'فلبيني', 'الفلبين', 'اندونيسيا', 'إندونيسيا', 'Sri Lankan', 'srilanka', 'الهند', 'INDIA',
  'Nepalese', 'Burma', 'KSA', 'uae', 'Türkiye', 'الإِمارات', 'الســعودية', 'sri   lanka', 'Atlantis', '', 'Bangladeshi', 'مصري',
  ...N.NATIONALITIES.flatMap((n) => [n.country, n.adjective, n.countryAr, n.adjectiveAr, ...(n.also ?? [])]),
];
const nationalities = natInputs.map((v) => ({
  value: v,
  adjectiveEn: N.nationalityAdjective(v, 'en'),
  adjectiveAr: N.nationalityAdjective(v, 'ar'),
  labelEn: N.nationalityLabel(v, 'en'),
  labelAr: N.nationalityLabel(v, 'ar'),
}));

const result = {
  generatedFrom: 'src/lib + src/data/seed.ts via tools/web-expected/generate.mjs',
  now: now.toISOString(),
  today,
  seed: data,
  cards: cards.map((c) => c.key),
  overview,
  bills,
  subscriptions,
  yearlyLeap,
  monthlyEnd,
  cash,
  duplicate,
  csv,
  csvQuoted,
  assets,
  jobs,
  leave,
  tasks,
  clearance,
  zatca,
  match,
  nationalities,
  paidThrough,
};
const target = path.resolve(here, '../../app/src/test/resources/web-expected.json');
fs.mkdirSync(path.dirname(target), { recursive: true });
fs.writeFileSync(target, JSON.stringify(result, null, 1));
fs.rmSync(out, { recursive: true, force: true });
console.log(`wrote ${target}: ${cards.length} cards, ${data.expenses.length} expenses`);
