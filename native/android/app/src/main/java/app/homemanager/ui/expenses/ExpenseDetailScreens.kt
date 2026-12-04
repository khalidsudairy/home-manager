package app.homemanager.ui.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.actions.ExpenseActions
import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillKind
import app.homemanager.data.model.CashKind
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.ReceiptQR
import app.homemanager.data.model.Store
import app.homemanager.data.model.Subscription
import app.homemanager.data.model.SubscriptionCycle
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.Iso
import app.homemanager.logic.Spending
import app.homemanager.logic.Zatca
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.AmountInput
import app.homemanager.ui.components.BarValue
import app.homemanager.ui.components.Bars
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.ColorTile
import app.homemanager.ui.components.CorrectedFrom
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.DeleteButton
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.RemovedScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.KeyValue
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.MonthInput
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.hexColor
import app.homemanager.ui.components.namedIcon
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.billKindLabel
import app.homemanager.ui.format.cashKindLabel
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.expenseMethodLabel
import app.homemanager.ui.format.expenseStatusLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.navigation.ExpenseFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.tabular
import java.time.Instant
import kotlin.math.roundToInt

/** One expense (web expenses/[id].tsx): Admins approve or reject staff purchases here. */
@Composable
fun ExpenseDetailScreen(expenseId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val isAdmin = rememberIsAdmin()
    val me = actingStaff()
    val expense = data.expenses.firstOrNull { it.id == expenseId }
    if (expense == null) {
        RemovedScreen(nav::back)
        return
    }
    val store = data.stores.firstOrNull { it.id == expense.storeId }
    val category = data.categories.firstOrNull { it.id == expense.categoryId }
    val canEdit = isAdmin || (me != null && expense.paidByStaffId == me.id && expense.status == ExpenseStatus.pending)
    val asset = data.assets.firstOrNull { it.id == expense.links?.assetId }
    val project = data.projects.firstOrNull { it.id == expense.links?.projectId }

    FormScreen(
        title = store?.name ?: categoryName(category, lang),
        onBack = nav::back,
        footer = when {
            isAdmin && expense.status == ExpenseStatus.pending -> {
                {
                    SecondaryButton(stringResource(R.string.reject), onClick = {
                        env.expenseActions.setStatus(expense, ExpenseStatus.rejected)
                        nav.back()
                    }, danger = true, modifier = Modifier.weight(1f))
                    GradientButton(stringResource(R.string.approve), onClick = {
                        env.expenseActions.setStatus(expense, ExpenseStatus.approved)
                        nav.back()
                    }, icon = Icons.Outlined.Check, modifier = Modifier.weight(1f))
                }
            }
            canEdit -> {
                { SecondaryButton(stringResource(R.string.edit), onClick = { nav.replace(ExpenseFormRoute(expense.id)) }, icon = Icons.Outlined.Edit, modifier = Modifier.fillMaxWidth()) }
            }
            else -> null
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            StoreTile(store, category, 64.dp)
            Text(fmt.money(expense.amount), style = MaterialTheme.typography.displaySmall.tabular())
            StatusBadge(
                stringResource(expenseStatusLabel(expense.status)),
                when (expense.status) {
                    ExpenseStatus.approved -> Tone.success
                    ExpenseStatus.pending -> Tone.warning
                    ExpenseStatus.rejected -> Tone.danger
                },
            )
        }
        Column {
            KeyValue(stringResource(R.string.date), fmt.date(expense.date))
            KeyValue(stringResource(R.string.category), categoryName(category, lang))
            KeyValue(stringResource(R.string.property), propertyNameById(data.properties, expense.propertyId))
            KeyValue(stringResource(R.string.method), stringResource(expenseMethodLabel(expense.method)))
            KeyValue(stringResource(R.string.paidBy), paidByLabel(expense.paidByName))
            expense.vat?.let { KeyValue(stringResource(R.string.vat), fmt.money(it)) }
            asset?.let { KeyValue(stringResource(R.string.asset), it.name) }
            project?.let { KeyValue(stringResource(R.string.project), it.name) }
        }
        expense.note?.let { n ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.note), style = MaterialTheme.typography.titleSmall)
                Text(n)
                CorrectedFrom(expense.noteOriginal)
            }
        }
        expense.receipt?.qr?.let { q ->
            HorizontalDivider(color = HomeTheme.colors.line)
            Column {
                Text(stringResource(R.string.fromReceipt), style = MaterialTheme.typography.titleSmall)
                KeyValue(stringResource(R.string.seller), q.seller)
                KeyValue(stringResource(R.string.vatNumber), q.vatNumber)
                KeyValue(stringResource(R.string.total), fmt.money(q.total))
            }
        }
        if (canEdit) {
            DeleteButton(onDelete = {
                env.expenseActions.delete(expense)
                nav.back()
            })
        }
    }
}

/**
 * Read a Saudi e-invoice (ZATCA) QR: with the camera (Google code scanner), from a photo of the
 * receipt (ML Kit), or pasted text; then open the expense form filled in (web expenses/scan.tsx).
 */
@Composable
fun ScanScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    var text by rememberSaveable { mutableStateOf("") }
    var payload by rememberSaveable { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<ReceiptQR?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val notFound = stringResource(R.string.qrNotFound)
    val invalid = stringResource(R.string.qrInvalid)
    fun accept(raw: String?) {
        if (raw.isNullOrBlank()) {
            result = null
            error = notFound
            return
        }
        val q = Zatca.decode(raw)
        if (q == null) {
            result = null
            error = invalid
            return
        }
        error = null
        payload = raw
        result = q
    }
    val scanner = env.platform.rememberQrScanner { accept(it) }

    FormScreen(
        title = stringResource(R.string.receiptTitle),
        onBack = nav::back,
        footer = {
            val p = payload
            if (result != null && p != null) {
                GradientButton(stringResource(R.string.useThis), onClick = { nav.replace(ExpenseFormRoute(qr = p)) }, icon = Icons.Outlined.Check, modifier = Modifier.fillMaxWidth())
            } else {
                SecondaryButton(stringResource(R.string.enterByHand), onClick = { nav.replace(ExpenseFormRoute()) }, modifier = Modifier.fillMaxWidth())
            }
        },
    ) {
        Text(stringResource(R.string.receiptBody), color = HomeTheme.colors.muted)
        GradientButton(stringResource(R.string.scanDocument), onClick = { scanner.scanWithCamera() }, icon = Icons.Outlined.PhotoCamera, modifier = Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.chooseReceipt), onClick = { scanner.scanPhoto() }, icon = Icons.Outlined.Image, modifier = Modifier.fillMaxWidth())
        TextInput(stringResource(R.string.pasteQR), text, { text = it }, capitalization = KeyboardCapitalization.None, singleLine = false)
        SecondaryButton(stringResource(R.string.readQR), onClick = { accept(text.trim().ifEmpty { null }) }, icon = Icons.Outlined.QrCode, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = {
                // The web's example receipt: a made-up Panda total, stamped now.
                val q = ReceiptQR("Panda Retail Co.", "300000000000003", Iso.instant(Instant.now()).take(19) + "Z", 128.75, 16.79)
                accept(Zatca.encode(q))
            }) { Text(stringResource(R.string.tryExample)) }
        }
        error?.let { Note(it, tone = Tone.warning) }
        result?.let { q ->
            Column {
                KeyValue(stringResource(R.string.seller), q.seller)
                KeyValue(stringResource(R.string.vatNumber), q.vatNumber)
                KeyValue(stringResource(R.string.date), q.timestamp.replace("T", " ").replace("Z", ""))
                KeyValue(stringResource(R.string.vat), fmt.money(q.vat))
                KeyValue(stringResource(R.string.total), fmt.money(q.total), strong = true)
            }
        }
        Note(stringResource(R.string.photoReadNote))
    }
}

/** A monthly limit per category (web expenses/budgets.tsx). Empty removes the budget. */
@Composable
fun BudgetsScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val values = remember {
        mutableStateMapOf<String, String>().apply {
            for (c in data.categories) put(c.id, amountText(data.budgets.firstOrNull { it.categoryId == c.id }?.monthlyLimit))
        }
    }
    FormScreen(
        title = stringResource(R.string.budgetsTitle),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.saveBudgets), onClick = {
                env.expenseActions.saveBudgets(data.categories.associate { it.id to Amounts.parse(values[it.id].orEmpty()) })
                nav.back()
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        Text(stringResource(R.string.budgetHint), color = HomeTheme.colors.muted)
        for (c in data.categories) {
            AmountInput(categoryName(c, lang), values[c.id].orEmpty(), { values[c.id] = it })
        }
    }
}

/** Add a bill account (web BillForm in bills/[id].tsx). */
@Composable
fun BillNewScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val properties = rememberStoreState().data.properties
    var kind by rememberSaveable { mutableStateOf(BillKind.electricity) }
    var name by rememberSaveable { mutableStateOf("") }
    var propertyId by rememberSaveable { mutableStateOf(settings.activeProperty.takeIf { it != AppSettings.ALL } ?: properties.firstOrNull()?.id.orEmpty()) }
    var provider by rememberSaveable { mutableStateOf("") }
    var account by rememberSaveable { mutableStateOf("") }
    var dueDay by rememberSaveable { mutableStateOf("20") }
    val kindName = stringResource(billKindLabel(kind))
    FormScreen(
        title = stringResource(R.string.addBill),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.saveBill), onClick = {
                val day = (dueDay.toIntOrNull()?.takeIf { it != 0 } ?: 20).coerceIn(1, 28)
                env.expenseActions.saveBill(
                    Bill(Ids.newId("bill"), kind, name.trim().ifEmpty { kindName }, propertyId, provider.trim().ifEmpty { null }, account.trim().ifEmpty { null }, day),
                )
                nav.back()
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        ChoiceChips(stringResource(R.string.assetType), BillKind.entries.map { Choice(it, stringResource(billKindLabel(it))) }, kind) { kind = it }
        TextInput(stringResource(R.string.assetName), name, { name = it }, hint = "${stringResource(R.string.optional)} · $kindName")
        ChoiceChips(stringResource(R.string.property), properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
        TextInput(stringResource(R.string.providerLabel), provider, { provider = it }, hint = stringResource(R.string.optional))
        TextInput(stringResource(R.string.accountNumber), account, { account = it }, hint = stringResource(R.string.optional), capitalization = KeyboardCapitalization.None)
        TextInput(stringResource(R.string.dueDay), dueDay, { dueDay = it.filter(Char::isDigit).take(2) }, keyboardType = KeyboardType.Number)
    }
}

/** A bill account: the last 12 months (unusual ones flagged), add a month, Mark paid creates the expense. */
@Composable
fun BillScreen(billId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val bill = data.bills.firstOrNull { it.id == billId }
    if (bill == null) {
        RemovedScreen(nav::back)
        return
    }
    val history = Spending.statementsFor(data.billStatements, bill.id)
    val last12 = history.takeLast(12)
    val avg = if (last12.isNotEmpty()) last12.sumOf { it.amount } / last12.size else 0.0
    val thisMonth = Dates.monthKeyOf(today)
    var adding by rememberSaveable { mutableStateOf(false) }
    var month by rememberSaveable { mutableStateOf(thisMonth) }
    var amount by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf<String?>("$thisMonth-${(bill.dueDay ?: 20).toString().padStart(2, '0')}") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val flagged = last12.mapIndexedNotNull { i, s -> if (Spending.isUnusual(s, history)) i else null }.toSet()

    FormScreen(title = "${bill.name} · ${propertyNameById(data.properties, bill.propertyId)}", onBack = nav::back) {
        Column {
            bill.provider?.let { KeyValue(stringResource(R.string.providerLabel), it) }
            bill.accountNumber?.let { KeyValue(stringResource(R.string.accountNumber), it) }
            KeyValue(stringResource(R.string.average), fmt.money(avg.roundToInt().toDouble()))
        }
        Column {
            SectionHeader(stringResource(R.string.billHistory))
            Bars(last12.map { BarValue(fmt.month(it.month, withYear = false, short = true), it.amount) }, flagged = flagged, valueLabel = { fmt.money(it) })
        }
        if (flagged.isNotEmpty()) Note(stringResource(R.string.unusualBill), tone = Tone.warning)
        Column {
            history.reversed().forEachIndexed { i, s ->
                ListRow(
                    title = fmt.month(s.month),
                    subtitle = s.paidOn?.let { stringResource(R.string.paidOn, fmt.date(it)) } ?: stringResource(R.string.dueOn, fmt.date(s.dueDate)),
                    trailing = {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fmt.money(s.amount), style = MaterialTheme.typography.titleMedium.tabular())
                            if (s.paidOn != null) {
                                StatusBadge(stringResource(R.string.paid), Tone.success, Icons.Outlined.Check)
                            } else {
                                SecondaryButton(stringResource(R.string.markPaid), onClick = { env.expenseActions.payStatement(bill, s) })
                            }
                        }
                    },
                    divider = i > 0,
                )
            }
        }
        if (adding) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.lg)) {
                MonthInput(stringResource(R.string.statementMonth), month, { month = it })
                AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = error)
                DateInput(stringResource(R.string.dueDate), due, { due = it })
                GradientButton(stringResource(R.string.save), onClick = {
                    val value = Amounts.parse(amount) ?: 0.0
                    val d = due
                    if (value <= 0 || !Dates.isValidMonthKey(month) || d == null || !Dates.isValidIsoDate(d)) {
                        error = invalidAmount
                    } else {
                        env.expenseActions.addStatement(bill, month, value, d)
                        adding = false
                        amount = ""
                        error = null
                    }
                }, modifier = Modifier.fillMaxWidth())
            }
        } else {
            GradientButton(stringResource(R.string.addStatement), onClick = { adding = true }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth())
        }
        DeleteButton(onDelete = {
            env.expenseActions.deleteBill(bill.id)
            nav.back()
        })
    }
}

/** Add or edit a subscription; "Renewed" logs the payment and moves the date on (web subscriptions/[id].tsx). */
@Composable
fun SubscriptionScreen(subscriptionId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val today = rememberToday()
    val existing = data.subscriptions.firstOrNull { it.id == subscriptionId }
    if (subscriptionId != null && existing == null) {
        RemovedScreen(nav::back)
        return
    }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(amountText(existing?.amount)) }
    var cycle by rememberSaveable { mutableStateOf(existing?.cycle ?: SubscriptionCycle.monthly) }
    var next by rememberSaveable { mutableStateOf<String?>(existing?.nextRenewal ?: Dates.addDays(today, 30)) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId ?: "cat-subscriptions") }
    var method by rememberSaveable { mutableStateOf(existing?.method ?: ExpenseMethod.credit) }
    var active by rememberSaveable { mutableStateOf(existing?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    fun build(): Subscription? {
        val value = Amounts.parse(amount) ?: 0.0
        val n = next
        if (name.isBlank() || value <= 0 || n == null || !Dates.isValidIsoDate(n)) {
            error = invalidAmount
            return null
        }
        return (existing ?: Subscription(Ids.newId("sub"), amount = value, nextRenewal = n)).copy(
            name = name.trim(),
            amount = value,
            cycle = cycle,
            nextRenewal = n,
            categoryId = categoryId,
            method = method,
            active = active,
        )
    }
    FormScreen(
        title = if (existing == null) stringResource(R.string.addSubscription) else name,
        onBack = nav::back,
        footer = {
            if (existing != null && active) {
                SecondaryButton(stringResource(R.string.markRenewed), onClick = {
                    build()?.let {
                        env.expenseActions.renewed(it)
                        nav.back()
                    }
                }, icon = Icons.Outlined.Repeat, modifier = Modifier.weight(1f))
            }
            GradientButton(stringResource(R.string.saveSubscription), onClick = {
                build()?.let {
                    env.expenseActions.saveSubscription(it)
                    nav.back()
                }
            }, modifier = Modifier.weight(1f))
        },
    ) {
        TextInput(stringResource(R.string.assetName), name, { name = it }, error = error)
        AmountInput(stringResource(R.string.amount), amount, { amount = it })
        ChoiceChips(stringResource(R.string.cycle), listOf(Choice(SubscriptionCycle.monthly, stringResource(R.string.monthly)), Choice(SubscriptionCycle.yearly, stringResource(R.string.yearly))), cycle) { cycle = it }
        DateInput(stringResource(R.string.nextRenewalLabel), next, { next = it })
        ChoiceChips(stringResource(R.string.category), data.categories.map { Choice(it.id, categoryName(it, lang)) }, categoryId) { categoryId = it }
        ChoiceChips(
            stringResource(R.string.method),
            ExpenseMethod.ORDER.filter { it != ExpenseMethod.staffCash }.map { Choice(it, stringResource(expenseMethodLabel(it))) },
            method,
        ) { method = it }
        ChoiceChips(stringResource(R.string.status), listOf(Choice(true, stringResource(R.string.activeLabel)), Choice(false, stringResource(R.string.pausedLabel))), active) { active = it }
        if (existing != null) {
            DeleteButton(onDelete = {
                env.expenseActions.deleteSubscription(existing.id)
                nav.back()
            })
        }
    }
}

/** A worker's cash float: balance, give cash, record returned cash, history (web cash/[staffId].tsx). */
@Composable
fun CashScreen(staffId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val staff = data.staff.firstOrNull { it.id == staffId }
    if (staff == null) {
        RemovedScreen(nav::back)
        return
    }
    var kind by rememberSaveable { mutableStateOf(CashKind.topup) }
    var amount by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf<String?>(today) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val items = data.cash.filter { it.staffId == staff.id }.sortedByDescending { it.date }
    val c = HomeTheme.colors

    FormScreen(title = "${stringResource(R.string.segCash)} · ${staff.name}", onBack = nav::back) {
        SoftCard {
            Text(stringResource(R.string.cashBalance), style = MaterialTheme.typography.labelMedium, color = c.muted)
            Text(fmt.money(Spending.cashBalance(data.cash, staff.id)), style = MaterialTheme.typography.displaySmall.tabular())
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ChoiceChips(null, listOf(Choice(CashKind.topup, stringResource(R.string.giveCash)), Choice(CashKind.returned, stringResource(R.string.returnCash))), kind) { kind = it }
            AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = error)
            DateInput(stringResource(R.string.date), day, { day = it })
            TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
            GradientButton(stringResource(R.string.saveCash), onClick = {
                val value = Amounts.parse(amount) ?: 0.0
                val d = day
                if (value <= 0 || d == null || !Dates.isValidIsoDate(d)) {
                    error = invalidAmount
                } else {
                    env.expenseActions.addCash(staff.id, kind, value, d, note)
                    amount = ""
                    note = ""
                    error = null
                }
            }, modifier = Modifier.fillMaxWidth())
        }
        Column {
            SectionHeader(stringResource(R.string.historyLabel))
            if (items.isEmpty()) Text(stringResource(R.string.cashNone), color = c.muted)
            items.forEachIndexed { i, x ->
                val e = x.expenseId?.let { id -> data.expenses.firstOrNull { it.id == id } }
                ListRow(
                    title = stringResource(cashKindLabel(x.kind)),
                    subtitle = listOfNotNull(fmt.date(x.date), e?.note, x.note).joinToString(" · "),
                    leading = {
                        IconTile(
                            when (x.kind) {
                                CashKind.topup -> Icons.Outlined.Add
                                CashKind.returned -> Icons.Outlined.SwapHoriz
                                CashKind.expense -> Icons.Outlined.ShoppingCart
                            },
                            if (x.kind == CashKind.topup) Tone.success else Tone.neutral,
                        )
                    },
                    trailing = {
                        Text(
                            "${if (x.amount > 0) "+" else "−"}${fmt.money(kotlin.math.abs(x.amount))}",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = if (x.amount > 0) c.success else Color.Unspecified,
                        )
                    },
                    divider = i > 0,
                )
            }
        }
    }
}

/** A store's page (web stores/[id].tsx): name, icon, color, default category, VAT number, other spellings. */
@Composable
fun StoreFormScreen(storeId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val existing = data.stores.firstOrNull { it.id == storeId }
    if (storeId != null && existing == null) {
        RemovedScreen(nav::back)
        return
    }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(existing?.icon ?: "cart") }
    var color by rememberSaveable { mutableStateOf(existing?.color ?: ExpenseActions.STORE_FORM_COLORS.first()) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.defaultCategoryId ?: "cat-groceries") }
    var vatNumber by rememberSaveable { mutableStateOf(existing?.vatNumber.orEmpty()) }
    var aliases by rememberSaveable { mutableStateOf(existing?.aliases.orEmpty().joinToString(", ")) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)
    val c = HomeTheme.colors
    val tint = hexColor(color) ?: c.muted

    FormScreen(
        title = if (existing == null) stringResource(R.string.newStore) else name.ifBlank { stringResource(R.string.store) },
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.saveStore), onClick = {
                if (name.isBlank()) {
                    error = required
                } else {
                    env.expenseActions.saveStore(
                        (existing ?: Store(Ids.newId("st"))).copy(
                            name = name.trim(),
                            icon = icon,
                            color = color,
                            defaultCategoryId = categoryId,
                            vatNumber = vatNumber.trim().ifEmpty { null },
                            aliases = aliases.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        ),
                    )
                    nav.back()
                }
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { ColorTile(namedIcon(icon), tint, 72.dp) }
        TextInput(stringResource(R.string.storeName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Words)
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(stringResource(R.string.iconLabel), style = MaterialTheme.typography.labelLarge, color = c.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in ExpenseActions.STORE_ICONS) {
                    val on = i == icon
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, if (on) c.ink else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { icon = i }
                            .padding(3.dp),
                    ) { ColorTile(namedIcon(i), if (on) tint else c.muted, 40.dp) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(stringResource(R.string.colorLabel), style = MaterialTheme.typography.labelLarge, color = c.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (hex in ExpenseActions.STORE_FORM_COLORS) {
                    val on = hex == color
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .border(2.dp, if (on) c.ink else Color.Transparent, CircleShape)
                            .clickable { color = hex }
                            .padding(3.dp),
                    ) { Box(Modifier.size(30.dp).clip(CircleShape).background(hexColor(hex) ?: c.muted)) }
                }
            }
        }
        ChoiceChips(stringResource(R.string.defaultCategory), data.categories.map { Choice(it.id, categoryName(it, lang)) }, categoryId) { categoryId = it }
        TextInput(stringResource(R.string.vatNumber), vatNumber, { vatNumber = it.filter(Char::isDigit) }, hint = stringResource(R.string.optional), keyboardType = KeyboardType.Number)
        TextInput(stringResource(R.string.otherNames), aliases, { aliases = it }, hint = stringResource(R.string.otherNamesHint))
        if (existing != null) {
            DeleteButton(onDelete = {
                env.expenseActions.deleteStore(existing.id)
                nav.back()
            })
        }
    }
}
