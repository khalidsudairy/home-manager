package app.homemanager.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class DocumentOwner { staff, asset, property, project }

@Serializable
enum class DocumentType {
    passport, iqama, contract, medical, receipt, warranty, manual, registration, insurance, drawing, other;

    companion object {
        val STAFF = listOf(passport, iqama, contract, medical, other)
        val ASSET = listOf(receipt, warranty, manual, registration, insurance, drawing, contract, other)
    }
}

/** Staff papers, asset papers, property papers and project files (collection `documents`). */
@Serializable
data class StaffDocument(
    val id: Id,
    val ownerType: DocumentOwner = DocumentOwner.staff,
    val ownerId: Id = "",
    val name: String = "",
    val type: DocumentType = DocumentType.other,
    val addedOn: IsoDate,
    val expiry: IsoDate? = null,
    val pages: Int? = null,
    val fileName: String? = null,
    /** Path in the Supabase storage bucket `household-files`. */
    val path: String? = null,
    /** Web sample-data mode only (the file itself); never written by this app. */
    val dataUrl: String? = null,
    val mime: String? = null,
    val size: Num? = null,
    /** Not in types.ts: the first web preview wrote `staffId` instead of ownerType/ownerId. Read for compatibility only. */
    val staffId: Id? = null,
) {
    /** Owner id, falling back to the legacy `staffId` field. */
    val effectiveOwnerId: Id get() = ownerId.ifEmpty { staffId.orEmpty() }

    fun belongsToStaff(id: Id): Boolean = ownerType == DocumentOwner.staff && effectiveOwnerId == id
}
