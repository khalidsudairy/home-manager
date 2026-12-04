package app.homemanager.ui.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.actions.ExpenseActions
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Ids
import app.homemanager.logic.NameMatch
import app.homemanager.logic.StockRules
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.CorrectedFrom
import app.homemanager.ui.components.DeleteButton
import app.homemanager.ui.components.EmptyState
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.FormSheet
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.ListScreen
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.PropertyMenuButton
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SegmentTabs
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.Stepper
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.StockCheckRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import kotlinx.coroutines.launch

private enum class ShopTab { list, stock }

/** "Stock checked 2 hours ago by Lakshmi" (or a stale warning), with whether it is stale. */
@Composable
fun stockCheckLine(propertyId: String?): Pair<String, Boolean> {
    val env = LocalAppEnv.current
    rememberStoreState()
    val check = env.houseActions.lastStockCheck(propertyId)
    return when (val age = StockRules.age(check)) {
        StockRules.Age.Never -> stringResource(R.string.neverChecked) to true
        StockRules.Age.JustNow -> stringResource(R.string.justNow, check?.byName.orEmpty()) to false
        is StockRules.Age.Hours -> stringResource(R.string.stockCheckedAgo, plural(R.plurals.hours, age.hours), check?.byName.orEmpty()) to false
        is StockRules.Age.Days ->
            if (age.stale) {
                stringResource(R.string.stockStale, plural(R.plurals.days, age.days)) to true
            } else {
                stringResource(R.string.stockCheckedAgo, plural(R.plurals.days, age.days), check?.byName.orEmpty()) to false
            }
    }
}

/**
 * Shopping list and stock (web (tabs)/shopping.tsx). Staff see it as a tab, for the properties
 * they work at; Admins open it from More and can ask for a stock check before going shopping.
 */
@Composable
fun ShoppingScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val isAdmin = rememberIsAdmin()
    val me = actingStaff()
    val myName = currentPersonName()
    val active = settings.activeProperty
    var segment by rememberSaveable { mutableStateOf(ShopTab.list) }
    var text by rememberSaveable { mutableStateOf("") }
    var qty by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<InventoryItem?>(null) }
    var adding by remember { mutableStateOf(false) }

    val myProperties = if (!isAdmin && me != null) me.propertyIds else data.properties.map { it.id }
    fun inScope(propertyId: String) = propertyId in myProperties && inProperty(propertyId, active)
    val list = data.shopping.filter { inScope(it.propertyId) }
    val open = list.filter { !it.done }
    val bought = list.filter { it.done }
    val stock = data.inventory.filter { inScope(it.propertyId) }.sortedWith(compareBy<InventoryItem> { it.quantity > it.lowAt }.thenBy { it.name.lowercase() })
    val low = stock.filter { it.quantity <= it.lowAt }
    val target = active.takeIf { it != AppSettings.ALL } ?: myProperties.firstOrNull() ?: data.properties.firstOrNull()?.id.orEmpty()
    val (lineText, stale) = stockCheckLine(if (active == AppSettings.ALL) null else active)
    val showProperty = active == AppSettings.ALL && data.properties.size > 1
    val checkTitle = stringResource(R.string.stockCheckTask)
    val noChecker = stringResource(R.string.noStockChecker)
    val requestedTemplate = stringResource(R.string.stockCheckRequested, "\u0000")
    val alreadyTemplate = stringResource(R.string.alreadyOnList, "\u0000")
    val matchedTemplate = stringResource(R.string.matchedExisting, "\u0000", "\u0001")

    fun addItem() {
        val typed = text.trim()
        if (typed.isEmpty() || target.isEmpty()) return
        val q = qty
        text = ""
        qty = ""
        scope.launch {
            val known = data.inventory.filter { it.propertyId == target }.map { it.name } + open.map { it.name }
            val fixed = env.autocorrect.correct(typed, known)
            val already = open.firstOrNull { it.propertyId == target && it.name.equals(fixed.text, ignoreCase = true) }
            if (already != null) {
                message = alreadyTemplate.replace("\u0000", already.name)
            } else {
                val inv = NameMatch.bestMatch(fixed.text, data.inventory.filter { it.propertyId == target }, { listOf(it.name) }, 0.85)?.item
                env.houseActions.addShopping(target, fixed.text, q, myName, inv?.id, fixed.original)
                message = fixed.original?.let { matchedTemplate.replace("\u0000", typed).replace("\u0001", fixed.text) }
            }
        }
    }

    ListScreen(
        title = stringResource(R.string.shoppingAndStock),
        onBack = if (isAdmin) nav::back else null,
        actions = { PropertyMenuButton() },
    ) {
        item {
            SegmentTabs(
                listOf(
                    Triple(ShopTab.list, stringResource(R.string.segShopping), Icons.Outlined.ShoppingCart),
                    Triple(ShopTab.stock, stringResource(R.string.segStock), Icons.Outlined.Inventory2),
                ),
                segment,
                { segment = it },
            )
        }
        item {
            Column(Modifier.padding(top = Space.lg), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SoftCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.AutoMirrored.Outlined.Assignment, if (stale) Tone.warning else Tone.success)
                        Text(lineText, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isAdmin) {
                            SecondaryButton(stringResource(R.string.imGoingShopping), onClick = {
                                val who = env.houseActions.requestStockCheck(target, checkTitle)
                                message = who?.let { requestedTemplate.replace("\u0000", it.name) } ?: noChecker
                            }, icon = Icons.Outlined.ShoppingCart, modifier = Modifier.weight(1f))
                        }
                        SecondaryButton(stringResource(R.string.countStock), onClick = { nav.go(StockCheckRoute(target)) }, icon = Icons.AutoMirrored.Outlined.Assignment, modifier = Modifier.weight(1f))
                    }
                }
                message?.let { Note(it) }
            }
        }
        if (segment == ShopTab.list) {
            item {
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.weight(1f)) { TextInput(stringResource(R.string.addItemPlaceholder), text, { text = it }) }
                        Box(Modifier.width(96.dp)) { TextInput(stringResource(R.string.quantityPlaceholder), qty, { qty = it }) }
                    }
                    GradientButton(stringResource(R.string.add), onClick = ::addItem, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth())
                    if (open.isEmpty()) Text(stringResource(R.string.listEmpty), color = HomeTheme.colors.muted)
                }
            }
            items(open.size, key = { "o-${open[it].id}" }) { i ->
                val item = open[i]
                ListRow(
                    title = item.quantity?.let { "${item.name} · $it" } ?: item.name,
                    subtitle = listOfNotNull(
                        stringResource(R.string.addedBy, if (item.addedByName == ExpenseActions.YOU) stringResource(R.string.you) else item.addedByName),
                        if (showProperty) propertyNameById(data.properties, item.propertyId) else null,
                    ).joinToString(" · "),
                    leading = { Checkbox(checked = false, onCheckedChange = { env.houseActions.setBought(item.id, true) }) },
                    below = { CorrectedFrom(item.nameOriginal) },
                    divider = i > 0,
                )
            }
            if (bought.isNotEmpty()) {
                items(bought.size, key = { "b-${bought[it].id}" }) { i ->
                    val item = bought[i]
                    ListRow(
                        title = item.name,
                        subtitle = stringResource(R.string.bought),
                        leading = { Checkbox(checked = true, onCheckedChange = { env.houseActions.setBought(item.id, false) }) },
                        divider = true,
                    )
                }
                item {
                    SecondaryButton(stringResource(R.string.clearBought), onClick = { bought.forEach { env.houseActions.deleteShopping(it.id) } }, icon = Icons.Outlined.Delete, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
            }
        } else {
            if (low.isNotEmpty()) {
                item {
                    SecondaryButton(stringResource(R.string.addLowToList), onClick = {
                        env.houseActions.addLowItemsToShopping(if (active == AppSettings.ALL) null else active, myName)
                    }, icon = Icons.Outlined.ShoppingCart, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
                }
            }
            if (stock.isEmpty()) item { EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.noInventory)) }
            items(stock.size, key = { "s-${stock[it].id}" }) { i ->
                val item = stock[i]
                ListRow(
                    title = item.name,
                    subtitle = listOfNotNull(item.unit, "${stringResource(R.string.lowAt)} ${fmt.number(item.lowAt)}", if (active == AppSettings.ALL) propertyNameById(data.properties, item.propertyId) else null).joinToString(" · "),
                    below = if (item.quantity <= item.lowAt) ({ StatusBadge(stringResource(R.string.lowStock), Tone.warning, modifier = Modifier.padding(top = 4.dp)) }) else null,
                    trailing = { Stepper(item.quantity) { v -> env.houseActions.setStockQuantity(item, v, myName) } },
                    divider = i > 0,
                    onClick = if (isAdmin) ({ editing = item }) else null,
                )
            }
            if (isAdmin) {
                item { GradientButton(stringResource(R.string.addStockItem), onClick = { adding = true }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) }
            }
        }
    }
    if (adding || editing != null) {
        InventorySheet(editing, target, myName) {
            adding = false
            editing = null
        }
    }
}

/** Add or edit a stock item (web inventory/new.tsx). Counts are whole numbers. */
@Composable
private fun InventorySheet(item: InventoryItem?, defaultProperty: String, me: String, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val properties = rememberStoreState().data.properties
    var name by remember { mutableStateOf(item?.name.orEmpty()) }
    var unit by remember { mutableStateOf(item?.unit.orEmpty()) }
    var quantity by remember { mutableStateOf(item?.quantity?.let { fmt.number(it) }.orEmpty()) }
    var lowAt by remember { mutableStateOf(item?.lowAt?.let { fmt.number(it) } ?: "1") }
    var propertyId by remember { mutableStateOf(item?.propertyId ?: defaultProperty) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)

    FormSheet(
        title = stringResource(if (item == null) R.string.addStockItem else R.string.editItem),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveItem), modifier = Modifier.fillMaxWidth(), onClick = {
                if (name.isBlank() || propertyId.isEmpty()) {
                    error = required
                } else {
                    val q = maxOf(0.0, Math.round(Amounts.parse(quantity) ?: 0.0).toDouble())
                    val l = maxOf(0.0, Math.round(Amounts.parse(lowAt) ?: 0.0).toDouble())
                    val base = item ?: InventoryItem(Ids.newId("inv"), propertyId)
                    env.houseActions.setStockQuantity(base.copy(name = name.trim(), unit = unit.trim().ifEmpty { null }, lowAt = l, propertyId = propertyId), q, me)
                    close()
                }
            })
        },
    ) { sheet ->
        TextInput(stringResource(R.string.itemName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Sentences)
        TextInput(stringResource(R.string.unit), unit, { unit = it }, hint = stringResource(R.string.optional))
        TextInput(stringResource(R.string.quantity), quantity, { quantity = it }, keyboardType = KeyboardType.Number)
        TextInput(stringResource(R.string.lowAt), lowAt, { lowAt = it }, keyboardType = KeyboardType.Number)
        if (properties.size > 1) ChoiceChips(stringResource(R.string.property), properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
        if (item != null) {
            DeleteButton(onDelete = {
                env.houseActions.deleteInventory(item.id)
                sheet.close()
            })
        }
    }
}

/**
 * Quick stock count at one property (web inventory/count.tsx). Finishing records a stock check,
 * puts low items on the list and, when opened from a stock-check task, ticks that task.
 */
@Composable
fun StockCheckScreen(propertyId: String, taskId: String? = null) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val me = currentPersonName()
    val staffId = actingStaff()?.id
    val items = data.inventory.filter { it.propertyId == propertyId }.sortedBy { it.name.lowercase() }
    val counts = remember(propertyId) { mutableStateMapOf<String, Double>().apply { items.forEach { put(it.id, it.quantity) } } }

    FormScreen(
        title = stringResource(R.string.countTitle),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.finishCount), icon = Icons.Outlined.Check, onClick = {
                env.houseActions.finishStockCheck(propertyId, counts.toMap(), me, staffId, taskId)
                nav.back()
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        Text(stringResource(R.string.countHint), color = HomeTheme.colors.muted)
        if (items.isEmpty()) EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.noInventory))
        Column {
            items.forEachIndexed { i, item ->
                val value = counts[item.id] ?: item.quantity
                ListRow(
                    title = item.name,
                    subtitle = listOfNotNull(item.unit, "${stringResource(R.string.lowAt)} ${fmt.number(item.lowAt)}").joinToString(" · "),
                    below = if (value <= item.lowAt) ({ StatusBadge(stringResource(R.string.lowStock), Tone.warning, modifier = Modifier.padding(top = 4.dp)) }) else null,
                    trailing = { Stepper(value) { counts[item.id] = it } },
                    divider = i > 0,
                )
            }
        }
    }
}
