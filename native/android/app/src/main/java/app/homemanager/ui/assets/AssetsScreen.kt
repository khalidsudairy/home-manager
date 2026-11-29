package app.homemanager.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.ReportStatus
import app.homemanager.logic.AssetDateKind
import app.homemanager.logic.AssetMath
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.AssetCover
import app.homemanager.ui.components.EmptyState
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.ListScreen
import app.homemanager.ui.components.PropertyMenuButton
import app.homemanager.ui.components.SegmentTabs
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.assetIcon
import app.homemanager.ui.format.assetDateLabel
import app.homemanager.ui.format.assetStatusLabel
import app.homemanager.ui.format.assetTypeLabel
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.navigation.AssetDetailRoute
import app.homemanager.ui.navigation.AssetFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.MaintenanceRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space

fun statusTone(s: AssetStatus): Tone = when (s) {
    AssetStatus.working -> Tone.success
    AssetStatus.needsRepair -> Tone.warning
    AssetStatus.broken -> Tone.danger
    AssetStatus.sold, AssetStatus.disposed, AssetStatus.wishlist -> Tone.neutral
}

/** Oil is "due", papers "expire" (web assetDateText). */
@Composable
fun assetDateText(kind: AssetDateKind, days: Int, date: String): String =
    if (kind != AssetDateKind.oil || days > 90) expiryText(days, date) else dueText(days)

/** Small pill over a photo (web PhotoBadge). */
@Composable
fun BoxScope.PhotoBadge(label: String, tone: Tone = Tone.neutral) {
    val c = HomeTheme.colors
    val color = when (tone) {
        Tone.danger -> Color(0xFFC62F2F)
        Tone.warning -> Color(0xFF9A5800)
        Tone.success -> Color(0xFF1E7B45)
        else -> c.badgeInk
    }
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(CircleShape).background(c.badge).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

private sealed interface AssetFilter {
    data object All : AssetFilter
    data class Type(val type: AssetType) : AssetFilter
    data object Wishlist : AssetFilter
}

/** Assets tab (web (tabs)/assets.tsx): filter by type, cover photos in a two-column grid. */
@Composable
fun AssetsScreen() {
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val isAdmin = rememberIsAdmin()
    var filterKey by rememberSaveable { mutableStateOf("all") }
    val filter: AssetFilter = when (filterKey) {
        "all" -> AssetFilter.All
        "wishlist" -> AssetFilter.Wishlist
        else -> AssetType.entries.firstOrNull { it.name == filterKey }?.let { AssetFilter.Type(it) } ?: AssetFilter.All
    }
    val scoped = data.assets.filter { inProperty(it.propertyId, settings.activeProperty) }
    val owned = scoped.filter { it.status != AssetStatus.wishlist }
    val shown = when (filter) {
        AssetFilter.All -> owned
        AssetFilter.Wishlist -> scoped.filter { it.status == AssetStatus.wishlist }
        is AssetFilter.Type -> owned.filter { it.type == filter.type }
    }
    val types = AssetType.entries.filter { t -> owned.any { it.type == t } }
    val newReports = data.reports.filter { it.status == ReportStatus.new && inProperty(it.propertyId, settings.activeProperty) }

    ListScreen(
        title = stringResource(R.string.tabAssets),
        actions = {
            PropertyMenuButton()
            if (isAdmin) IconButton(onClick = { nav.go(AssetFormRoute()) }) { Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.addAsset)) }
        },
    ) {
        item {
            SegmentTabs(
                buildList {
                    add(Triple("all", stringResource(R.string.all), Icons.Outlined.GridView))
                    for (t in types) add(Triple(t.name, stringResource(assetTypeLabel(t)), assetIcon(t)))
                    if (scoped.any { it.status == AssetStatus.wishlist }) add(Triple("wishlist", stringResource(R.string.wishlist), Icons.Outlined.StarOutline))
                },
                filterKey,
                { filterKey = it },
            )
        }
        if (isAdmin && newReports.isNotEmpty()) {
            item {
                SoftCard(Modifier.padding(top = Space.lg), onClick = { nav.go(MaintenanceRoute("reports")) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Outlined.Warning, Tone.warning)
                        Column(Modifier.weight(1f)) {
                            Text(plural(R.plurals.reportsWaiting, newReports.size), style = MaterialTheme.typography.titleMedium)
                            Text(newReports.first().description, color = HomeTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = HomeTheme.colors.muted)
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.noAssets), action = if (isAdmin) {
                    { GradientButton(stringResource(R.string.addAsset), onClick = { nav.go(AssetFormRoute()) }, icon = Icons.Outlined.Add) }
                } else {
                    null
                })
            }
        }
        val rows = shown.chunked(2)
        items(rows.size, key = { "r-${rows[it].first().id}" }) { r ->
            Row(Modifier.fillMaxWidth().padding(top = Space.lg), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (a in rows[r]) AssetCard(a, today, Modifier.weight(1f).widthIn(max = 300.dp)) { nav.go(AssetDetailRoute(a.id)) }
                if (rows[r].size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AssetCard(a: Asset, today: String, modifier: Modifier, onClick: () -> Unit) {
    val next = AssetMath.assetDates(a, today).firstOrNull()
    val c = HomeTheme.colors
    val badge: Pair<String, Tone>? = when {
        a.status == AssetStatus.needsRepair || a.status == AssetStatus.broken -> stringResource(assetStatusLabel(a.status)) to Tone.danger
        next != null && next.days <= 60 -> stringResource(assetDateLabel(next.kind)) to toneForDays(next.days).let { if (it == Tone.success || it == Tone.accent) Tone.neutral else it }
        a.status == AssetStatus.wishlist -> stringResource(R.string.astatus_wishlist) to Tone.neutral
        else -> null
    }
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        AssetCover(a, Modifier.fillMaxWidth().height(130.dp)) {
            if (badge != null) PhotoBadge(badge.first, badge.second)
        }
        Column(Modifier.padding(top = Space.sm), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(a.brand, a.model).joinToString(" ").ifBlank { stringResource(assetTypeLabel(a.type)) },
                color = c.muted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (next != null && next.days <= 60 && a.status != AssetStatus.wishlist) {
                Text(
                    "${stringResource(assetDateLabel(next.kind))} · ${assetDateText(next.kind, next.days, next.date)}",
                    color = if (next.days <= 30) c.danger else c.warning,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (a.location != null) {
                Text(a.location, color = c.muted, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
