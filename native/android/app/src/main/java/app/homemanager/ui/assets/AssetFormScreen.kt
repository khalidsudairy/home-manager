package app.homemanager.ui.assets

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.homemanager.R
import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.SmartInfo
import app.homemanager.data.model.VehicleInfo
import app.homemanager.data.model.WishlistInfo
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Ids
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.assetStatusLabel
import app.homemanager.ui.format.assetTypeLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.Space

/** Add or edit an asset. Vehicle fields show for vehicles; the price is saved apart in `asset_costs`. */
@Composable
fun AssetFormScreen(assetId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val existing = data.assets.firstOrNull { it.id == assetId }
    val cost = data.assetCosts.firstOrNull { it.assetId == assetId }
    fun num(v: Double?) = v?.let { fmt.number(it).replace(",", "") }.orEmpty()

    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(existing?.type ?: AssetType.appliance) }
    val defaultProperty = settings.activeProperty.takeIf { it != AppSettings.ALL } ?: data.properties.firstOrNull()?.id.orEmpty()
    var propertyId by rememberSaveable { mutableStateOf(existing?.propertyId ?: defaultProperty) }
    var status by rememberSaveable { mutableStateOf(existing?.status ?: AssetStatus.working) }
    var location by rememberSaveable { mutableStateOf(existing?.location.orEmpty()) }
    var brand by rememberSaveable { mutableStateOf(existing?.brand.orEmpty()) }
    var model by rememberSaveable { mutableStateOf(existing?.model.orEmpty()) }
    var serial by rememberSaveable { mutableStateOf(existing?.serial.orEmpty()) }
    var purchaseDate by rememberSaveable { mutableStateOf(existing?.purchaseDate) }
    var price by rememberSaveable { mutableStateOf(num(cost?.purchasePrice)) }
    var warrantyEnd by rememberSaveable { mutableStateOf(existing?.warrantyEnd) }
    var specs by rememberSaveable { mutableStateOf(existing?.specs.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    val v = existing?.vehicle
    var plate by rememberSaveable { mutableStateOf(v?.plate.orEmpty()) }
    var vin by rememberSaveable { mutableStateOf(v?.vin.orEmpty()) }
    var istimara by rememberSaveable { mutableStateOf(v?.istimaraExpiry) }
    var insuranceCompany by rememberSaveable { mutableStateOf(v?.insuranceCompany.orEmpty()) }
    var insuranceExpiry by rememberSaveable { mutableStateOf(v?.insuranceExpiry) }
    var fahas by rememberSaveable { mutableStateOf(v?.fahasExpiry) }
    var oilKm by rememberSaveable { mutableStateOf(num(v?.oilEveryKm)) }
    var oilMonths by rememberSaveable { mutableStateOf(v?.oilEveryMonths?.toString().orEmpty()) }
    var driver by rememberSaveable { mutableStateOf(v?.driverStaffId.orEmpty()) }
    var lifeYears by rememberSaveable { mutableStateOf(num(existing?.lifeYears)) }
    var smartApp by rememberSaveable { mutableStateOf(existing?.smart?.app.orEmpty()) }
    var smartHub by rememberSaveable { mutableStateOf(existing?.smart?.hub.orEmpty()) }
    var expected by rememberSaveable { mutableStateOf(num(existing?.wishlist?.expectedPrice)) }
    var link by rememberSaveable { mutableStateOf(existing?.wishlist?.link.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)

    fun opt(s: String) = s.trim().ifEmpty { null }

    fun save() {
        if (name.isBlank()) {
            error = required
            return
        }
        val base = existing ?: Asset(id = Ids.newId("asset"), hue = data.assets.size % 8)
        val vehicle = if (type == AssetType.vehicle) {
            (base.vehicle ?: VehicleInfo()).copy(
                plate = opt(plate),
                vin = opt(vin),
                istimaraExpiry = istimara,
                insuranceCompany = opt(insuranceCompany),
                insuranceExpiry = insuranceExpiry,
                fahasExpiry = fahas,
                oilEveryKm = Amounts.parsePositive(oilKm),
                oilEveryMonths = oilMonths.trim().toIntOrNull(),
                driverStaffId = driver.ifEmpty { null },
            )
        } else {
            base.vehicle
        }
        val asset = base.copy(
            name = name.trim(),
            type = type,
            propertyId = propertyId,
            status = status,
            location = opt(location),
            brand = opt(brand),
            model = opt(model),
            serial = opt(serial),
            purchaseDate = purchaseDate,
            warrantyEnd = warrantyEnd,
            specs = opt(specs),
            notes = opt(notes),
            vehicle = vehicle,
            lifeYears = Amounts.parsePositive(lifeYears),
            smart = if (type == AssetType.smartDevice) SmartInfo(opt(smartApp), opt(smartHub)) else null,
            wishlist = if (status == AssetStatus.wishlist) WishlistInfo(opt(link), Amounts.parsePositive(expected)) else null,
        )
        env.houseActions.saveAsset(asset, Amounts.parsePositive(price))
        nav.back()
    }

    ListScreen(
        title = stringResource(if (existing == null) R.string.addAsset else R.string.editAsset),
        onBack = { nav.back() },
        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.padding(top = Space.sm)) {
                TextInput(stringResource(R.string.assetName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Words)
                ChoiceChips(stringResource(R.string.assetType), AssetType.entries.map { Choice(it, stringResource(assetTypeLabel(it))) }, type) { type = it }
                if (data.properties.size > 1) {
                    ChoiceChips(stringResource(R.string.property), data.properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
                }
                ChoiceChips(stringResource(R.string.status), AssetStatus.entries.map { Choice(it, stringResource(assetStatusLabel(it))) }, status) { status = it }
                if (status == AssetStatus.wishlist) {
                    AmountInput(stringResource(R.string.expectedPrice), expected, { expected = it }, hint = stringResource(R.string.optional))
                    TextInput(stringResource(R.string.productLink), link, { link = it }, hint = stringResource(R.string.optional), keyboardType = KeyboardType.Uri, capitalization = KeyboardCapitalization.None)
                }
                TextInput(stringResource(R.string.location), location, { location = it })
                TextInput(stringResource(R.string.brand), brand, { brand = it }, capitalization = KeyboardCapitalization.Words)
                TextInput(stringResource(R.string.model), model, { model = it })
                TextInput(stringResource(R.string.serial), serial, { serial = it }, capitalization = KeyboardCapitalization.Characters)
                DateInput(stringResource(R.string.purchaseDate), purchaseDate, { purchaseDate = it }, optional = true)
                AmountInput(stringResource(R.string.purchasePrice), price, { price = it }, hint = stringResource(R.string.optional))
                TextInput(stringResource(R.string.lifeYears), lifeYears, { lifeYears = it }, hint = stringResource(R.string.optional), keyboardType = KeyboardType.Number)
                DateInput(stringResource(R.string.warrantyEnd), warrantyEnd, { warrantyEnd = it }, optional = true)
                TextInput(stringResource(R.string.specs), specs, { specs = it })
                if (type == AssetType.vehicle) {
                    SectionHeader(stringResource(R.string.vehicleSection))
                    TextInput(stringResource(R.string.plate), plate, { plate = it }, capitalization = KeyboardCapitalization.Characters)
                    TextInput(stringResource(R.string.vin), vin, { vin = it }, capitalization = KeyboardCapitalization.Characters)
                    DateInput(stringResource(R.string.istimaraExpiry), istimara, { istimara = it }, optional = true)
                    TextInput(stringResource(R.string.insuranceCompany), insuranceCompany, { insuranceCompany = it }, capitalization = KeyboardCapitalization.Words)
                    DateInput(stringResource(R.string.insuranceExpiry), insuranceExpiry, { insuranceExpiry = it }, optional = true)
                    DateInput(stringResource(R.string.fahasExpiry), fahas, { fahas = it }, optional = true)
                    TextInput(stringResource(R.string.oilEveryKm), oilKm, { oilKm = it }, keyboardType = KeyboardType.Number)
                    TextInput(stringResource(R.string.oilEveryMonths), oilMonths, { oilMonths = it }, keyboardType = KeyboardType.Number)
                    val drivers = data.staff.filter { it.status == StaffStatus.active }
                    SelectField(
                        stringResource(R.string.driver),
                        listOf(Choice("", stringResource(R.string.none))) + drivers.map { Choice(it.id, it.name) },
                        driver,
                        { driver = it },
                    )
                }
                if (type == AssetType.smartDevice) {
                    TextInput(stringResource(R.string.smartApp), smartApp, { smartApp = it }, hint = stringResource(R.string.optional))
                    TextInput(stringResource(R.string.smartHub), smartHub, { smartHub = it }, hint = stringResource(R.string.optional))
                }
                TextInput(stringResource(R.string.notes), notes, { notes = it }, singleLine = false)
                GradientButton(stringResource(R.string.saveAsset), onClick = ::save, modifier = Modifier.fillMaxWidth().padding(top = Space.sm))
            }
        }
    }
}
