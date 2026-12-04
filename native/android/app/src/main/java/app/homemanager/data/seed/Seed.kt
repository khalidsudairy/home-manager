package app.homemanager.data.seed

import app.homemanager.data.model.Benefit
import app.homemanager.data.model.BenefitType
import app.homemanager.data.model.Contract
import app.homemanager.data.model.ContractExtension
import app.homemanager.data.model.Deduction
import app.homemanager.data.model.DocumentOwner
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.Leave
import app.homemanager.data.model.LeaveType
import app.homemanager.data.model.Loan
import app.homemanager.data.model.PaymentMethod
import app.homemanager.data.model.Property
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.model.SalaryLevel
import app.homemanager.data.model.SalaryPayment
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StaffRole
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskKind
import app.homemanager.data.model.StaffTaskRepeat
import app.homemanager.data.model.TaskCompletion
import app.homemanager.data.store.AppData
import app.homemanager.logic.Dates
import app.homemanager.logic.Payroll
import java.time.Instant
import java.time.LocalDate

/**
 * Example household used when Supabase isn't set up: a port of buildSeed() in src/data/seed.ts.
 * Dates are relative to [now] so reminders always look realistic.
 * These are invented people, places and numbers, not real records.
 */
object Seed {
    const val HOME = "prop-home"
    const val FARM = "prop-farm"

    fun build(now: LocalDate, instant: Instant = Instant.now()): AppData {
        val ctx = SeedContext(now, instant)
        return SeedHousehold.addTo(buildStaff(ctx), ctx)
    }

    private fun buildStaff(ctx: SeedContext): AppData {
        val today = ctx.today
        val thisMonth = ctx.thisMonth
        fun d(n: Int) = ctx.days(n)

        val properties = listOf(
            Property(id = HOME, name = "", kind = PropertyKind.home),
            Property(id = FARM, name = "", kind = PropertyKind.farm),
        )

        val driverStart = ctx.yearsAgo(4, 7, 10)
        val nannyStart = ctx.yearsAgo(3, 2, 1)
        val cookStart = ctx.yearsAgo(5, 9, 15)
        val farmStart = ctx.yearsAgo(2, 0, 20)
        val driverMonth = Dates.monthKeyOf(driverStart)
        val nannyMonth = Dates.monthKeyOf(nannyStart)
        val cookMonth = Dates.monthKeyOf(cookStart)
        val farmMonth = Dates.monthKeyOf(farmStart)

        val staff = listOf(
            Staff(
                id = "staff-driver",
                name = "Rahim Uddin",
                role = StaffRole.driver,
                nationality = "Bangladesh",
                phone = "050 123 4567",
                startDate = driverStart,
                status = StaffStatus.active,
                propertyIds = listOf(HOME, FARM),
                mainPropertyId = HOME,
                salaryLevels = listOf(
                    SalaryLevel("sl-d1", driverMonth, 1800.0),
                    SalaryLevel("sl-d2", Dates.addMonths(driverMonth, 14), 2000.0, "After first year"),
                    SalaryLevel("sl-d3", Dates.addMonths(driverMonth, 33), 2300.0, "Took on farm trips"),
                ),
                iqama = IdPaper("2451 8890 12", d(21)),
                passport = IdPaper("BX0912734", d(410)),
                contract = Contract(
                    start = Dates.addDays(driverStart, 730),
                    end = Dates.addDays(driverStart, 1459),
                    extensions = listOf(ContractExtension("ext-d1", d(132), d(-230), "Extended one year")),
                ),
                leaveAllowanceDays = 30,
                hue = 0,
            ),
            Staff(
                id = "staff-nanny",
                name = "Maria Santos",
                role = StaffRole.nanny,
                nationality = "Philippines",
                phone = "055 987 6543",
                startDate = nannyStart,
                status = StaffStatus.active,
                propertyIds = listOf(HOME),
                mainPropertyId = HOME,
                salaryLevels = listOf(
                    SalaryLevel("sl-n1", nannyMonth, 2000.0),
                    SalaryLevel("sl-n2", Dates.addMonths(nannyMonth, 12), 2200.0),
                    SalaryLevel("sl-n3", Dates.addMonths(nannyMonth, 24), 2500.0, "Second child"),
                ),
                iqama = IdPaper("2398 1102 77", d(140)),
                passport = IdPaper("P4471209B", d(74)),
                contract = Contract(nannyStart, Dates.addDays(nannyStart, 729), listOf(ContractExtension("ext-n1", d(640), d(-95)))),
                leaveAllowanceDays = 30,
                hue = 3,
            ),
            Staff(
                id = "staff-cook",
                name = "Lakshmi Perera",
                role = StaffRole.cook,
                nationality = "Sri Lanka",
                phone = "053 444 2210",
                startDate = cookStart,
                status = StaffStatus.active,
                propertyIds = listOf(HOME),
                mainPropertyId = HOME,
                salaryLevels = listOf(
                    SalaryLevel("sl-c1", cookMonth, 1700.0),
                    SalaryLevel("sl-c2", Dates.addMonths(cookMonth, 13), 1900.0),
                    SalaryLevel("sl-c3", Dates.addMonths(cookMonth, 25), 2100.0),
                    SalaryLevel("sl-c4", Dates.addMonths(cookMonth, 37), 2300.0),
                    SalaryLevel("sl-c5", Dates.addMonths(cookMonth, 49), 2500.0),
                    SalaryLevel("sl-c6", Dates.addMonths(cookMonth, 61), 2700.0, "Yearly raise"),
                ),
                iqama = IdPaper("2310 5567 40", d(-3)),
                passport = IdPaper("N8834521", d(820)),
                contract = Contract(start = d(-685), end = d(45)),
                leaveAllowanceDays = 30,
                hue = 1,
            ),
            Staff(
                id = "staff-farm",
                name = "Abdul Kareem",
                role = StaffRole.farmWorker,
                nationality = "Pakistan",
                phone = "058 300 7781",
                startDate = farmStart,
                status = StaffStatus.active,
                propertyIds = listOf(FARM),
                mainPropertyId = FARM,
                salaryLevels = listOf(
                    SalaryLevel("sl-f1", farmMonth, 1500.0),
                    SalaryLevel("sl-f2", Dates.addMonths(farmMonth, 13), 1650.0),
                ),
                iqama = IdPaper("2477 0031 85", d(300)),
                passport = IdPaper("AK5510293", d(900)),
                contract = Contract(
                    farmStart,
                    Dates.addDays(farmStart, 729),
                    listOf(ContractExtension("ext-f1", Dates.addDays(farmStart, 1459), d(-40))),
                ),
                leaveAllowanceDays = 30,
                hue = 2,
            ),
        )

        val loans = listOf(
            Loan("loan-d1", "staff-driver", ctx.ago(5, 15), 3000.0, 500.0, Dates.addMonths(thisMonth, -4), "Family emergency at home"),
        )
        val deductions = listOf(
            Deduction("ded-n1", "staff-nanny", Dates.addMonths(thisMonth, -1), 160.0, "2 days unpaid leave"),
        )
        val benefits = listOf(
            Benefit("ben-d1", "staff-driver", ctx.ago(16, 3), BenefitType.ticket, 2450.0, "Dhaka return ticket"),
            Benefit("ben-d2", "staff-driver", ctx.ago(10, 12), BenefitType.insurance, 1200.0),
            Benefit("ben-d3", "staff-driver", ctx.ago(8, 21), BenefitType.medical, 380.0, "Dental"),
            Benefit("ben-d4", "staff-driver", ctx.ago(11, 2), BenefitType.iqama, 650.0),
            Benefit("ben-n1", "staff-nanny", ctx.ago(11, 18), BenefitType.ticket, 2900.0, "Manila return ticket"),
            Benefit("ben-n2", "staff-nanny", ctx.ago(9, 5), BenefitType.insurance, 1200.0),
            Benefit("ben-c1", "staff-cook", ctx.ago(6, 9), BenefitType.visa, 200.0, "Vacation to Colombo"),
            Benefit("ben-c2", "staff-cook", ctx.ago(6, 9), BenefitType.ticket, 2100.0),
            Benefit("ben-f1", "staff-farm", ctx.ago(3, 27), BenefitType.medical, 540.0, "Clinic visit"),
        )

        val documents = staff.flatMapIndexed { i, s ->
            listOf(
                staffDoc("doc-${s.id}-p", s.id, "Passport", DocumentType.passport, s.startDate, s.passport?.expiry, 2),
                staffDoc("doc-${s.id}-i", s.id, "Iqama", DocumentType.iqama, d(-120 - i * 30), s.iqama?.expiry, 2),
                staffDoc("doc-${s.id}-c", s.id, "Employment contract", DocumentType.contract, s.contract?.start ?: s.startDate, null, 3),
            )
        }

        // Every month up to last month is paid. This month is paid only for the nanny.
        val payments = ArrayList<SalaryPayment>()
        for (s in staff) {
            for (month in Dates.monthRange(Dates.monthKeyOf(s.startDate), thisMonth)) {
                if (month == thisMonth && s.id != "staff-nanny") continue
                val b = Payroll.monthBreakdown(s, month, deductions, loans)
                payments.add(
                    SalaryPayment(
                        id = "pay-${s.id}-$month",
                        staffId = s.id,
                        month = month,
                        amount = b.net,
                        paidOn = if (month == thisMonth) d(-1) else Dates.addDays(Dates.lastDayOfMonth(month), -1),
                        method = if (s.role == StaffRole.farmWorker) PaymentMethod.cash else PaymentMethod.bank,
                    ),
                )
            }
        }

        // Leave: the cook and the driver overlap next month, so the calendar shows a warning.
        val leaves = listOf(
            Leave("lv-c1", "staff-cook", LeaveType.annual, d(20), d(33), "Visiting family"),
            Leave("lv-d1", "staff-driver", LeaveType.annual, d(28), d(37)),
            Leave("lv-n1", "staff-nanny", LeaveType.sick, d(-40), d(-39)),
            Leave("lv-n2", "staff-nanny", LeaveType.unpaid, ctx.ago(1, 10), ctx.ago(1, 11), "Personal"),
            Leave("lv-f1", "staff-farm", LeaveType.annual, d(-120), d(-101)),
        )

        val tasks = listOf(
            StaffTask("task-c1", "staff-cook", HOME, "Prepare lunch and dinner menu", StaffTaskRepeat.daily),
            StaffTask("task-c2", "staff-cook", HOME, "Fridge and pantry check", StaffTaskRepeat.daily, kind = StaffTaskKind.stockCheck),
            StaffTask("task-d1", "staff-driver", HOME, "School run at 6:45", StaffTaskRepeat.weekly, weekdays = listOf(0, 1, 2, 3, 4)),
            StaffTask("task-d2", "staff-driver", HOME, "Wash both cars", StaffTaskRepeat.weekly, weekdays = listOf(5)),
            StaffTask("task-n1", "staff-nanny", HOME, "Kids' homework and reading", StaffTaskRepeat.daily),
            StaffTask("task-f1", "staff-farm", FARM, "Water the palm trees", StaffTaskRepeat.daily),
            StaffTask("task-f2", "staff-farm", FARM, "Check generator fuel level", StaffTaskRepeat.weekly, weekdays = listOf(6)),
        )
        val taskCompletions = listOf(
            TaskCompletion("tc-1", "task-c1", today, "Lakshmi Perera"),
            TaskCompletion("tc-2", "task-f1", today, "Abdul Kareem"),
        )

        return AppData(
            properties = properties,
            staff = staff,
            payments = payments,
            deductions = deductions,
            loans = loans,
            benefits = benefits,
            documents = documents,
            leaves = leaves,
            tasks = tasks,
            taskCompletions = taskCompletions,
        )
    }

    private fun staffDoc(id: String, staffId: String, name: String, type: DocumentType, addedOn: IsoDate, expiry: IsoDate?, pages: Int) =
        StaffDocument(
            id = id,
            ownerType = DocumentOwner.staff,
            ownerId = staffId,
            name = name,
            type = type,
            addedOn = addedOn,
            expiry = expiry,
            pages = pages,
        )
}
