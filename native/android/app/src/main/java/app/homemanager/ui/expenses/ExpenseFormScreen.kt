package app.homemanager.ui.expenses

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.actions.ExpenseActions
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseLinks
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseSource
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.ProjectStatus
import app.homemanager.data.model.Receipt
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.Store
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.NameMatch
import app.homemanager.logic.Spending
import app.homemanager.logic.Zatca
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.AmountInput
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.ColorTile
import app.homemanager.ui.components.CorrectedFrom
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.hexColor
import app.homemanager.ui.components.namedIcon
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.expenseMethodLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import kotlinx.coroutines.launch

private const val ME = "me"

/** Amount text for a form field: "12" or "12.5", never "12.0". */
internal fun amountText(v: Double?): String = when {
    v == null -> ""
    v % 1.0 == 0.0 -> v.toLong().toString()
    else -> v.toString()
}

/**
 * Add or edit an expense (web expenses/new.tsx). Opened empty, from a scanned receipt ([qr] is the
 * raw ZATCA payload) or for editing. A receipt's store is found by VAT number, then by name.
 */
@Composable
fun ExpenseFormScreen(expenseId: String?, qr: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val isStaff = !rememberIsAdmin()
    val me = actingStaff()
    val myName = currentPersonName()
    val lang = settings.lang
    val catName = { id: String -> categoryName(data.categories.firstOrNull { it.id == id }, lang) }

    val existing = data.expenses.firstOrNull { it.id == expenseId }
    val receipt = remember(qr) { qr?.let { Zatca.decode(it) } }
    val qrStore = remember(receipt) {
        receipt?.let { q ->
            data.stores.firstOrNull { !it.vatNumber.isNullOrBlank() && it.vatNumber == q.vatNumber }
                ?: q.seller.takeIf { it.isNotBlank() }?.let { seller -> NameMatch.bestMatch(seller, data.stores, { s -> listOf(s.name) + s.aliases.orEmpty() })?.item }
        }
    }
    val properties = if (isStaff && me != null) data.properties.filter { it.id in me.propertyIds } else data.properties
    val defaultProperty = existing?.propertyId ?: settings.activeProperty.takeIf { it != AppSettings.ALL } ?: properties.firstOrNull()?.id.orEmpty()

    var amount by rememberSaveable { mutableStateOf(existing?.let { amountText(it.amount) } ?: receipt?.let { amountText(it.total) }.orEmpty()) }
    var vat by rememberSaveable { mutableStateOf(existing?.vat?.let { amountText(it) } ?: receipt?.let { amountText(it.vat) }.orEmpty()) }
    var day by rememberSaveable { mutableStateOf<String?>(existing?.date ?: receipt?.let { Zatca.qrDate(it) } ?: today) }
    var storeQuery by rememberSaveable { mutableStateOf(existing?.storeId?.let { id -> data.stores.firstOrNull { it.id == id }?.name } ?: qrStore?.name ?: receipt?.seller.orEmpty()) }
    var storeId by rememberSaveable { mutableStateOf(existing?.storeId ?: qrStore?.id) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId ?: qrStore?.defaultCategoryId ?: "cat-groceries") }
    var propertyId by rememberSaveable { mutableStateOf(defaultProperty) }
    var method by rememberSaveable { mutableStateOf(existing?.method ?: if (isStaff) ExpenseMethod.staffCash else ExpenseMethod.mada) }
    var paidBy by rememberSaveable { mutableStateOf(existing?.paidByStaffId ?: if (isStaff) me?.id ?: ME else ME) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var assetId by rememberSaveable { mutableStateOf(existing?.links?.assetId) }
    var projectId by rememberSaveable { mutableStateOf(existing?.links?.projectId) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var duplicateOf by remember { mutableStateOf<Expense?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun pickStore(s: Store?) {
        storeId = s?.id
        if (s != null) {
            storeQuery = s.name
            s.defaultCategoryId?.let { categoryId = it }
        }
    }

    val activeStaff = data.staff.filter { it.status == StaffStatus.active && (propertyId.isEmpty() || propertyId in it.propertyIds) }
    val propertyAssets = data.assets.filter { it.propertyId == propertyId && it.status != AssetStatus.wishlist }
    val propertyProjects = data.projects.filter { it.propertyId == propertyId && it.status != ProjectStatus.done }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val invalidDate = stringResource(R.string.invalidDate)

    fun save(force: Boolean) {
        val value = Amounts.parse(amount) ?: 0.0
        val d = day
        amountError = if (value > 0) null else invalidAmount
        dateError = if (d != null && Dates.isValidIsoDate(d)) null else invalidDate
        if (amountError != null || dateError != null || d == null) return
        val dup = Spending.findDuplicate(data.expenses, Spending.Draft(existing?.id, d, value, storeId, receipt ?: existing?.receipt?.qr))
        if (dup != null && !force) {
            duplicateOf = dup
            return
        }
        saving = true
        scope.launch {
            val typed = note.trim()
            val fixed = if (typed.isNotEmpty() && typed != existing?.note) env.autocorrect.correct(typed) else null
            val staffPayer = if (paidBy != ME) data.staff.firstOrNull { it.id == paidBy } else if (isStaff) me else null
            val expense = (existing ?: Expense(Ids.newId("exp"), d, value)).copy(
                date = d,
                amount = value,
                vat = Amounts.parse(vat)?.takeIf { it > 0 },
                storeId = storeId,
                categoryId = categoryId,
                propertyId = propertyId,
                method = method,
                paidByName = staffPayer?.name ?: if (isStaff) myName else ExpenseActions.YOU,
                paidByStaffId = staffPayer?.id,
                note = (fixed?.text ?: typed).ifEmpty { null },
                noteOriginal = fixed?.original ?: existing?.noteOriginal,
                status = existing?.status ?: if (isStaff) ExpenseStatus.pending else ExpenseStatus.approved,
                source = existing?.source ?: if (receipt != null) ExpenseSource.qr else ExpenseSource.manual,
                receipt = if (receipt != null) (existing?.receipt ?: Receipt()).copy(qr = receipt) else existing?.receipt,
                links = if (isStaff) existing?.links else (existing?.links ?: ExpenseLinks()).copy(assetId = assetId, projectId = projectId),
            )
            env.expenseActions.save(expense, byStaff = isStaff)
            saving = false
            nav.back()
        }
    }

    FormScreen(
        title = stringResource(if (existing != null) R.string.editExpense else R.string.newExpense),
        onBack = nav::back,
        footer = {
            GradientButton(
                stringResource(if (duplicateOf != null) R.string.saveAnyway else R.string.save),
                onClick = { save(force = duplicateOf != null) },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        receipt?.let { q ->
            Note("${stringResource(R.string.fromReceipt)}: ${q.seller}" + if (q.vatNumber.isNotBlank()) " · ${stringResource(R.string.vatNumber)} ${q.vatNumber}" else "")
        }
        AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = amountError)
        DateInput(stringResource(R.string.date), day, { day = it }, error = dateError)
        StorePicker(
            query = storeQuery,
            onQuery = { storeQuery = it },
            selectedId = storeId,
            stores = data.stores,
            onSelect = ::pickStore,
            onCreate = { name ->
                val created = env.expenseActions.createStore(
                    name,
                    data.categories.firstOrNull { it.id == categoryId }?.icon ?: "store",
                    categoryId,
                    if (receipt != null && name == receipt.seller) receipt.vatNumber else null,
                )
                pickStore(created)
            },
        )
        ChoiceChips(stringResource(R.string.category), data.categories.map { Choice(it.id, catName(it.id)) }, categoryId) { categoryId = it }
        if (properties.size > 1) {
            ChoiceChips(stringResource(R.string.property), properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
        }
        ChoiceChips(stringResource(R.string.method), ExpenseMethod.ORDER.map { Choice(it, stringResource(expenseMethodLabel(it))) }, method) { method = it }
        if (!isStaff) {
            ChoiceChips(stringResource(R.string.paidBy), listOf(Choice(ME, stringResource(R.string.you))) + activeStaff.map { Choice(it.id, it.name) }, paidBy) { paidBy = it }
        }
        Column {
            TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
            CorrectedFrom(existing?.noteOriginal)
        }
        AmountInput(stringResource(R.string.vat), vat, { vat = it }, hint = stringResource(R.string.optional))
        if (!isStaff && propertyAssets.isNotEmpty()) {
            ChoiceChips(
                "${stringResource(R.string.linkTo)} ${stringResource(R.string.asset)} · ${stringResource(R.string.optional)}",
                propertyAssets.map { Choice<String?>(it.id, it.name) },
                assetId,
            ) { v -> assetId = if (v == assetId) null else v }
        }
        if (!isStaff && propertyProjects.isNotEmpty()) {
            ChoiceChips(
                "${stringResource(R.string.linkTo)} ${stringResource(R.string.project)} · ${stringResource(R.string.optional)}",
                propertyProjects.map { Choice<String?>(it.id, it.name) },
                projectId,
            ) { v -> projectId = if (v == projectId) null else v }
        }
        duplicateOf?.let { dup ->
            Note(
                stringResource(R.string.duplicateWarning, data.stores.firstOrNull { it.id == dup.storeId }?.name ?: "—", fmt.money(dup.amount), fmt.date(dup.date)),
                tone = Tone.warning,
            )
        }
    }
}

/**
 * Pick a store by typing (web components/StorePicker.tsx): known stores and their other spellings
 * match as you type; a misspelt name is matched by similarity; an unknown name can be added.
 */
@Composable
fun StorePicker(query: String, onQuery: (String) -> Unit, selectedId: String?, stores: List<Store>, onSelect: (Store?) -> Unit, onCreate: (String) -> Unit) {
    val c = HomeTheme.colors
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) stores else stores.filter { s -> s.name.lowercase().contains(q) || s.aliases.orEmpty().any { it.lowercase().contains(q) } }
    val match = if (q.isNotEmpty() && filtered.isEmpty()) NameMatch.bestMatch(query, stores, { s -> listOf(s.name) + s.aliases.orEmpty() }) else null
    val shown = (match?.let { listOf(it.item) } ?: filtered).take(12)
    val exact = stores.any { it.name.lowercase() == q }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(stringResource(R.string.store), style = MaterialTheme.typography.labelLarge, color = c.muted)
        TextInput(
            stringResource(R.string.storeSearch),
            query,
            {
                onQuery(it)
                if (selectedId != null) onSelect(null)
            },
            capitalization = KeyboardCapitalization.Words,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (s in shown) {
                val on = s.id == selectedId
                Column(
                    Modifier
                        .width(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(if (on) 2.dp else 1.dp, if (on) c.ink else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable { onSelect(if (on) null else s) }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ColorTile(namedIcon(s.icon), hexColor(s.color) ?: c.muted, 44.dp)
                    Text(s.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
        if (match != null && selectedId == null) {
            Text(stringResource(R.string.storeMatched, match.item.name), style = MaterialTheme.typography.labelMedium, color = c.muted)
        }
        if (q.isNotEmpty() && !exact && selectedId == null) {
            SecondaryButton(stringResource(R.string.addAsNewStore, query.trim()), onClick = { onCreate(query.trim()) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth())
        }
    }
}
