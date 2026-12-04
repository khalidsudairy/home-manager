package app.homemanager.data.actions

import app.homemanager.data.model.Benefit
import app.homemanager.data.model.BenefitType
import app.homemanager.data.model.Contract
import app.homemanager.data.model.ContractExtension
import app.homemanager.data.model.Deduction
import app.homemanager.data.model.DocumentOwner
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.Id
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.Loan
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.PaymentMethod
import app.homemanager.data.model.Property
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.model.SalaryLevel
import app.homemanager.data.model.SalaryPayment
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StaffRole
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.store.Collections
import app.homemanager.data.store.HouseholdStore
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.StaffExtras
import app.homemanager.data.model.Clearance
import app.homemanager.data.model.Leave
import app.homemanager.data.model.LeaveType
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskKind
import app.homemanager.data.model.StaffTaskRepeat
import app.homemanager.data.model.StoredFile
import app.homemanager.data.model.TaskCompletion
import java.time.LocalDate

/** What the add/edit staff form collects (port of `StaffInput` in store.ts). */
data class StaffInput(
    val name: String,
    val role: StaffRole,
    val nationality: String,
    val phone: String?,
    val startDate: IsoDate,
    val salary: Double,
    val propertyIds: List<Id>,
    val mainPropertyId: Id,
    val status: StaffStatus,
    val endDate: IsoDate?,
    val iqama: IdPaper?,
    val passport: IdPaper?,
    val contractStart: IsoDate?,
    val contractEnd: IsoDate?,
    val leaveAllowanceDays: Int? = null,
    /** "Salary paid up to": the last month paid before using the app; saved only if at or after the start month. */
    val paidThrough: MonthKey? = null,
)

/** Household staff changes (port of the actions in src/data/store.ts). */
class StaffActions(
    private val store: HouseholdStore,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private fun todayIso() = Dates.toIsoDate(today())

    fun addProperty(name: String, kind: PropertyKind): Id {
        val id = Ids.newId("prop")
        store.upsert(Collections.properties, Property(id, name.trim(), kind))
        return id
    }

    fun addStaff(input: StaffInput): Id {
        val id = Ids.newId("staff")
        val base = Staff(
            id = id,
            role = input.role,
            startDate = input.startDate,
            mainPropertyId = input.mainPropertyId,
            hue = store.data.staff.size % HUE_COUNT,
        )
        store.upsert(Collections.staff, applyInput(base, input))
        return id
    }

    fun updateStaff(id: Id, input: StaffInput) =
        store.modify(Collections.staff, id) { applyInput(it, input) }

    /** Records a month as paid. Any earlier payment for the same month is replaced. */
    fun markPaid(staffId: Id, month: MonthKey, amount: Double, paidOn: IsoDate, method: PaymentMethod) {
        store.edit {
            store.data.payments.filter { it.staffId == staffId && it.month == month }
                .forEach { delete(Collections.payments, it.id) }
            upsert(Collections.payments, SalaryPayment(Ids.newId("pay"), staffId, month, amount, paidOn, method))
        }
    }

    fun unmarkPaid(paymentId: Id) = store.delete(Collections.payments, paymentId)

    /** Adds a raise; a raise in the same month replaces the earlier one. */
    fun addRaise(staffId: Id, effectiveMonth: MonthKey, amount: Double, note: String?) =
        store.modify(Collections.staff, staffId) { s ->
            s.copy(
                salaryLevels = s.salaryLevels.filter { it.effectiveMonth != effectiveMonth } +
                    SalaryLevel(Ids.newId("sl"), effectiveMonth, amount, note?.trim()?.ifEmpty { null }),
            )
        }

    fun addLoan(staffId: Id, amount: Double, installment: Double, startMonth: MonthKey, reason: String?) {
        store.upsert(
            Collections.loans,
            Loan(
                id = Ids.newId("loan"),
                staffId = staffId,
                date = todayIso(),
                amount = amount,
                installment = minOf(installment, amount),
                startMonth = startMonth,
                reason = reason?.trim()?.ifEmpty { null },
            ),
        )
    }

    fun addDeduction(staffId: Id, month: MonthKey, amount: Double, reason: String) =
        store.upsert(Collections.deductions, Deduction(Ids.newId("ded"), staffId, month, amount, reason.trim()))

    fun addBenefit(staffId: Id, date: IsoDate, type: BenefitType, amount: Double, note: String?) =
        store.upsert(
            Collections.benefits,
            Benefit(Ids.newId("ben"), staffId, date, type, amount, note?.trim()?.ifEmpty { null }),
        )

    /** Adds a staff paper. Returns the new id so a file can be attached under it. */
    fun addDocument(
        staffId: Id,
        name: String,
        type: DocumentType,
        expiry: IsoDate?,
        fileName: String?,
        pages: Int? = null,
        path: String? = null,
        id: Id = Ids.newId("doc"),
        mime: String? = null,
        size: Long? = null,
    ): Id {
        store.upsert(
            Collections.documents,
            StaffDocument(
                id = id,
                ownerType = DocumentOwner.staff,
                ownerId = staffId,
                name = name.trim(),
                type = type,
                addedOn = todayIso(),
                expiry = expiry,
                pages = pages,
                fileName = fileName,
                path = path,
                mime = mime,
                size = size?.toDouble(),
            ),
        )
        return id
    }

    fun extendContract(staffId: Id, newEnd: IsoDate, note: String?) =
        store.modify(Collections.staff, staffId) { s ->
            val contract = s.contract ?: return@modify s
            s.copy(
                contract = contract.copy(
                    extensions = contract.extensions +
                        ContractExtension(Ids.newId("ext"), newEnd, todayIso(), note?.trim()?.ifEmpty { null }),
                ),
            )
        }

    // ---------- Leave, tasks, clearance (port of the web staff extras) ----------

    fun saveLeave(staffId: Id, type: LeaveType, start: IsoDate, end: IsoDate, note: String?) =
        store.upsert(Collections.leaves, Leave(Ids.newId("lv"), staffId, type, start, end, note?.trim()?.ifEmpty { null }))

    fun deleteLeave(id: Id) = store.delete(Collections.leaves, id)

    /** Saves a task. Weekly tasks keep their days sorted; a stock-check task opens the count when ticked. */
    fun saveTask(existing: StaffTask?, staffId: Id, propertyId: Id, title: String, repeat: StaffTaskRepeat, weekdays: List<Int>, dueDate: IsoDate?, stockCheck: Boolean) {
        store.upsert(
            Collections.tasks,
            (existing ?: StaffTask(Ids.newId("task"), staffId)).copy(
                staffId = staffId,
                propertyId = existing?.propertyId ?: propertyId,
                title = title.trim(),
                repeat = repeat,
                weekdays = if (repeat == StaffTaskRepeat.weekly) weekdays.sorted() else null,
                dueDate = if (repeat == StaffTaskRepeat.once) dueDate else null,
                active = true,
                kind = if (stockCheck) StaffTaskKind.stockCheck else StaffTaskKind.normal,
            ),
        )
    }

    fun deleteTask(id: Id) = store.delete(Collections.tasks, id)

    /** Ticks a task for a day, or unticks it if it was done. */
    fun toggleTask(task: StaffTask, date: IsoDate, byName: String) {
        val done = StaffExtras.isDone(store.data.taskCompletions, task.id, date)
        if (done != null) store.delete(Collections.taskCompletions, done.id) else completeTask(task.id, date, byName)
    }

    fun completeTask(taskId: Id, date: IsoDate, byName: String) {
        if (StaffExtras.isDone(store.data.taskCompletions, taskId, date) != null) return
        store.upsert(Collections.taskCompletions, TaskCompletion(Ids.newId("tc"), taskId, date, byName))
    }

    fun saveClearance(c: Clearance) = store.upsert(Collections.clearances, c)

    fun setPhoto(staffId: Id, photo: StoredFile?) = store.modify(Collections.staff, staffId) { it.copy(photo = photo) }

    /** Records (or clears) the staff login on the staff record. */
    fun setLogin(staffId: Id, username: String?, userId: String?) =
        store.modify(Collections.staff, staffId) { it.copy(username = username, userId = userId) }

    /** A paper for a staff member, an asset, a property or a project, with its file if one was attached. */
    fun addDocumentFile(ownerType: DocumentOwner, ownerId: Id, id: Id, name: String, type: DocumentType, expiry: IsoDate?, file: StoredFile?, fileName: String?, pages: Int? = null) {
        store.upsert(
            Collections.documents,
            StaffDocument(
                id = id,
                ownerType = ownerType,
                ownerId = ownerId,
                name = name.trim(),
                type = type,
                addedOn = todayIso(),
                expiry = expiry,
                pages = pages,
                fileName = fileName,
                path = file?.path,
                dataUrl = file?.dataUrl,
                mime = file?.mime,
                size = file?.size,
            ),
        )
    }

    fun deleteDocument(id: Id) = store.delete(Collections.documents, id)

    companion object {
        const val HUE_COUNT = 8

        /** Applies the form to a staff record. The form edits the starting salary; raises stay as they are. */
        fun applyInput(base: Staff, input: StaffInput): Staff {
            val levels = base.salaryLevels.sortedBy { it.effectiveMonth }.toMutableList()
            val startMonth = Dates.monthKeyOf(input.startDate)
            if (levels.isEmpty()) {
                levels.add(SalaryLevel(Ids.newId("sl"), startMonth, input.salary))
            } else {
                val first = levels[0]
                levels[0] = first.copy(
                    effectiveMonth = startMonth,
                    amount = if (levels.size == 1) input.salary else first.amount,
                )
            }
            val contract = if (input.contractStart != null && input.contractEnd != null) {
                Contract(input.contractStart, input.contractEnd, base.contract?.extensions ?: emptyList())
            } else {
                null
            }
            return base.copy(
                name = input.name.trim(),
                role = input.role,
                nationality = input.nationality.trim(),
                phone = input.phone?.trim()?.ifEmpty { null },
                startDate = input.startDate,
                status = input.status,
                endDate = if (input.status == StaffStatus.left) input.endDate else null,
                propertyIds = input.propertyIds,
                mainPropertyId = if (input.mainPropertyId in input.propertyIds) {
                    input.mainPropertyId
                } else {
                    input.propertyIds.firstOrNull() ?: input.mainPropertyId
                },
                salaryLevels = levels,
                leaveAllowanceDays = input.leaveAllowanceDays,
                paidThrough = input.paidThrough?.takeIf { it >= Dates.monthKeyOf(input.startDate) },
                iqama = input.iqama,
                passport = input.passport,
                contract = contract,
            )
        }
    }
}
