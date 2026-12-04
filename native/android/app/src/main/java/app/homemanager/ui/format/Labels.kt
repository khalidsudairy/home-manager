package app.homemanager.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.model.ActivityAction
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.BillKind
import app.homemanager.data.model.CashKind
import app.homemanager.data.model.LeaveType
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.model.StaffTaskRepeat
import app.homemanager.data.model.SubscriptionCycle
import app.homemanager.data.model.VehicleEventKind
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.BenefitType
import app.homemanager.data.model.Category
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.PaymentMethod
import app.homemanager.data.model.ProjectKind
import app.homemanager.data.model.ProjectStatus
import app.homemanager.data.model.Property
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.model.ProviderTrade
import app.homemanager.data.model.StaffRole
import app.homemanager.data.settings.Accent
import app.homemanager.data.settings.Lang
import app.homemanager.data.settings.ModePref
import app.homemanager.logic.AssetDateKind
import app.homemanager.logic.DateAlertKind

// Enum → string resource. Explicit `when`s so R8 can see every resource that is used.

fun roleLabel(r: StaffRole) = when (r) {
    StaffRole.driver -> R.string.role_driver
    StaffRole.cook -> R.string.role_cook
    StaffRole.nanny -> R.string.role_nanny
    StaffRole.housekeeper -> R.string.role_housekeeper
    StaffRole.gardener -> R.string.role_gardener
    StaffRole.security -> R.string.role_security
    StaffRole.farmWorker -> R.string.role_farmWorker
    StaffRole.other -> R.string.role_other
}

fun kindLabel(k: PropertyKind) = when (k) {
    PropertyKind.home -> R.string.kind_home
    PropertyKind.farm -> R.string.kind_farm
    PropertyKind.apartment -> R.string.kind_apartment
    PropertyKind.restHouse -> R.string.kind_restHouse
    PropertyKind.other -> R.string.kind_other
}

fun benefitLabel(b: BenefitType) = when (b) {
    BenefitType.ticket -> R.string.benefit_ticket
    BenefitType.insurance -> R.string.benefit_insurance
    BenefitType.medical -> R.string.benefit_medical
    BenefitType.iqama -> R.string.benefit_iqama
    BenefitType.visa -> R.string.benefit_visa
    BenefitType.other -> R.string.benefit_other
}

fun docLabel(d: DocumentType) = when (d) {
    DocumentType.passport -> R.string.doc_passport
    DocumentType.iqama -> R.string.doc_iqama
    DocumentType.contract -> R.string.doc_contract
    DocumentType.medical -> R.string.doc_medical
    DocumentType.receipt -> R.string.doc_receipt
    DocumentType.warranty -> R.string.doc_warranty
    DocumentType.manual -> R.string.doc_manual
    DocumentType.registration -> R.string.doc_registration
    DocumentType.insurance -> R.string.doc_insurance
    DocumentType.drawing -> R.string.doc_drawing
    DocumentType.other -> R.string.doc_other
}

fun payMethodLabel(m: PaymentMethod) = when (m) {
    PaymentMethod.cash -> R.string.method_cash
    PaymentMethod.bank -> R.string.method_bank
}

fun expenseMethodLabel(m: ExpenseMethod) = when (m) {
    ExpenseMethod.cash -> R.string.em_cash
    ExpenseMethod.mada -> R.string.em_mada
    ExpenseMethod.credit -> R.string.em_credit
    ExpenseMethod.applePay -> R.string.em_applePay
    ExpenseMethod.bank -> R.string.em_bank
    ExpenseMethod.staffCash -> R.string.em_staffCash
}

fun expenseStatusLabel(s: ExpenseStatus) = when (s) {
    ExpenseStatus.approved -> R.string.status_approved
    ExpenseStatus.pending -> R.string.status_pending
    ExpenseStatus.rejected -> R.string.status_rejected
}

fun assetTypeLabel(t: AssetType) = when (t) {
    AssetType.vehicle -> R.string.type_vehicle
    AssetType.system -> R.string.type_system
    AssetType.appliance -> R.string.type_appliance
    AssetType.electronics -> R.string.type_electronics
    AssetType.smartDevice -> R.string.type_smartDevice
    AssetType.valuable -> R.string.type_valuable
    AssetType.property -> R.string.type_property
    AssetType.other -> R.string.type_other
}

fun assetStatusLabel(s: AssetStatus) = when (s) {
    AssetStatus.working -> R.string.astatus_working
    AssetStatus.needsRepair -> R.string.astatus_needsRepair
    AssetStatus.broken -> R.string.astatus_broken
    AssetStatus.sold -> R.string.astatus_sold
    AssetStatus.disposed -> R.string.astatus_disposed
    AssetStatus.wishlist -> R.string.astatus_wishlist
}

fun assetDateLabel(k: AssetDateKind) = when (k) {
    AssetDateKind.warranty -> R.string.date_warranty
    AssetDateKind.istimara -> R.string.date_istimara
    AssetDateKind.insurance -> R.string.date_insurance
    AssetDateKind.fahas -> R.string.date_fahas
    AssetDateKind.oil -> R.string.date_oil
}

fun tradeLabel(t: ProviderTrade) = when (t) {
    ProviderTrade.plumber -> R.string.trade_plumber
    ProviderTrade.electrician -> R.string.trade_electrician
    ProviderTrade.ac -> R.string.trade_ac
    ProviderTrade.pest -> R.string.trade_pest
    ProviderTrade.cleaning -> R.string.trade_cleaning
    ProviderTrade.carpenter -> R.string.trade_carpenter
    ProviderTrade.painter -> R.string.trade_painter
    ProviderTrade.mechanic -> R.string.trade_mechanic
    ProviderTrade.landscaping -> R.string.trade_landscaping
    ProviderTrade.contractor -> R.string.trade_contractor
    ProviderTrade.other -> R.string.trade_other
}

fun jobKindLabel(k: JobKind) = when (k) {
    JobKind.recurring -> R.string.kind_recurring
    JobKind.repair -> R.string.kind_repair
}

fun jobStatusLabel(s: JobStatus) = when (s) {
    JobStatus.open -> R.string.jobStatus_open
    JobStatus.scheduled -> R.string.jobStatus_scheduled
    JobStatus.done -> R.string.jobStatus_done
}

fun projectKindLabel(k: ProjectKind) = when (k) {
    ProjectKind.landscape -> R.string.pkind_landscape
    ProjectKind.facelift -> R.string.pkind_facelift
    ProjectKind.roof -> R.string.pkind_roof
    ProjectKind.interior -> R.string.pkind_interior
    ProjectKind.renovation -> R.string.pkind_renovation
    ProjectKind.other -> R.string.pkind_other
}

fun projectStatusLabel(s: ProjectStatus) = when (s) {
    ProjectStatus.idea -> R.string.pstatus_idea
    ProjectStatus.planning -> R.string.pstatus_planning
    ProjectStatus.inProgress -> R.string.pstatus_inProgress
    ProjectStatus.done -> R.string.pstatus_done
}

fun alertKindLabel(k: DateAlertKind) = when (k) {
    DateAlertKind.iqama -> R.string.alertIqama
    DateAlertKind.passport -> R.string.alertPassport
    DateAlertKind.contract -> R.string.alertContract
}

fun accentLabel(a: Accent) = when (a) {
    Accent.coral -> R.string.accent_coral
    Accent.tangerine -> R.string.accent_tangerine
    Accent.green -> R.string.accent_green
    Accent.teal -> R.string.accent_teal
    Accent.ocean -> R.string.accent_ocean
    Accent.indigo -> R.string.accent_indigo
    Accent.plum -> R.string.accent_plum
    Accent.graphite -> R.string.accent_graphite
    Accent.dynamic -> R.string.accent_dynamic
}

fun modeLabel(m: ModePref) = when (m) {
    ModePref.system -> R.string.mode_system
    ModePref.light -> R.string.mode_light
    ModePref.dark -> R.string.mode_dark
}

fun leaveLabel(l: LeaveType) = when (l) {
    LeaveType.annual -> R.string.leave_annual
    LeaveType.sick -> R.string.leave_sick
    LeaveType.emergency -> R.string.leave_emergency
    LeaveType.unpaid -> R.string.leave_unpaid
}

fun repeatLabel(r: StaffTaskRepeat) = when (r) {
    StaffTaskRepeat.daily -> R.string.repeat_daily
    StaffTaskRepeat.weekly -> R.string.repeat_weekly
    StaffTaskRepeat.once -> R.string.repeat_once
}

fun billKindLabel(k: BillKind) = when (k) {
    BillKind.electricity -> R.string.bill_electricity
    BillKind.water -> R.string.bill_water
    BillKind.internet -> R.string.bill_internet
    BillKind.mobile -> R.string.bill_mobile
    BillKind.gas -> R.string.bill_gas
    BillKind.rent -> R.string.bill_rent
    BillKind.other -> R.string.bill_other
}

fun cashKindLabel(k: CashKind) = when (k) {
    CashKind.topup -> R.string.cash_topup
    CashKind.expense -> R.string.cash_expense
    CashKind.returned -> R.string.cash_return
}

fun cycleLabel(c: SubscriptionCycle) = when (c) {
    SubscriptionCycle.monthly -> R.string.monthly
    SubscriptionCycle.yearly -> R.string.yearly
}

fun vehicleEventLabel(k: VehicleEventKind) = when (k) {
    VehicleEventKind.fine -> R.string.ve_fine
    VehicleEventKind.accident -> R.string.ve_accident
}

fun reportStatusLabel(s: ReportStatus) = when (s) {
    ReportStatus.new -> R.string.report_new
    ReportStatus.converted -> R.string.report_converted
    ReportStatus.dismissed -> R.string.report_dismissed
}

fun activityActionLabel(a: ActivityAction) = when (a) {
    ActivityAction.add -> R.string.act_add
    ActivityAction.change -> R.string.act_change
    ActivityAction.delete -> R.string.act_delete
}

/** The web's `coll_<name>` labels for the activity log (null for a collection it doesn't name). */
fun collectionLabel(remote: String): Int? = when (remote) {
    "properties" -> R.string.coll_properties
    "staff" -> R.string.coll_staff
    "payments" -> R.string.coll_payments
    "deductions" -> R.string.coll_deductions
    "loans" -> R.string.coll_loans
    "benefits" -> R.string.coll_benefits
    "documents" -> R.string.coll_documents
    "leaves" -> R.string.coll_leaves
    "clearances" -> R.string.coll_clearances
    "tasks" -> R.string.coll_tasks
    "taskCompletions" -> R.string.coll_taskCompletions
    "categories" -> R.string.coll_categories
    "stores" -> R.string.coll_stores
    "expenses" -> R.string.coll_expenses
    "bills" -> R.string.coll_bills
    "billStatements" -> R.string.coll_billStatements
    "subscriptions" -> R.string.coll_subscriptions
    "budgets" -> R.string.coll_budgets
    "cash" -> R.string.coll_cash
    "assets" -> R.string.coll_assets
    "assetCosts" -> R.string.coll_assetCosts
    "vehicleEvents" -> R.string.coll_vehicleEvents
    "jobs" -> R.string.coll_jobs
    "jobLogs" -> R.string.coll_jobLogs
    "reports" -> R.string.coll_reports
    "providers" -> R.string.coll_providers
    "projects" -> R.string.coll_projects
    "inventory" -> R.string.coll_inventory
    "shopping" -> R.string.coll_shopping
    "stockChecks" -> R.string.coll_stockChecks
    else -> null
}

/** A property's display name: what the user typed, or its kind in the current language. */
@Composable
fun propertyName(p: Property?): String = when {
    p == null -> "—"
    p.name.isNotBlank() -> p.name
    else -> stringResource(kindLabel(p.kind))
}

@Composable
fun propertyNameById(properties: List<Property>, id: String): String = propertyName(properties.firstOrNull { it.id == id })

/** Category name in the current language. */
fun categoryName(c: Category?, lang: Lang): String = when {
    c == null -> "—"
    lang == Lang.ar && !c.nameAr.isNullOrBlank() -> c.nameAr
    else -> c.name
}
