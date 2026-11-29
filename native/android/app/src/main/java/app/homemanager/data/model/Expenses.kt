package app.homemanager.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Category(
    val id: Id,
    val name: String = "",
    val nameAr: String? = null,
    val icon: String = "tag",
    val builtIn: Boolean? = null,
)

@Serializable
data class Store(
    val id: Id,
    val name: String = "",
    /** Icon name from the shared icon set, used when there is no logo. */
    val icon: String = "store",
    /** Hex color for the store tile. */
    val color: String = "#6A6A6A",
    val defaultCategoryId: Id? = null,
    val vatNumber: String? = null,
    /** Other spellings that should match this store. */
    val aliases: List<String>? = null,
)

@Serializable
enum class ExpenseMethod {
    cash, mada, credit, applePay, bank, staffCash;

    companion object {
        /** Display order, as in types.ts EXPENSE_METHODS. */
        val ORDER = listOf(mada, credit, applePay, cash, bank, staffCash)
    }
}

@Serializable
enum class ExpenseStatus { approved, pending, rejected }

@Serializable
enum class ExpenseSource { manual, qr, photo, bill, subscription }

@Serializable
data class ReceiptQR(
    val seller: String = "",
    val vatNumber: String = "",
    val timestamp: String = "",
    val total: Sar = 0.0,
    val vat: Sar = 0.0,
)

@Serializable
data class Receipt(val fileName: String? = null, val path: String? = null, val qr: ReceiptQR? = null)

@Serializable
data class ExpenseLinks(
    val assetId: Id? = null,
    val staffId: Id? = null,
    val room: String? = null,
    val projectId: Id? = null,
    val billStatementId: Id? = null,
    val subscriptionId: Id? = null,
    val jobId: Id? = null,
)

@Serializable
data class Expense(
    val id: Id,
    val date: IsoDate,
    val amount: Sar,
    val vat: Sar? = null,
    val storeId: Id? = null,
    val categoryId: Id = "",
    val propertyId: Id = "",
    val method: ExpenseMethod = ExpenseMethod.cash,
    /** Who paid: a household member's name, or the staff member when paidByStaffId is set. */
    val paidByName: String = "",
    val paidByStaffId: Id? = null,
    val note: String? = null,
    val noteOriginal: String? = null,
    val status: ExpenseStatus = ExpenseStatus.approved,
    val source: ExpenseSource = ExpenseSource.manual,
    val receipt: Receipt? = null,
    val links: ExpenseLinks? = null,
    val createdBy: String? = null,
)

@Serializable
enum class BillKind { electricity, water, internet, mobile, gas, rent, other }

@Serializable
data class Bill(
    val id: Id,
    val kind: BillKind = BillKind.other,
    val name: String = "",
    val propertyId: Id = "",
    val provider: String? = null,
    val accountNumber: String? = null,
    val dueDay: Int? = null,
)

@Serializable
data class BillStatement(
    val id: Id,
    val billId: Id,
    val month: MonthKey,
    val amount: Sar,
    val dueDate: IsoDate,
    val paidOn: IsoDate? = null,
    val expenseId: Id? = null,
)

@Serializable
enum class SubscriptionCycle { monthly, yearly }

@Serializable
data class Subscription(
    val id: Id,
    val name: String = "",
    val amount: Sar,
    val cycle: SubscriptionCycle = SubscriptionCycle.monthly,
    val nextRenewal: IsoDate,
    val categoryId: Id = "",
    val method: ExpenseMethod = ExpenseMethod.credit,
    val active: Boolean = true,
    val storeId: Id? = null,
)

@Serializable
data class Budget(val id: Id, val categoryId: Id, val monthlyLimit: Sar)

@Serializable
enum class CashKind {
    topup,
    expense,
    @SerialName("return")
    returned,
}

/** Cash given to a staff member and spent by them. Top-ups are positive, spending negative. */
@Serializable
data class CashTransaction(
    val id: Id,
    val staffId: Id,
    val date: IsoDate,
    val amount: Sar,
    val kind: CashKind = CashKind.topup,
    val expenseId: Id? = null,
    val note: String? = null,
)
