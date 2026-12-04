package app.homemanager.ui.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.actions.ExpenseActions
import app.homemanager.data.model.Category
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.Store
import app.homemanager.ui.components.AmountColumn
import app.homemanager.ui.components.ColorTile
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.hexColor
import app.homemanager.ui.components.namedIcon
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.expenseStatusLabel
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.theme.HomeTheme

/** Store tile: the store's color with its icon, or a neutral tile for the category. */
@Composable
fun StoreTile(store: Store?, category: Category?, size: Dp = 46.dp) {
    val color = hexColor(store?.color)
    if (store == null || color == null) IconTile(namedIcon(category?.icon), size = size) else ColorTile(namedIcon(store.icon), color, size)
}

/** "You" (what the web stores for an Admin) shown in the current language. */
@Composable
fun paidByLabel(name: String): String = if (name == ExpenseActions.YOU) stringResource(R.string.you) else name

/** One expense in a list (web ExpenseRow): store or category, date · category · who paid, amount and status. */
@Composable
fun ExpenseRow(e: Expense, stores: List<Store>, categories: List<Category>, divider: Boolean, onClick: () -> Unit) {
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val store = stores.firstOrNull { it.id == e.storeId }
    val category = categories.firstOrNull { it.id == e.categoryId }
    ListRow(
        title = store?.name ?: e.note?.takeIf { it.isNotBlank() } ?: categoryName(category, lang),
        subtitle = listOfNotNull(fmt.dayMonth(e.date), categoryName(category, lang), if (e.paidByName == ExpenseActions.YOU) null else e.paidByName).joinToString(" · "),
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
