package app.homemanager.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.AssetType
import app.homemanager.logic.AssetLogic
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.*
import app.homemanager.ui.format.assetDateLabel
import app.homemanager.ui.format.assetStatusLabel
import app.homemanager.ui.format.assetTypeLabel
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.navigation.AssetDetailRoute
import app.homemanager.ui.navigation.AssetFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Tokens

/** Photo-style tile: the asset's gradient with its type icon (no photos yet). */
@Composable
fun AssetTile(asset: Asset, size: Dp = 52.dp) {
    val (top, bottom) = Tokens.gradient(asset.hue)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(Radius.tile)).background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(assetIcon(asset.type), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
    }
}

fun statusTone(s: AssetStatus): Tone = when (s) {
    AssetStatus.working -> Tone.success
    AssetStatus.needsRepair -> Tone.warning
    AssetStatus.broken -> Tone.danger
    AssetStatus.sold, AssetStatus.disposed, AssetStatus.wishlist -> Tone.neutral
}

/** Assets grouped by type; the wishlist comes last. */
@Composable
fun AssetsScreen() {
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val isAdmin = rememberIsAdmin()
    val visible = data.assets.filter { inProperty(it.propertyId, settings.activeProperty) }
    val owned = visible.filter { it.status != AssetStatus.wishlist }
    val wishlist = visible.filter { it.status == AssetStatus.wishlist }

    ListScreen(
        title = stringResource(R.string.tabAssets),
        actions = { PropertyMenuButton() },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.addAsset)) },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    onClick = { nav.go(AssetFormRoute()) },
                )
            }
        },
    ) {
        if (visible.isEmpty()) item { EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.noAssets), stringResource(R.string.assetsBody)) }
        for (type in AssetType.entries) {
            val group = owned.filter { it.type == type }.sortedBy { it.name.lowercase() }
            if (group.isEmpty()) continue
            item(key = "t-$type") { SectionHeader(stringResource(assetTypeLabel(type))) }
            items(group.size, key = { group[it].id }) { i -> AssetRow(group[i], today, i > 0) { nav.go(AssetDetailRoute(group[i].id)) } }
        }
        if (wishlist.isNotEmpty()) {
            item(key = "wish") { SectionHeader(stringResource(R.string.wishlist)) }
            items(wishlist.size, key = { wishlist[it].id }) { i -> AssetRow(wishlist[i], today, i > 0) { nav.go(AssetDetailRoute(wishlist[i].id)) } }
        }
    }
}

@Composable
private fun AssetRow(asset: Asset, today: String, divider: Boolean, onClick: () -> Unit) {
    val data = rememberStoreState().data
    val next = AssetLogic.nextAttention(asset, today)
    ListRow(
        title = asset.name,
        subtitle = listOfNotNull(
            listOfNotNull(asset.brand, asset.model).joinToString(" ").ifBlank { null },
            asset.location,
            propertyNameById(data.properties, asset.propertyId),
        ).joinToString(" · "),
        leading = { AssetTile(asset) },
        below = {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (asset.status != AssetStatus.working && asset.status != AssetStatus.wishlist) {
                    StatusBadge(stringResource(assetStatusLabel(asset.status)), statusTone(asset.status))
                }
                if (next != null) {
                    StatusBadge("${stringResource(assetDateLabel(next.kind))} · ${expiryText(next.days, next.date)}", toneForDays(next.days))
                }
            }
        },
        divider = divider,
        onClick = onClick,
    )
}
