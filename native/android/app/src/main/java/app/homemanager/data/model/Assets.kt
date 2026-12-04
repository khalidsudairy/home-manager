package app.homemanager.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class AssetType { vehicle, system, appliance, electronics, smartDevice, valuable, property, other }

@Serializable
enum class AssetStatus { working, needsRepair, broken, sold, disposed, wishlist }

@Serializable
data class SparePart(val id: Id, val name: String = "", val spec: String? = null)

@Serializable
data class MileageEntry(val date: IsoDate, val km: Num)

@Serializable
data class VehicleInfo(
    val plate: String? = null,
    val vin: String? = null,
    val istimaraExpiry: IsoDate? = null,
    val insuranceCompany: String? = null,
    val insuranceExpiry: IsoDate? = null,
    val fahasExpiry: IsoDate? = null,
    val mileage: List<MileageEntry> = emptyList(),
    val oilEveryKm: Num? = null,
    val oilEveryMonths: Int? = null,
    val lastOil: MileageEntry? = null,
    val driverStaffId: Id? = null,
)

@Serializable
data class SmartInfo(val app: String? = null, val hub: String? = null)

@Serializable
data class WishlistInfo(val link: String? = null, val expectedPrice: Sar? = null)

@Serializable
data class Asset(
    val id: Id,
    val propertyId: Id = "",
    val type: AssetType = AssetType.other,
    val name: String = "",
    val location: String? = null,
    val brand: String? = null,
    val model: String? = null,
    val serial: String? = null,
    val purchaseDate: IsoDate? = null,
    val storeId: Id? = null,
    val warrantyEnd: IsoDate? = null,
    val status: AssetStatus = AssetStatus.working,
    val specs: String? = null,
    val notes: String? = null,
    val vehicle: VehicleInfo? = null,
    val smart: SmartInfo? = null,
    val spareParts: List<SparePart>? = null,
    val wishlist: WishlistInfo? = null,
    /** Years over which the estimated value falls to zero. */
    val lifeYears: Num? = null,
    /** The first photo is the cover. Kept and synced; not shown yet on Android. */
    val photos: List<AssetPhoto>? = null,
    val hue: Int = 0,
)

/** A photo of an asset (`StoredFile & { id, addedOn }` in types.ts). */
@Serializable
data class AssetPhoto(
    val id: Id,
    val addedOn: IsoDate,
    val path: String? = null,
    val dataUrl: String? = null,
    val mime: String? = null,
    val size: Num? = null,
)

/** Money about an asset, kept apart so staff (who can see assets) never see prices. Admins only. */
@Serializable
data class AssetCost(
    val id: Id,
    val assetId: Id,
    val purchasePrice: Sar? = null,
    val valueOverride: Sar? = null,
)

@Serializable
enum class VehicleEventKind { fine, accident }

@Serializable
data class VehicleEvent(
    val id: Id,
    val assetId: Id,
    val kind: VehicleEventKind = VehicleEventKind.fine,
    val date: IsoDate,
    val amount: Sar? = null,
    val note: String? = null,
)
