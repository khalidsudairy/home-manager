package app.homemanager.ui.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.Category
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.Store
import app.homemanager.logic.ExpenseLogic
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.expenseMethodLabel
import app.homemanager.ui.format.expenseStatusLabel
import app.homemanager.ui.navigation.ExpenseFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.StoresRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space

/** Parses "#RRGGBB" (store tile colors) without Android APIs. */
fun hexColor(hex: String?): Color? {
    val h = hex?.removePrefix("#") ?: return null
    if (h.length != 6) return null
    val v = h.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or v)
}

/** Store tile: the store's color with its icon, or a neutral tile for the category. */
@Composable
fun StoreTile(store: Store?, category: Category?) {
    val color = hexColor(store?.color)
    if (color == null) {
        IconTile(namedIcon(category?.icon))
    } else {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(Radius.tile)).background(color), contentAlignment = Alignment.Center) {
            Icon(namedIcon(store?.icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

/** Expenses by month (newest first), each with category totals, then the expenses themselves. */
@Composable
fun ExpensesScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val visible = data.expenses.filter { inProperty(it.propertyId, settings.activeProperty) }
    val months = ExpenseLogic.groupByMonth(visible)
    val pending = visible.count { it.status == ExpenseStatus.pending }

    ListScreen(
        title = stringResource(R.string.tabExpenses),
        actions = {
            PropertyMenuButton()
            IconButton(onClick = { nav.go(StoresRoute) }) { Icon(Icons.Outlined.Store, contentDescription = stringResource(R.string.segStores)) }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.addExpense)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { nav.go(ExpenseFormRoute()) },
            )
        },
    ) {
        if (pending > 0) item { Note(app.homemanager.ui.format.plural(R.plurals.pendingApprovals, pending), Modifier.padding(bottom = Space.sm)) }
        if (months.isEmpty()) {
            item { EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.noExpenses), stringResource(R.string.expensesBody)) }
        }
        for (month in months) {
            item(key = "h-${month.month}") {
                Row(Modifier.fillMaxWidth().padding(top = Space.xxl, bottom = Space.sm), verticalAlignment = Alignment.Bottom) {
                    Text(fmt.month(month.month), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(fmt.money(month.total), style = MaterialTheme.typography.titleLarge)
                }
            }
            item(key = "c-${month.month}") { CategoryTotals(month.byCategory, month.total, data.categories) }
            items(month.items.size, key = { "e-${month.items[it].id}" }) { i ->
                ExpenseRow(month.items[i], data.stores, data.categories, divider = i > 0) { nav.go(ExpenseFormRoute(month.items[i].id)) }
            }
        }
        item { Text(stringResource(R.string.approvedOnly), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted, modifier = Modifier.padding(top = Space.lg)) }
    }
}

@Composable
private fun CategoryTotals(byCategory: List<Pair<String, Double>>, total: Double, categories: List<Category>) {
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    OutlineCard(Modifier.padding(bottom = Space.sm)) {
        Text(stringResource(R.string.byCategory), style = MaterialTheme.typography.titleSmall)
        for ((categoryId, amount) in byCategory.take(5)) {
            val cat = categories.firstOrNull { it.id == categoryId }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row {
                    Text(categoryName(cat, lang), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(fmt.money(amount), style = MaterialTheme.typography.bodyMedium)
                }
                ProgressLine(if (total > 0) (amount / total).toFloat() else 0f)
            }
        }
    }
}

@Composable
fun ExpenseRow(e: Expense, stores: List<Store>, categories: List<Category>, divider: Boolean, onClick: () -> Unit) {
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val store = stores.firstOrNull { it.id == e.storeId }
    val category = categories.firstOrNull { it.id == e.categoryId }
    ListRow(
        title = store?.name ?: e.note?.takeIf { it.isNotBlank() } ?: categoryName(category, lang),
        subtitle = listOf(categoryName(category, lang), fmt.dayMonth(e.date), stringResource(expenseMethodLabel(e.method))).joinToString(" · "),
        leading = { StoreTile(store, category) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AmountColumn(fmt.money(e.amount), color = if (e.status == ExpenseStatus.approved) Color.Unspecified else HomeTheme.colors.muted)
                if (e.status != ExpenseStatus.approved) {
                    StatusBadge(stringResource(expenseStatusLabel(e.status)), if (e.status == ExpenseStatus.pending) Tone.warning else Tone.danger)
                }
            }
        },
        divider = divider,
        onClick = onClick,
    )
}
