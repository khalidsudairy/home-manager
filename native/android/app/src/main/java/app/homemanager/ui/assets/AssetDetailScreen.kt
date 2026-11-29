package app.homemanager.ui.assets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.logic.AssetLogic
import app.homemanager.logic.Dates
import app.homemanager.logic.ExpenseLogic
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.assetDateLabel
import app.homemanager.ui.format.assetStatusLabel
import app.homemanager.ui.format.assetTypeLabel
import app.homemanager.ui.format.docLabel
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.jobStatusLabel
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.navigation.AssetFormRoute
import app.homemanager.ui.navigation.JobDetailRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space

/** Asset page: key dates (warranty, istimara, insurance, Fahas), details, vehicle info, papers, service history. */
@Composable
fun AssetDetailScreen(assetId: String) {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val isAdmin = rememberIsAdmin()
    val asset = data.assets.firstOrNull { it.id == assetId }
    if (asset == null) {
        ListScreen(title = "", onBack = { nav.back() }) { item { EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.itemRemoved)) } }
        return
    }
    val cost = data.assetCosts.firstOrNull { it.assetId == asset.id }
    val docs = data.documents.filter { it.ownerType.name == "asset" && it.effectiveOwnerId == asset.id }
    val jobs = data.jobs.filter { it.assetId == asset.id }
    val expenses = data.expenses.filter { it.links?.assetId == asset.id && ExpenseLogic.counts(it) }

    val km = stringResource(R.string.kmValue, "%s")
    val v0 = asset.vehicle
    val vehicleLines = if (v0 == null) {
        emptyList()
    } else {
        listOfNotNull(
            v0.plate?.let { R.string.plate to it },
            v0.vin?.let { R.string.vin to it },
            AssetLogic.latestKm(asset)?.let { R.string.mileage to km.replace("%s", fmt.number(it)) },
            v0.insuranceCompany?.let { R.string.insuranceCompany to it },
            v0.driverStaffId?.let { id -> data.staff.firstOrNull { it.id == id }?.let { R.string.driver to it.name } },
            v0.lastOil?.let { R.string.lastOilChange to "${fmt.date(it.date)} · ${km.replace("%s", fmt.number(it.km))}" },
        )
    }

    ListScreen(
        title = asset.name,
        onBack = { nav.back() },
        actions = {
            if (isAdmin) IconButton(onClick = { nav.go(AssetFormRoute(asset.id)) }) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.editAsset)) }
        },
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = Space.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AssetTile(asset, size = 96.dp)
                Text(asset.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space.sm))
                Text(
                    listOf(stringResource(assetTypeLabel(asset.type)), propertyNameById(data.properties, asset.propertyId)).joinToString(" · "),
                    color = HomeTheme.colors.muted,
                )
                StatusBadge(stringResource(assetStatusLabel(asset.status)), statusTone(asset.status), modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (isAdmin) {
            item {
                StatStrip(
                    listOf(
                        Stat(stringResource(R.string.purchasePrice), cost?.purchasePrice?.let { fmt.money(it) } ?: "—"),
                        Stat(stringResource(R.string.linkedExpenses), fmt.money(expenses.sumOf { it.amount })),
                        Stat(stringResource(R.string.costOfOwnership), fmt.money((cost?.purchasePrice ?: 0.0) + expenses.sumOf { it.amount } + data.jobLogs.filter { l -> jobs.any { it.id == l.jobId } }.sumOf { it.cost ?: 0.0 })),
                    ),
                )
            }
        }

        val dates = AssetLogic.dates(asset, today)
        if (dates.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.keyDates)) }
            items(dates.size) { i ->
                val d = dates[i]
                ListRow(
                    title = stringResource(assetDateLabel(d.kind)),
                    subtitle = fmt.date(d.date),
                    leading = { IconTile(Icons.Outlined.Event, tone = toneForDays(d.days).let { if (it == Tone.success) Tone.neutral else it }) },
                    trailing = { StatusBadge(expiryText(d.days, d.date), toneForDays(d.days)) },
                    divider = i > 0,
                )
            }
        }

        val details = listOfNotNull(
            asset.brand?.let { R.string.brand to it },
            asset.model?.let { R.string.model to it },
            asset.serial?.let { R.string.serial to it },
            asset.location?.let { R.string.location to it },
            asset.specs?.let { R.string.specs to it },
            asset.purchaseDate?.let { R.string.purchaseDate to fmt.date(it) },
            asset.smart?.app?.let { R.string.smartApp to it },
            asset.smart?.hub?.let { R.string.smartHub to it },
            asset.wishlist?.expectedPrice?.let { R.string.expectedPrice to fmt.money(it) },
            asset.notes?.let { R.string.notes to it },
        )
        if (details.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.specs)) }
            items(details.size) { i -> DetailLine(stringResource(details[i].first), details[i].second, divider = i > 0) }
        }

        val vehicle = asset.vehicle
        if (vehicle != null) {
            item { SectionHeader(stringResource(R.string.vehicleSection)) }
            items(vehicleLines.size) { i -> DetailLine(stringResource(vehicleLines[i].first), vehicleLines[i].second, divider = i > 0) }
            val oilKm = vehicle.oilEveryKm
            val oilMonths = vehicle.oilEveryMonths
            if (oilKm != null && oilMonths != null) {
                item { Note(stringResource(R.string.oilEvery, fmt.number(oilKm), fmt.number(oilMonths)), Modifier.padding(top = Space.sm)) }
            }
        }

        val parts = asset.spareParts.orEmpty()
        if (parts.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.spareParts)) }
            items(parts.size) { i -> ListRow(title = parts[i].name, subtitle = parts[i].spec, leading = { IconTile(Icons.Outlined.Settings) }, divider = i > 0) }
        }

        if (isAdmin && docs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.documents)) }
            items(docs.size) { i ->
                val d = docs[i]
                val days = d.expiry?.let { Dates.daysBetween(today, it) }
                ListRow(
                    title = d.name,
                    subtitle = listOfNotNull(stringResource(docLabel(d.type)), d.pages?.let { stringResource(R.string.pagesCount, fmt.number(it)) } ?: d.fileName).joinToString(" · "),
                    leading = { IconTile(documentIcon(d.type)) },
                    trailing = if (days != null && days <= 90) ({ StatusBadge(expiryText(days, d.expiry ?: today), toneForDays(days)) }) else null,
                    divider = i > 0,
                )
            }
        }

        if (isAdmin && jobs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.maintenance)) }
            items(jobs.size) { i ->
                val j = jobs[i]
                ListRow(
                    title = j.title,
                    subtitle = listOfNotNull(stringResource(jobStatusLabel(j.status)), j.nextDue?.let { dueText(Dates.daysBetween(today, it)) }).joinToString(" · "),
                    leading = { IconTile(Icons.Outlined.Build) },
                    chevron = true,
                    divider = i > 0,
                    onClick = { nav.go(JobDetailRoute(j.id)) },
                )
            }
        }
    }
}

@Composable
fun DetailLine(label: String, value: String, divider: Boolean) {
    Column {
        if (divider) HorizontalDivider(color = HomeTheme.colors.line)
        Row(Modifier.fillMaxWidth().padding(vertical = Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Text(label, color = HomeTheme.colors.muted, modifier = Modifier.weight(0.4f))
            Text(value, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
        }
    }
}
