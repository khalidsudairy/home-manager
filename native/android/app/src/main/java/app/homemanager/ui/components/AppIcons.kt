package app.homemanager.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Cottage
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SettingsInputComponent
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.ui.graphics.vector.ImageVector
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.BenefitType
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.PropertyKind

/** Icon names stored in data (`Category.icon`, `Store.icon`, shared with the web icon set) → Material icons. */
fun namedIcon(name: String?): ImageVector = when (name) {
    "cart" -> Icons.Outlined.ShoppingCart
    "bolt" -> Icons.Outlined.Bolt
    "wrench" -> Icons.Outlined.Build
    "fuel" -> Icons.Outlined.LocalGasStation
    "box" -> Icons.Outlined.Inventory2
    "utensils", "restaurant" -> Icons.Outlined.Restaurant
    "pulse" -> Icons.Outlined.LocalHospital
    "smile" -> Icons.Outlined.ChildCare
    "repeat" -> Icons.Outlined.Repeat
    "leaf" -> Icons.Outlined.Spa
    "hammer" -> Icons.Outlined.Handyman
    "store" -> Icons.Outlined.Store
    "receipt" -> Icons.AutoMirrored.Outlined.ReceiptLong
    "tv" -> Icons.Outlined.Tv
    "gift" -> Icons.Outlined.CardGiftcard
    "users" -> Icons.Outlined.Groups
    else -> Icons.Outlined.Sell
}

fun propertyIcon(kind: PropertyKind?): ImageVector = when (kind) {
    PropertyKind.home -> Icons.Outlined.Home
    PropertyKind.farm -> Icons.Outlined.Agriculture
    PropertyKind.apartment -> Icons.Outlined.Apartment
    PropertyKind.restHouse -> Icons.Outlined.Cottage
    PropertyKind.other, null -> Icons.Outlined.Place
}

fun assetIcon(type: AssetType): ImageVector = when (type) {
    AssetType.vehicle -> Icons.Outlined.DirectionsCar
    AssetType.system -> Icons.Outlined.SettingsInputComponent
    AssetType.appliance -> Icons.Outlined.Kitchen
    AssetType.electronics -> Icons.Outlined.Tv
    AssetType.smartDevice -> Icons.Outlined.DevicesOther
    AssetType.valuable -> Icons.Outlined.Diamond
    AssetType.property -> Icons.Outlined.HomeWork
    AssetType.other -> Icons.Outlined.Inventory2
}

fun benefitIcon(type: BenefitType): ImageVector = when (type) {
    BenefitType.ticket -> Icons.Outlined.Flight
    BenefitType.insurance -> Icons.Outlined.Shield
    BenefitType.medical -> Icons.Outlined.HealthAndSafety
    BenefitType.iqama -> Icons.Outlined.Badge
    BenefitType.visa -> Icons.Outlined.Verified
    BenefitType.other -> Icons.Outlined.CardGiftcard
}

fun documentIcon(type: DocumentType): ImageVector = when (type) {
    DocumentType.passport -> Icons.Outlined.Flight
    DocumentType.iqama -> Icons.Outlined.Badge
    DocumentType.medical -> Icons.Outlined.HealthAndSafety
    DocumentType.receipt -> Icons.Outlined.Receipt
    DocumentType.warranty -> Icons.Outlined.Verified
    DocumentType.manual -> Icons.AutoMirrored.Outlined.MenuBook
    DocumentType.drawing -> Icons.Outlined.Draw
    DocumentType.contract, DocumentType.registration, DocumentType.insurance, DocumentType.other -> Icons.Outlined.Description
}

/** Raise rows use a trending icon. */
val RaiseIcon: ImageVector get() = Icons.AutoMirrored.Outlined.TrendingUp
