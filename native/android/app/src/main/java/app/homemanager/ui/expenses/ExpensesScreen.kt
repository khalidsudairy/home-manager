package app.homemanager.ui.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.BillKind
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.SubscriptionCycle
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Dates
import app.homemanager.logic.Spending
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.BarValue
import app.homemanager.ui.components.Bars
import app.homemanager.ui.components.ChartColors
import app.homemanager.ui.components.ColorTile
import app.homemanager.ui.components.Dot
import app.homemanager.ui.components.Donut
import app.homemanager.ui.components.DonutSlice
import app.homemanager.ui.components.EmptyState
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.ListScreen
import app.homemanager.ui.components.PillChip
import app.homemanager.ui.components.PropertyMenuButton
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.SegmentTabs
import app.homemanager.ui.components.ShareBar
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.hexColor
import app.homemanager.ui.components.namedIcon
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.cashKindLabel
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.navigation.BillNewRoute
import app.homemanager.ui.navigation.BillRoute
import app.homemanager.ui.navigation.BudgetsRoute
import app.homemanager.ui.navigation.CashRoute
import app.homemanager.ui.navigation.ExpenseDetailRoute
import app.homemanager.ui.navigation.ExpenseFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.ScanRoute
import app.homemanager.ui.navigation.StoreRoute
import app.homemanager.ui.navigation.SubscriptionRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.tabular
import kotlin.math.roundToInt

enum class ExpenseSegment { overview, bills, subscriptions, cash, stores }

fun billIcon(kind: BillKind?): ImageVector = when (kind) {
    BillKind.electricity -> Icons.Outlined.Bolt
    BillKind.water -> Icons.Outlined.WaterDrop
    BillKind.internet -> Icons.Outlined.Wifi
    BillKind.mobile -> Icons.Outlined.Phone
    BillKind.gas -> Icons.Outlined.LocalGasStation
    BillKind.rent -> Icons.Outlined.Home
    else -> Icons.AutoMirrored.Outlined.ReceiptLong
}

/** Expenses tab (web (tabs)/expenses.tsx): Admins get the five segments, staff their own purchases. */
@Composable
fun ExpensesScreen() {
    if (rememberIsAdmin()) AdminExpenses() else MyExpenses()
}

@Composable
private fun AdminExpenses() {
    val nav = LocalAppNav.current
    var segment by rememberSaveable { mutableStateOf(ExpenseSegment.overview) }
    ListScreen(
        title = stringResource(R.string.tabExpenses),
        actions = {
            PropertyMenuButton()
            IconButton(onClick = { nav.go(ScanRoute) }) { Icon(Icons.Outlined.QrCodeScanner, contentDescription = stringResource(R.string.scanReceipt)) }
            IconButton(onClick = { nav.go(ExpenseFormRoute()) }) { Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.addExpense)) }
        },
    ) {
        item {
            SegmentTabs(
                listOf(
                    Triple(ExpenseSegment.overview, stringResource(R.string.segOverview), Icons.Outlined.PieChart),
                    Triple(ExpenseSegment.bills, stringResource(R.string.segBills), Icons.Outlined.Bolt),
                    Triple(ExpenseSegment.subscriptions, stringResource(R.string.segSubscriptions), Icons.Outlined.Repeat),
                    Triple(ExpenseSegment.cash, stringResource(R.string.segCash), Icons.Outlined.AccountBalanceWallet),
                    Triple(ExpenseSegment.stores, stringResource(R.string.segStores), Icons.Outlined.ShoppingCart),
                ),
                segment,
                { segment = it },
            )
        }
        item {
            when (segment) {
                ExpenseSegment.overview -> Overview()
                ExpenseSegment.bills -> BillsSegment()
                ExpenseSegment.subscriptions -> SubscriptionsSegment()
                ExpenseSegment.cash -> CashSegment()
                ExpenseSegment.stores -> StoresSegment()
            }
        }
    }
}

private data class CategorySlice(val key: String, val label: String, val amount: Double, val color: Color)

@Composable
private fun Overview() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val thisMonth = Dates.monthKeyOf(today)
    val active = settings.activeProperty
    var month by rememberSaveable { mutableStateOf(thisMonth) }
    var withSalaries by rememberSaveable { mutableStateOf(false) }
    val catName = { id: String -> categoryName(data.categories.firstOrNull { it.id == id }, settings.lang) }

    val scoped = data.expenses.filter { inProperty(it.propertyId, active) }
    val approved = Spending.counted(scoped)
    val monthExpenses = Spending.inMonth(approved, month)
    val pending = scoped.filter { it.status == ExpenseStatus.pending }
    val salaries = data.payments.filter { p ->
        p.month == month && data.staff.firstOrNull { it.id == p.staffId }.let { s -> s != null && (active == AppSettings.ALL || s.mainPropertyId == active) }
    }.sumOf { it.amount }
    val spent = Spending.total(monthExpenses) + if (withSalaries) salaries else 0.0
    val lastSpent = Spending.total(Spending.inMonth(approved, Dates.addMonths(month, -1)))
    val change = if (lastSpent > 0) (spent - (if (withSalaries) salaries else 0.0) - lastSpent) / lastSpent else 0.0

    val salariesLabel = stringResource(R.string.salariesLabel)
    val slices = (
        Spending.groupBy(monthExpenses) { it.categoryId }.mapIndexed { i, s -> CategorySlice(s.key, catName(s.key), s.amount, ChartColors[i % ChartColors.size]) } +
            if (withSalaries && salaries > 0) listOf(CategorySlice("salaries", salariesLabel, salaries, Color(0xFF7A8794))) else emptyList()
        ).sortedByDescending { it.amount }
    val byStore = Spending.groupBy(monthExpenses.filter { it.storeId != null }) { it.storeId }.take(8)
    val byPerson = Spending.groupBy(monthExpenses) { it.paidByName }
    val byProp = Spending.groupBy(monthExpenses) { it.propertyId }
    val trend = Spending.monthlyTotals(approved, month, 6)
    val budgets = Spending.budgetStatus(data.budgets, scoped, month)
    val recent = (monthExpenses + pending.filter { it.date.startsWith(month) }).sortedByDescending { it.date }.take(25)
    val c = HomeTheme.colors

    Column {
        Row(Modifier.fillMaxWidth().padding(top = Space.lg), verticalAlignment = Alignment.CenterVertically) {
            OutlinedIconButton(onClick = { month = Dates.addMonths(month, -1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.back)) }
            Text(fmt.month(month), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            OutlinedIconButton(onClick = { if (month < thisMonth) month = Dates.addMonths(month, 1) }, enabled = month < thisMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.continueLabel))
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = Space.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.spentIn, fmt.month(month, withYear = false)), color = c.muted)
            Text(fmt.money(spent), style = MaterialTheme.typography.displaySmall.tabular())
            if (lastSpent > 0) StatusBadge(stringResource(R.string.vsLastMonth, fmt.percent(change)), if (change > 0.1) Tone.warning else Tone.success)
        }
        Row(Modifier.padding(top = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            GradientButton(stringResource(R.string.addExpense), onClick = { nav.go(ExpenseFormRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.weight(1f))
            SecondaryButton(stringResource(R.string.scanReceipt), onClick = { nav.go(ScanRoute) }, icon = Icons.Outlined.QrCodeScanner, modifier = Modifier.weight(1f))
        }
        pending.firstOrNull()?.let { first ->
            SoftCard(Modifier.padding(top = Space.lg), onClick = { nav.go(ExpenseDetailRoute(first.id)) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Outlined.Schedule, Tone.warning)
                    Column(Modifier.weight(1f)) {
                        Text(plural(R.plurals.pendingApprovals, pending.size), style = MaterialTheme.typography.titleMedium)
                        Text("${first.paidByName} · ${fmt.money(first.amount)}", color = c.muted)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.muted)
                }
            }
        }

        SectionHeader(stringResource(R.string.byCategory))
        Row { PillChip(stringResource(R.string.includeSalaries), withSalaries) { withSalaries = !withSalaries } }
        if (slices.isEmpty()) {
            EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.noExpenses))
        } else {
            Row(Modifier.fillMaxWidth().padding(top = Space.md), horizontalArrangement = Arrangement.Center) {
                Donut(
                    slices.map { DonutSlice(it.amount, it.color) },
                    fmt.money(spent),
                    fmt.month(month, withYear = false, short = true),
                    description = slices.joinToString(", ") { "${it.label} ${fmt.money(it.amount)}" },
                )
            }
        }
        Column(Modifier.padding(top = Space.sm)) {
            slices.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(color = c.line)
                Column(Modifier.padding(vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Dot(s.color)
                        Text(s.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
                        Text("${fmt.money(s.amount)} · ${(s.amount / (if (spent == 0.0) 1.0 else spent) * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall.tabular())
                    }
                    ShareBar((s.amount / (slices.first().amount.takeIf { it > 0 } ?: 1.0)).toFloat(), s.color)
                }
            }
        }

        SectionHeader(stringResource(R.string.budgets), action = stringResource(R.string.editBudgets), onAction = { nav.go(BudgetsRoute) })
        budgets.forEachIndexed { i, b ->
            if (i > 0) HorizontalDivider(color = c.line)
            val tone = when (b.level) {
                Spending.BudgetLevel.over -> c.danger
                Spending.BudgetLevel.warning -> c.warning
                Spending.BudgetLevel.ok -> c.success
            }
            Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(catName(b.budget.categoryId), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(
                        if (b.level == Spending.BudgetLevel.over) stringResource(R.string.budgetOver, fmt.money(b.spent - b.budget.monthlyLimit)) else stringResource(R.string.budgetLeft, fmt.money(b.budget.monthlyLimit - b.spent)),
                        color = if (b.level == Spending.BudgetLevel.ok) c.muted else tone,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                }
                ShareBar(b.fraction.toFloat(), tone)
                Text(stringResource(R.string.ofBudget, fmt.money(b.spent), fmt.money(b.budget.monthlyLimit)), style = MaterialTheme.typography.bodySmall.tabular(), color = c.muted)
            }
        }

        if (byStore.isNotEmpty()) {
            SectionHeader(stringResource(R.string.topStores))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                for (s in byStore) {
                    val store = data.stores.firstOrNull { it.id == s.key } ?: continue
                    Column(
                        Modifier.width(96.dp).clickable { nav.go(StoreRoute(store.id)) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ColorTile(namedIcon(store.icon), hexColor(store.color) ?: c.muted, 56.dp)
                        Text(store.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, textAlign = TextAlign.Center)
                        Text(fmt.money(s.amount), style = MaterialTheme.typography.labelSmall.tabular(), color = c.muted)
                    }
                }
            }
        }

        if (byPerson.size > 1) {
            SectionHeader(stringResource(R.string.byPerson))
            byPerson.forEachIndexed { i, p ->
                ListRow(
                    title = paidByLabel(p.key),
                    subtitle = "${fmt.number(p.count)}×",
                    leading = { IconTile(Icons.Outlined.Person) },
                    trailing = { Text(fmt.money(p.amount), style = MaterialTheme.typography.titleMedium.tabular()) },
                    divider = i > 0,
                )
            }
        }
        if (active == AppSettings.ALL && byProp.size > 1) {
            SectionHeader(stringResource(R.string.byProperty))
            byProp.forEachIndexed { i, p ->
                ListRow(
                    title = propertyNameById(data.properties, p.key),
                    leading = { IconTile(Icons.Outlined.Home) },
                    trailing = { Text(fmt.money(p.amount), style = MaterialTheme.typography.titleMedium.tabular()) },
                    divider = i > 0,
                )
            }
        }

        SectionHeader(stringResource(R.string.last6Months))
        Bars(trend.map { BarValue(fmt.month(it.month, withYear = false, short = true), it.amount) }, valueLabel = { fmt.money(it) })

        SectionHeader(stringResource(R.string.recent))
        if (recent.isEmpty()) Text(stringResource(R.string.noExpenses), color = c.muted)
        recent.forEachIndexed { i, e -> ExpenseRow(e, data.stores, data.categories, i > 0) { nav.go(ExpenseDetailRoute(e.id)) } }

        SecondaryButton(stringResource(R.string.exportCSV), onClick = {
            val csv = Spending.expensesCSV(
                data.stores,
                Spending.inMonth(scoped, month),
                property = { id -> data.properties.firstOrNull { it.id == id }?.name ?: "—" },
                category = catName,
            )
            env.platform.shareText("expenses-$month.csv", "text/csv", csv)
        }, icon = Icons.Outlined.Download, modifier = Modifier.fillMaxWidth().padding(top = Space.xl))
        Text(stringResource(R.string.exportNote), style = MaterialTheme.typography.bodySmall, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

@Composable
private fun BillsSegment() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val bills = data.bills.filter { inProperty(it.propertyId, settings.activeProperty) }
    val billIds = bills.map { it.id }.toSet()
    val due = Spending.unpaidStatements(data.billStatements.filter { it.billId in billIds })
    Column {
        SectionHeader(stringResource(R.string.billsDue))
        if (due.isEmpty()) Text(stringResource(R.string.allClearBody), color = HomeTheme.colors.muted)
        due.forEachIndexed { i, s ->
            val bill = data.bills.firstOrNull { it.id == s.billId }
            val days = Dates.daysBetween(today, s.dueDate)
            ListRow(
                title = "${bill?.name.orEmpty()} · ${propertyNameById(data.properties, bill?.propertyId.orEmpty())}",
                subtitle = "${fmt.month(s.month)} · ${stringResource(R.string.dueOn, fmt.date(s.dueDate))}",
                leading = { IconTile(billIcon(bill?.kind), if (days < 0) Tone.danger else if (days <= 7) Tone.warning else Tone.neutral) },
                trailing = { Text(fmt.money(s.amount), style = MaterialTheme.typography.titleMedium.tabular()) },
                divider = i > 0,
                onClick = { nav.go(BillRoute(s.billId)) },
            )
        }
        SectionHeader(stringResource(R.string.allBills))
        bills.forEachIndexed { i, b ->
            val history = Spending.statementsFor(data.billStatements, b.id)
            val last = history.lastOrNull()
            ListRow(
                title = b.name,
                subtitle = listOfNotNull(propertyNameById(data.properties, b.propertyId), b.provider).joinToString(" · "),
                leading = { IconTile(billIcon(b.kind)) },
                trailing = last?.let { l ->
                    {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fmt.money(l.amount), style = MaterialTheme.typography.titleMedium.tabular())
                            if (Spending.isUnusual(l, history)) StatusBadge("!", Tone.danger, Icons.Outlined.Warning)
                        }
                    }
                },
                divider = i > 0,
                chevron = true,
                onClick = { nav.go(BillRoute(b.id)) },
            )
        }
        GradientButton(stringResource(R.string.addBill), onClick = { nav.go(BillNewRoute) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
    }
}

@Composable
private fun SubscriptionsSegment() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val subs = rememberStoreState().data.subscriptions
    val today = rememberToday()
    val activeSubs = subs.filter { it.active }.sortedBy { it.nextRenewal }
    val monthlyTotal = activeSubs.sumOf { Spending.monthlyCost(it) }
    Column {
        SoftCard(Modifier.padding(top = Space.lg)) {
            Text(stringResource(R.string.segSubscriptions), style = MaterialTheme.typography.labelMedium, color = HomeTheme.colors.muted)
            Text(stringResource(R.string.perMonthTotal, fmt.money(monthlyTotal)), style = MaterialTheme.typography.headlineSmall.tabular())
        }
        Column(Modifier.padding(top = Space.sm)) {
            (activeSubs + subs.filter { !it.active }).forEachIndexed { i, s ->
                val days = Dates.daysBetween(today, s.nextRenewal)
                ListRow(
                    title = s.name,
                    subtitle = "${fmt.money(s.amount)} · ${stringResource(if (s.cycle == SubscriptionCycle.monthly) R.string.monthly else R.string.yearly)}" +
                        if (s.active) "" else " · ${stringResource(R.string.pausedLabel)}",
                    leading = { IconTile(Icons.Outlined.Repeat, if (s.active && days <= 3) Tone.warning else Tone.neutral) },
                    trailing = if (s.active) ({ StatusBadge(stringResource(R.string.renewsOn, fmt.date(s.nextRenewal)), if (days <= 3) Tone.warning else Tone.neutral) }) else null,
                    divider = i > 0,
                    onClick = { nav.go(SubscriptionRoute(s.id)) },
                )
            }
        }
        GradientButton(stringResource(R.string.addSubscription), onClick = { nav.go(SubscriptionRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
    }
}

@Composable
private fun CashSegment() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    Column(Modifier.padding(top = Space.sm)) {
        data.staff.filter { it.status == StaffStatus.active }.forEachIndexed { i, s ->
            val bal = Spending.cashBalance(data.cash, s.id)
            val last = data.cash.filter { it.staffId == s.id }.maxByOrNull { it.date }
            val low = last != null && bal < 150
            ListRow(
                title = s.name,
                subtitle = last?.let { "${stringResource(cashKindLabel(it.kind))} · ${fmt.date(it.date)}" } ?: stringResource(R.string.cashNone),
                leading = { IconTile(Icons.Outlined.AccountBalanceWallet, if (low) Tone.warning else Tone.neutral) },
                trailing = {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(fmt.money(bal), style = MaterialTheme.typography.titleMedium.tabular())
                        if (low) StatusBadge(stringResource(R.string.cashLow), Tone.warning)
                    }
                },
                divider = i > 0,
                chevron = true,
                onClick = { nav.go(CashRoute(s.id)) },
            )
        }
    }
}

@Composable
private fun StoresSegment() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val stats = Spending.groupBy(Spending.counted(data.expenses)) { it.storeId }.associateBy { it.key }
    val sorted = data.stores.sortedByDescending { stats[it.id]?.amount ?: 0.0 }
    Column(Modifier.padding(top = Space.sm)) {
        sorted.forEachIndexed { i, s ->
            val st = stats[s.id]
            ListRow(
                title = s.name,
                subtitle = listOfNotNull(
                    s.defaultCategoryId?.let { id -> categoryName(data.categories.firstOrNull { it.id == id }, lang) },
                    st?.let { stringResource(R.string.storeStats, fmt.money(it.amount), fmt.number(it.count)) },
                ).joinToString(" · "),
                leading = { StoreTile(s, null) },
                divider = i > 0,
                chevron = true,
                onClick = { nav.go(StoreRoute(s.id)) },
            )
        }
        GradientButton(stringResource(R.string.newStore), onClick = { nav.go(StoreRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
    }
}

/** A staff login's own purchases and cash (web MyExpenses). */
@Composable
private fun MyExpenses() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val me = actingStaff()
    val mine = data.expenses.filter { me != null && it.paidByStaffId == me.id }.sortedByDescending { it.date }
    ListScreen(title = stringResource(R.string.myExpenses)) {
        item {
            Column {
                SoftCard(Modifier.padding(top = Space.lg)) {
                    Text(stringResource(R.string.myCash), style = MaterialTheme.typography.labelMedium, color = HomeTheme.colors.muted)
                    Text(fmt.money(me?.let { Spending.cashBalance(data.cash, it.id) } ?: 0.0), style = MaterialTheme.typography.headlineSmall.tabular())
                }
                Row(Modifier.padding(top = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    GradientButton(stringResource(R.string.logPurchase), onClick = { nav.go(ExpenseFormRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.scanReceipt), onClick = { nav.go(ScanRoute) }, icon = Icons.Outlined.QrCodeScanner, modifier = Modifier.weight(1f))
                }
                SectionHeader(stringResource(R.string.recent))
                if (mine.isEmpty()) Text(stringResource(R.string.noExpenses), color = HomeTheme.colors.muted)
                mine.forEachIndexed { i, e -> ExpenseRow(e, data.stores, data.categories, i > 0) { nav.go(ExpenseDetailRoute(e.id)) } }
            }
        }
    }
}
