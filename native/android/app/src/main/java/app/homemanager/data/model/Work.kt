package app.homemanager.data.model

import kotlinx.serialization.Serializable

// Maintenance, service providers, projects, inventory and shopping.

@Serializable
enum class JobKind { recurring, repair }

@Serializable
enum class JobStatus { open, scheduled, done }

@Serializable
data class MaintenanceJob(
    val id: Id,
    val propertyId: Id = "",
    val assetId: Id? = null,
    val title: String = "",
    val kind: JobKind = JobKind.repair,
    val everyMonths: Int? = null,
    val nextDue: IsoDate? = null,
    val status: JobStatus = JobStatus.open,
    val providerId: Id? = null,
    val notes: String? = null,
    val reportId: Id? = null,
)

@Serializable
data class MaintenanceLog(
    val id: Id,
    val jobId: Id,
    val date: IsoDate,
    val cost: Sar? = null,
    val providerId: Id? = null,
    val note: String? = null,
    val expenseId: Id? = null,
)

@Serializable
enum class ReportStatus { new, converted, dismissed }

@Serializable
data class ProblemReport(
    val id: Id,
    val propertyId: Id = "",
    val assetId: Id? = null,
    val description: String = "",
    val descriptionOriginal: String? = null,
    val reportedByName: String = "",
    val reportedByStaffId: Id? = null,
    val date: IsoDate,
    val status: ReportStatus = ReportStatus.new,
    val jobId: Id? = null,
    /**
     * Not in types.ts yet (proposed): a photo of the problem. Uploaded to the reporter's
     * `receipts/<userId>/` folder, the only one staff may write to.
     */
    val photo: StoredFile? = null,
)

@Serializable
enum class ProviderTrade {
    plumber, electrician, ac, pest, cleaning, carpenter, painter, mechanic, landscaping, contractor, other
}

@Serializable
data class Provider(
    val id: Id,
    val name: String = "",
    val company: String? = null,
    val trade: ProviderTrade = ProviderTrade.other,
    val phone: String? = null,
    val rating: Num? = null,
    val notes: String? = null,
)

@Serializable
enum class ProjectKind { landscape, facelift, roof, interior, renovation, other }

@Serializable
enum class ProjectStatus { idea, planning, inProgress, done }

@Serializable
data class Quote(
    val id: Id,
    val providerId: Id? = null,
    val amount: Sar,
    val note: String? = null,
    val accepted: Boolean? = null,
)

@Serializable
data class Project(
    val id: Id,
    val propertyId: Id = "",
    val name: String = "",
    val kind: ProjectKind = ProjectKind.other,
    val status: ProjectStatus = ProjectStatus.idea,
    val budget: Sar? = null,
    val start: IsoDate? = null,
    val end: IsoDate? = null,
    val quotes: List<Quote> = emptyList(),
    val notes: String? = null,
)

@Serializable
data class InventoryItem(
    val id: Id,
    val propertyId: Id = "",
    val name: String = "",
    val nameOriginal: String? = null,
    val unit: String? = null,
    val quantity: Num = 0.0,
    val lowAt: Num = 0.0,
    val assetId: Id? = null,
)

@Serializable
data class ShoppingItem(
    val id: Id,
    val propertyId: Id = "",
    val name: String = "",
    val nameOriginal: String? = null,
    val quantity: String? = null,
    val addedByName: String = "",
    val done: Boolean = false,
    val inventoryItemId: Id? = null,
)

/** A finished stock count at a property (shown as "Stock checked 2 hours ago by Lakshmi"). */
@Serializable
data class StockCheck(
    val id: Id,
    val propertyId: Id = "",
    /** ISO 8601 date-time. */
    val at: String,
    val byName: String = "",
    val staffId: Id? = null,
)

/** Local activity log entry (the server keeps its own). Not synced. */
@Serializable
data class ActivityEntry(
    val id: Id,
    val at: String,
    val who: String,
    /** State key of the collection, e.g. "payments" (as in the web app). */
    val collection: String,
    val action: ActivityAction,
    val label: String = "",
)

@Serializable
enum class ActivityAction { add, change, delete }
