package app.homemanager.ui.expenses

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.homemanager.R
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Ids
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.expenseMethodLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.Space

/** Add or edit an expense by hand: amount, date, store (matched or added), category, property, method. */
@Composable
fun ExpenseFormScreen(expenseId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val isAdmin = rememberIsAdmin()
    val existing = data.expenses.firstOrNull { it.id == expenseId }
    val me = currentPersonName()
    val allowedProperties = settings.session?.propertyIds?.takeIf { !isAdmin && it.isNotEmpty() }
    val properties = data.properties.filter { allowedProperties == null || it.id in allowedProperties }

    var amount by rememberSaveable { mutableStateOf(existing?.amount?.let { fmt.number(it).replace(",", "") }.orEmpty()) }
    var vat by rememberSaveable { mutableStateOf(existing?.vat?.let { fmt.number(it).replace(",", "") }.orEmpty()) }
    var date by rememberSaveable { mutableStateOf<String?>(existing?.date ?: today) }
    var storeName by rememberSaveable { mutableStateOf(data.stores.firstOrNull { it.id == existing?.storeId }?.name.orEmpty()) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId ?: data.categories.firstOrNull()?.id.orEmpty()) }
    val defaultProperty = settings.activeProperty.takeIf { it != AppSettings.ALL && properties.any { p -> p.id == it } } ?: properties.firstOrNull()?.id.orEmpty()
    var propertyId by rememberSaveable { mutableStateOf(existing?.propertyId ?: defaultProperty) }
    var method by rememberSaveable { mutableStateOf(existing?.method ?: ExpenseMethod.mada) }
    var paidBy by rememberSaveable { mutableStateOf(existing?.paidByName ?: me) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val invalidAmount = stringResource(R.string.invalidAmount)

    val matches = data.stores.filter { storeName.isNotBlank() && (it.name.contains(storeName.trim(), ignoreCase = true) || it.aliases.orEmpty().any { a -> a.contains(storeName.trim(), ignoreCase = true) }) }
        .take(5)

    fun save(status: ExpenseStatus? = null) {
        val value = Amounts.parsePositive(amount)
        val d = date
        if (value == null || d == null) {
            amountError = invalidAmount
            return
        }
        val storeId = env.houseActions.storeFor(storeName, categoryId)
        val base = existing ?: Expense(id = Ids.newId("exp"), date = d, amount = value, createdBy = settings.session?.email)
        val expense = base.copy(
            date = d,
            amount = value,
            vat = Amounts.parsePositive(vat),
            storeId = storeId,
            categoryId = categoryId,
            propertyId = propertyId,
            method = method,
            paidByName = paidBy.trim(),
            paidByStaffId = if (!isAdmin) settings.session?.staffId else base.paidByStaffId,
            note = note.trim().ifEmpty { null },
            status = status ?: existing?.status ?: if (isAdmin) ExpenseStatus.approved else ExpenseStatus.pending,
        )
        env.houseActions.saveExpense(expense)
        nav.back()
    }

    ListScreen(
        title = stringResource(if (existing == null) R.string.newExpense else R.string.editExpense),
        onBack = { nav.back() },
        actions = {
            if (existing != null && isAdmin) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete)) }
            }
        },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.padding(top = Space.sm)) {
                AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = amountError)
                DateInput(stringResource(R.string.date), date, { date = it })
                TextInput(stringResource(R.string.store), storeName, { storeName = it }, hint = stringResource(R.string.storeSearch), capitalization = KeyboardCapitalization.Words)
                if (matches.isNotEmpty() && matches.none { it.name.equals(storeName.trim(), ignoreCase = true) }) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        for (s in matches) {
                            PillChip(s.name, false) {
                                storeName = s.name
                                s.defaultCategoryId?.let { categoryId = it }
                            }
                        }
                    }
                }
                SelectField(
                    stringResource(R.string.category),
                    data.categories.map { Choice(it.id, categoryName(it, settings.lang)) },
                    categoryId,
                    { categoryId = it },
                )
                if (properties.size > 1) {
                    ChoiceChips(stringResource(R.string.property), properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
                }
                ChoiceChips(stringResource(R.string.method), ExpenseMethod.ORDER.map { Choice(it, stringResource(expenseMethodLabel(it))) }, method) { method = it }
                TextInput(stringResource(R.string.paidBy), paidBy, { paidBy = it }, capitalization = KeyboardCapitalization.Words)
                AmountInput(stringResource(R.string.vat), vat, { vat = it }, hint = stringResource(R.string.optional))
                TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional), singleLine = false)
                GradientButton(stringResource(R.string.save), onClick = { save() }, modifier = Modifier.fillMaxWidth().padding(top = Space.sm))
                if (existing != null && isAdmin && existing.status == ExpenseStatus.pending) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        SecondaryButton(stringResource(R.string.approve), onClick = { save(ExpenseStatus.approved) }, icon = Icons.Outlined.Check, modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(R.string.reject), onClick = { save(ExpenseStatus.rejected) }, icon = Icons.Outlined.Close, danger = true, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.confirmDelete)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    env.houseActions.deleteExpense(existing.id)
                    nav.back()
                }) { Text(stringResource(R.string.deleteConfirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
