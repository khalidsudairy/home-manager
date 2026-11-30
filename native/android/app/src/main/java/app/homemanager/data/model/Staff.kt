package app.homemanager.data.model

import kotlinx.serialization.Serializable

// Mirrors src/data/types.ts: Properties and Household staff.

@Serializable
enum class PropertyKind { home, farm, apartment, restHouse, other }

@Serializable
data class Property(
    val id: Id,
    /** Empty means "show the kind in the current language". */
    val name: String = "",
    val kind: PropertyKind = PropertyKind.other,
)

@Serializable
enum class StaffRole { driver, cook, nanny, housekeeper, gardener, security, farmWorker, other }

/** One entry per salary level. The first entry is the starting salary; later entries are raises. */
@Serializable
data class SalaryLevel(
    val id: Id,
    val effectiveMonth: MonthKey,
    val amount: Sar,
    val note: String? = null,
)

@Serializable
data class ContractExtension(
    val id: Id,
    val newEnd: IsoDate,
    val addedOn: IsoDate,
    val note: String? = null,
)

/** Iqama or passport: number and expiry. */
@Serializable
data class IdPaper(val number: String = "", val expiry: IsoDate)

@Serializable
data class Contract(
    val start: IsoDate,
    val end: IsoDate,
    val extensions: List<ContractExtension> = emptyList(),
)

@Serializable
enum class StaffStatus { active, left }

@Serializable
data class Staff(
    val id: Id,
    val name: String = "",
    val role: StaffRole = StaffRole.other,
    val nationality: String = "",
    val phone: String? = null,
    val startDate: IsoDate,
    val status: StaffStatus = StaffStatus.active,
    val endDate: IsoDate? = null,
    val propertyIds: List<Id> = emptyList(),
    /** All employment costs count toward this property. */
    val mainPropertyId: Id = "",
    val salaryLevels: List<SalaryLevel> = emptyList(),
    val iqama: IdPaper? = null,
    val passport: IdPaper? = null,
    val contract: Contract? = null,
    /** Paid annual leave days per year. */
    val leaveAllowanceDays: Int? = null,
    /** Salary paid outside the app up to and including this month ("YYYY-MM"); those months count as paid. */
    val paidThrough: MonthKey? = null,
    /** Profile photo (replaces the initials). Kept and synced; not shown yet on Android. */
    val photo: StoredFile? = null,
    /** Staff login, if one was created (Supabase auth user id). */
    val userId: String? = null,
    val username: String? = null,
    /** Picks the avatar gradient. */
    val hue: Int = 0,
)

@Serializable
enum class PaymentMethod { cash, bank }

@Serializable
data class SalaryPayment(
    val id: Id,
    val staffId: Id,
    val month: MonthKey,
    val amount: Sar,
    val paidOn: IsoDate,
    val method: PaymentMethod = PaymentMethod.bank,
)

@Serializable
data class Deduction(
    val id: Id,
    val staffId: Id,
    val month: MonthKey,
    val amount: Sar,
    val reason: String = "",
)

@Serializable
data class Loan(
    val id: Id,
    val staffId: Id,
    val date: IsoDate,
    val amount: Sar,
    val installment: Sar,
    val startMonth: MonthKey,
    val reason: String? = null,
)

@Serializable
enum class BenefitType { ticket, insurance, medical, iqama, visa, other }

@Serializable
data class Benefit(
    val id: Id,
    val staffId: Id,
    val date: IsoDate,
    val type: BenefitType = BenefitType.other,
    val amount: Sar,
    val note: String? = null,
)

@Serializable
enum class LeaveType { annual, sick, emergency, unpaid }

/** Both dates inclusive. */
@Serializable
data class Leave(
    val id: Id,
    val staffId: Id,
    val type: LeaveType = LeaveType.annual,
    val start: IsoDate,
    val end: IsoDate,
    val note: String? = null,
)

@Serializable
enum class ClearanceLineKind { owed, deducted }

@Serializable
data class ClearanceLine(
    val id: Id,
    val labelEn: String = "",
    val labelAr: String = "",
    val amount: Sar,
    val kind: ClearanceLineKind = ClearanceLineKind.owed,
)

/** Final clearance (مخالصة نهائية). Stored and synced, not yet edited in the Android app. */
@Serializable
data class Clearance(
    val id: Id,
    val staffId: Id,
    val createdOn: IsoDate,
    val lastDay: IsoDate,
    val lines: List<ClearanceLine> = emptyList(),
    val notes: String? = null,
    val employerSignature: String? = null,
    val workerSignature: String? = null,
    val signedOn: IsoDate? = null,
)

@Serializable
enum class StaffTaskRepeat { daily, weekly, once }

@Serializable
enum class StaffTaskKind { normal, stockCheck }

@Serializable
data class StaffTask(
    val id: Id,
    val staffId: Id,
    val propertyId: Id = "",
    val title: String = "",
    val repeat: StaffTaskRepeat = StaffTaskRepeat.daily,
    /** For weekly tasks: 0 = Sunday … 6 = Saturday. */
    val weekdays: List<Int>? = null,
    val dueDate: IsoDate? = null,
    val active: Boolean = true,
    /** 'stockCheck' tasks open the quick stock count when ticked. */
    val kind: StaffTaskKind? = null,
)

@Serializable
data class TaskCompletion(
    val id: Id,
    val taskId: Id,
    val date: IsoDate,
    val doneBy: String = "",
)
