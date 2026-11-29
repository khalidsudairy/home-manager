package app.homemanager.ui.expenses

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.homemanager.R
import app.homemanager.data.model.Store
import app.homemanager.data.actions.HouseActions
import app.homemanager.logic.ExpenseLogic
import app.homemanager.logic.Ids
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState

/** Stores with their default category and spending; add or edit a store. */
@Composable
fun StoresScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    var editing by remember { mutableStateOf<Store?>(null) }
    var adding by remember { mutableStateOf(false) }

    ListScreen(
        title = stringResource(R.string.segStores),
        onBack = { nav.back() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.newStore)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { adding = true },
            )
        },
    ) {
        val stores = data.stores.sortedBy { it.name.lowercase() }
        items(stores.size, key = { stores[it].id }) { i ->
            val s = stores[i]
            val spent = data.expenses.filter { it.storeId == s.id && ExpenseLogic.counts(it) }
            val category = data.categories.firstOrNull { it.id == s.defaultCategoryId }
            ListRow(
                title = s.name,
                subtitle = listOfNotNull(
                    category?.let { categoryName(it, lang) },
                    stringResource(R.string.storeStats, fmt.money(spent.sumOf { it.amount }), fmt.number(spent.size)),
                ).joinToString(" · "),
                leading = { StoreTile(s, category) },
                divider = i > 0,
                onClick = { editing = s },
            )
        }
    }
    if (adding || editing != null) {
        StoreSheet(editing, onDismiss = {
            adding = false
            editing = null
        })
    }
}

@Composable
private fun StoreSheet(store: Store?, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    var name by remember { mutableStateOf(store?.name.orEmpty()) }
    var categoryId by remember { mutableStateOf(store?.defaultCategoryId ?: data.categories.firstOrNull()?.id.orEmpty()) }
    var vatNumber by remember { mutableStateOf(store?.vatNumber.orEmpty()) }
    var aliases by remember { mutableStateOf(store?.aliases.orEmpty().joinToString(", ")) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)

    FormSheet(
        title = store?.name ?: stringResource(R.string.newStore),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveStore), modifier = Modifier.fillMaxWidth(), onClick = {
                if (name.isBlank()) {
                    error = required
                } else {
                    val base = store ?: Store(
                        Ids.newId("store"),
                        icon = "store",
                        color = HouseActions.STORE_COLORS[data.stores.size % HouseActions.STORE_COLORS.size],
                    )
                    env.houseActions.saveStore(
                        base.copy(
                            name = name.trim(),
                            defaultCategoryId = categoryId.ifEmpty { null },
                            vatNumber = vatNumber.trim().ifEmpty { null },
                            aliases = aliases.split(',', '،').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { null },
                        ),
                    )
                    close()
                }
            })
        },
    ) {
        TextInput(stringResource(R.string.storeName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Words)
        SelectField(stringResource(R.string.defaultCategory), data.categories.map { Choice(it.id, categoryName(it, lang)) }, categoryId, { categoryId = it })
        TextInput(stringResource(R.string.vatNumber), vatNumber, { vatNumber = it }, keyboardType = KeyboardType.Number, hint = stringResource(R.string.optional))
        TextInput(stringResource(R.string.otherNames), aliases, { aliases = it }, hint = stringResource(R.string.otherNamesHint))
    }
}
