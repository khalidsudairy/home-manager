package app.homemanager.ui.shopping

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.Property
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Ids
import app.homemanager.logic.InventoryLogic
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.agoText
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.StockCheckRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space

private enum class ShopTab { list, stock }

/** Properties this login may use (staff: only where they work). */
@Composable
private fun allowedProperties(): List<Property> {
    val settings = rememberSettings()
    val all = rememberStoreState().data.properties
    val mine = settings.session?.propertyIds.orEmpty()
    return if (settings.session?.isAdmin == false && mine.isNotEmpty()) all.filter { it.id in mine } else all
}

/** "Stock checked 2 hours ago by Lakshmi" for one property (or the latest anywhere). */
@Composable
fun StockCheckLine(propertyId: String?) {
    val env = LocalAppEnv.current
    rememberStoreState()
    val last = env.houseActions.lastStockCheck(propertyId)
    val text = when {
        last == null -> stringResource(R.string.neverChecked)
        else -> agoText(last.at)?.let { stringResource(R.string.stockCheckedAgo, it, last.byName) } ?: stringResource(R.string.justNow, last.byName)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Icon(Icons.Outlined.Inventory, contentDescription = null, tint = HomeTheme.colors.muted)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = HomeTheme.colors.muted)
    }
}

@Composable
fun ShoppingScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val properties = allowedProperties()
    val me = currentPersonName()
    var tab by rememberSaveable { mutableStateOf(ShopTab.list) }
    var editing by remember { mutableStateOf<InventoryItem?>(null) }
    var adding by remember { mutableStateOf(false) }
    var addedNote by remember { mutableStateOf<String?>(null) }
    val active = settings.activeProperty.takeIf { id -> properties.any { it.id == id } } ?: AppSettings.ALL
    val shown = { propertyId: String -> inProperty(propertyId, active) && properties.any { it.id == propertyId } }
    val targetProperty = if (active != AppSettings.ALL) active else properties.firstOrNull()?.id.orEmpty()

    ListScreen(
        title = stringResource(R.string.shoppingAndStock),
        onBack = if (settings.session?.isAdmin == false) null else ({ nav.back() }),
        actions = { PropertyMenuButton() },
        floatingActionButton = {
            if (tab == ShopTab.stock) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.addStockItem)) },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    onClick = { adding = true },
                )
            }
        },
    ) {
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = Space.sm)) {
                SegmentedButton(selected = tab == ShopTab.list, onClick = { tab = ShopTab.list }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text(stringResource(R.string.segShopping))
                }
                SegmentedButton(selected = tab == ShopTab.stock, onClick = { tab = ShopTab.stock }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text(stringResource(R.string.segStock))
                }
            }
        }
        item { StockCheckLine(if (active == AppSettings.ALL) null else active) }

        if (tab == ShopTab.list) {
            item { AddShoppingRow(targetProperty, me) }
            val open = data.shopping.filter { !it.done && shown(it.propertyId) }
            val bought = data.shopping.filter { it.done && shown(it.propertyId) }
            if (open.isEmpty()) item { Text(stringResource(R.string.listEmpty), color = HomeTheme.colors.muted, modifier = Modifier.padding(vertical = Space.lg)) }
            items(open.size, key = { open[it].id }) { i ->
                val s = open[i]
                ListRow(
                    title = listOfNotNull(s.name, s.quantity?.let { "× $it" }).joinToString(" "),
                    subtitle = listOfNotNull(
                        stringResource(R.string.addedBy, s.addedByName),
                        if (active == AppSettings.ALL && properties.size > 1) propertyNameById(properties, s.propertyId) else null,
                    ).joinToString(" · "),
                    leading = { Checkbox(checked = false, onCheckedChange = { env.houseActions.toggleShopping(s.id) }) },
                    divider = i > 0,
                    onClick = { env.houseActions.toggleShopping(s.id) },
                )
            }
            if (bought.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.bought), action = stringResource(R.string.clearBought), onAction = { bought.forEach { env.houseActions.deleteShopping(it.id) } }) }
                items(bought.size, key = { bought[it].id }) { i ->
                    val s = bought[i]
                    ListRow(
                        title = s.name,
                        leading = { Checkbox(checked = true, onCheckedChange = { env.houseActions.toggleShopping(s.id) }) },
                        divider = i > 0,
                        onClick = { env.houseActions.toggleShopping(s.id) },
                        modifier = Modifier,
                        below = null,
                        trailing = null,
                        subtitle = null,
                        chevron = false,
                    )
                }
            }
        } else {
            val items = data.inventory.filter { shown(it.propertyId) }.sortedWith(compareBy<InventoryItem> { !InventoryLogic.isLow(it) }.thenBy { it.name.lowercase() })
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(vertical = Space.sm)) {
                    SecondaryButton(stringResource(R.string.addLowToList), onClick = {
                        val n = env.houseActions.addLowItemsToShopping(if (active == AppSettings.ALL) null else active, me)
                        addedNote = n.toString()
                    }, icon = Icons.Outlined.AddShoppingCart, modifier = Modifier.weight(1f))
                    if (targetProperty.isNotEmpty()) {
                        GradientButton(stringResource(R.string.countStock), onClick = { nav.go(StockCheckRoute(targetProperty)) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            addedNote?.toIntOrNull()?.let { n -> item { Note(plural(R.plurals.addedToList, n)) } }
            if (items.isEmpty()) item { EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.noInventory)) }
            items(items.size, key = { items[it].id }) { i ->
                val item = items[i]
                val low = InventoryLogic.isLow(item)
                ListRow(
                    title = item.name,
                    subtitle = listOfNotNull(
                        "${fmt.number(item.quantity)} ${item.unit.orEmpty()}".trim(),
                        "${stringResource(R.string.lowAt)} ${fmt.number(item.lowAt)}",
                        if (active == AppSettings.ALL && properties.size > 1) propertyNameById(properties, item.propertyId) else null,
                    ).joinToString(" · "),
                    leading = { IconTile(Icons.Outlined.Inventory2, tone = if (low) Tone.warning else Tone.neutral) },
                    below = if (low) ({ StatusBadge(stringResource(R.string.lowStock), Tone.warning, modifier = Modifier.padding(top = 4.dp)) }) else null,
                    trailing = { Stepper(item.quantity, onMinus = { env.houseActions.changeQuantity(item.id, -1.0, me) }, onPlus = { env.houseActions.changeQuantity(item.id, 1.0, me) }) },
                    divider = i > 0,
                    onClick = { editing = item },
                )
            }
        }
    }
    if (adding || editing != null) {
        InventorySheet(editing, targetProperty, me, onDismiss = {
            adding = false
            editing = null
        })
    }
}

@Composable
private fun AddShoppingRow(propertyId: String, me: String) {
    val env = LocalAppEnv.current
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(vertical = Space.sm)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text(stringResource(R.string.addItemPlaceholder)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = qty,
            onValueChange = { qty = it },
            placeholder = { Text(stringResource(R.string.quantityPlaceholder)) },
            singleLine = true,
            modifier = Modifier.width(80.dp),
        )
        FilledIconButton(onClick = {
            if (name.isNotBlank() && propertyId.isNotEmpty()) {
                env.houseActions.addShopping(propertyId, name, qty, me)
                name = ""
                qty = ""
            }
        }) { Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.add)) }
    }
}

@Composable
fun Stepper(value: Double, onMinus: () -> Unit, onPlus: () -> Unit) {
    val fmt = LocalFmt.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedIconButton(onClick = onMinus) { Icon(Icons.Outlined.Remove, contentDescription = "−") }
        Text(fmt.number(value), style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(min = 32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        OutlinedIconButton(onClick = onPlus) { Icon(Icons.Outlined.Add, contentDescription = "+") }
    }
}

@Composable
private fun InventorySheet(item: InventoryItem?, defaultProperty: String, me: String, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val properties = allowedProperties()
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
                    val base = item ?: InventoryItem(Ids.newId("inv"), propertyId)
                    env.houseActions.saveInventory(
                        base.copy(
                            name = name.trim(),
                            unit = unit.trim().ifEmpty { null },
                            quantity = Amounts.parse(quantity) ?: 0.0,
                            lowAt = Amounts.parse(lowAt) ?: 0.0,
                            propertyId = propertyId,
                        ),
                        me,
                    )
                    close()
                }
            })
        },
    ) {
        TextInput(stringResource(R.string.itemName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Sentences)
        if (properties.size > 1) ChoiceChips(stringResource(R.string.property), properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
        TextInput(stringResource(R.string.quantity), quantity, { quantity = it }, keyboardType = KeyboardType.Decimal)
        TextInput(stringResource(R.string.unit), unit, { unit = it }, hint = stringResource(R.string.optional))
        TextInput(stringResource(R.string.lowAt), lowAt, { lowAt = it }, keyboardType = KeyboardType.Decimal)
    }
}

/** Quick stock count at one property: −/+ per item, then Finish (records a stock check). */
@Composable
fun StockCheckScreen(propertyId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val me = currentPersonName()
    val items = data.inventory.filter { it.propertyId == propertyId }.sortedBy { it.name.lowercase() }
    val counts = remember(propertyId) { mutableStateMapOf<String, Double>().apply { items.forEach { put(it.id, it.quantity) } } }

    ListScreen(
        title = "${stringResource(R.string.countTitle)} · ${propertyNameById(data.properties, propertyId)}",
        onBack = { nav.back() },
        bottomBar = {
            BottomActionBar {
                Spacer(Modifier.weight(1f))
                GradientButton(stringResource(R.string.finishCount), icon = Icons.Outlined.Check, onClick = {
                    env.houseActions.finishStockCheck(propertyId, counts.toMap(), me, settings.session?.staffId)
                    nav.back()
                })
            }
        },
    ) {
        item { Note(stringResource(R.string.countHint), Modifier.padding(vertical = Space.sm)) }
        if (items.isEmpty()) item { EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.noInventory)) }
        items(items.size, key = { items[it].id }) { i ->
            val item = items[i]
            val value = counts[item.id] ?: item.quantity
            ListRow(
                title = item.name,
                subtitle = "${stringResource(R.string.lowAt)} ${LocalFmt.current.number(item.lowAt)} ${item.unit.orEmpty()}".trim(),
                leading = { IconTile(Icons.Outlined.Inventory2, tone = if (value <= item.lowAt) Tone.warning else Tone.neutral) },
                trailing = {
                    Stepper(value, onMinus = { counts[item.id] = maxOf(0.0, value - 1) }, onPlus = { counts[item.id] = value + 1 })
                },
                divider = i > 0,
            )
        }
    }
}
