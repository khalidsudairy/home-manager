package app.homemanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.StaffStatus
import app.homemanager.logic.AssetDateKind
import app.homemanager.logic.AttentionItem
import app.homemanager.logic.Attention
import app.homemanager.logic.DateAlertKind
import app.homemanager.logic.Dates
import app.homemanager.logic.Payroll
import app.homemanager.logic.Spending
import app.homemanager.logic.StaffExtras
import app.homemanager.ui.assets.assetDateText
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.householdName
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.common.staffInProperty
import app.homemanager.ui.components.AmountColumn
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.ListScreen
import app.homemanager.ui.components.OutlineCard
import app.homemanager.ui.components.PropertyMenuButton
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.Tone
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.alertKindLabel
import app.homemanager.ui.format.assetDateLabel
import app.homemanager.ui.format.categoryName
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.leaveLabel
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.navigation.AssetDetailRoute
import app.homemanager.ui.navigation.BillRoute
import app.homemanager.ui.navigation.CalendarRoute
import app.homemanager.ui.navigation.ExpenseDetailRoute
import app.homemanager.ui.navigation.ExpenseFormRoute
import app.homemanager.ui.navigation.JobDetailRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.MaintenanceRoute
import app.homemanager.ui.navigation.ReportRoute
import app.homemanager.ui.navigation.ScanRoute
import app.homemanager.ui.navigation.ShoppingRoute
import app.homemanager.ui.navigation.SubscriptionRoute
import app.homemanager.ui.navigation.Tab
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.staff.TaskList
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.Tokens
import app.homemanager.ui.theme.tabular
import java.time.LocalTime
import kotlin.math.roundToInt

/** A "Needs attention" card (DESIGN.md "Photo card"). */
private data class AttentionCard(
    val key: String,
    val title: String,
    val line: String,
    val badge: String,
    val tone: Tone,
    val icon: ImageVector,
    val hue: Int,
    val onClick: () -> Unit,
)

@Composable
private fun greeting(): String {
    val hour = remember { LocalTime.now().hour }
    return stringResource(
        when {
            hour < 12 -> R.string.greetMorning
            hour < 17 -> R.string.greetAfternoon
            else -> R.string.greetEvening
        },
    )
}

/** Home (web (tabs)/index.tsx): Admins get "Needs attention" and this month; staff their day. */
@Composable
fun HomeScreen() {
    if (rememberIsAdmin()) AdminHome() else StaffHome()
}

private fun neutralIfGood(t: Tone) = if (t == Tone.success || t == Tone.accent) Tone.neutral else t

/** The web's card for each attention item, in the order logic/Attention.kt sorts them. */
@Composable
private fun cardFor(item: AttentionItem): AttentionCard {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val thisMonth = Dates.monthKeyOf(today)
    val nameOf = { id: String -> data.staff.firstOrNull { it.id == id }?.name.orEmpty() }
    return when (item) {
        is AttentionItem.Salary -> {
            val g = item.group
            val first = g.months.first()
            AttentionCard(
                item.key,
                nameOf(g.staffId),
                if (g.months.size == 1) {
                    "${stringResource(R.string.alertSalary, fmt.month(first, withYear = first.take(4) != thisMonth.take(4)))} · ${fmt.money(g.amount)}"
                } else {
                    "${plural(R.plurals.monthsUnpaid, g.months.size)} · ${fmt.money(g.amount)}"
                },
                stringResource(R.string.unpaid),
                Tone.danger,
                Icons.Outlined.AccountBalanceWallet,
                3,
            ) { nav.openStaff(g.staffId) }
        }
        is AttentionItem.StaffDate -> {
            val a = item.alert
            AttentionCard(
                item.key,
                nameOf(a.staffId),
                stringResource(alertKindLabel(a.kind)),
                expiryText(a.days, a.date, contract = a.kind == DateAlertKind.contract),
                neutralIfGood(toneForDays(a.days)),
                when (a.kind) {
                    DateAlertKind.iqama -> Icons.Outlined.Badge
                    DateAlertKind.passport -> Icons.Outlined.Flight
                    DateAlertKind.contract -> Icons.Outlined.Description
                },
                0,
            ) { nav.openStaff(a.staffId) }
        }
        is AttentionItem.Job -> AttentionCard(
            item.key,
            item.job.title,
            stringResource(R.string.alertMaintenance),
            dueText(item.days),
            if (item.overdue) Tone.danger else Tone.warning,
            Icons.Outlined.Build,
            6,
        ) { nav.go(JobDetailRoute(item.job.id)) }
        is AttentionItem.BillDue -> AttentionCard(
            item.key,
            stringResource(R.string.alertBill, item.bill?.name.orEmpty()),
            "${fmt.money(item.statement.amount)} · ${stringResource(R.string.dueOn, fmt.date(item.statement.dueDate))}",
            if (item.days < 0) plural(R.plurals.overdueDays, -item.days) else plural(R.plurals.dueInDays, maxOf(item.days, 1)),
            if (item.days < 0) Tone.danger else Tone.warning,
            Icons.Outlined.Bolt,
            5,
        ) { nav.go(BillRoute(item.statement.billId)) }
        is AttentionItem.SubscriptionRenews -> AttentionCard(
            item.key,
            item.subscription.name,
            "${stringResource(R.string.alertSubscription)} · ${fmt.money(item.subscription.amount)}",
            stringResource(R.string.renewsOn, fmt.date(item.subscription.nextRenewal)),
            Tone.neutral,
            Icons.Outlined.Repeat,
            4,
        ) { nav.go(SubscriptionRoute(item.subscription.id)) }
        is AttentionItem.AssetDue -> AttentionCard(
            item.key,
            item.assetName,
            stringResource(assetDateLabel(item.date.kind)),
            assetDateText(item.date.kind, item.date.days, item.date.date),
            neutralIfGood(toneForDays(item.date.days)),
            when (item.date.kind) {
                AssetDateKind.warranty -> Icons.Outlined.Shield
                AssetDateKind.oil -> Icons.Outlined.WaterDrop
                else -> Icons.Outlined.DirectionsCar
            },
            1,
        ) { nav.go(AssetDetailRoute(item.assetId)) }
        is AttentionItem.PendingExpenses -> AttentionCard(
            item.key,
            stringResource(R.string.tabExpenses),
            item.items.first().paidByName,
            plural(R.plurals.pendingApprovals, item.items.size),
            Tone.warning,
            Icons.AutoMirrored.Outlined.ReceiptLong,
            7,
        ) { nav.go(ExpenseDetailRoute(item.items.first().id)) }
        is AttentionItem.Reports -> AttentionCard(
            item.key,
            item.items.first().description,
            stringResource(R.string.reportedBy, item.items.first().reportedByName),
            plural(R.plurals.reportsWaiting, item.items.size),
            Tone.warning,
            Icons.Outlined.Warning,
            2,
        ) { nav.go(MaintenanceRoute("reports")) }
        is AttentionItem.LowStock -> AttentionCard(
            item.key,
            stringResource(R.string.shoppingAndStock),
            item.items.take(3).joinToString(", ") { it.name },
            plural(R.plurals.alertLowStock, item.items.size),
            Tone.neutral,
            Icons.Outlined.ShoppingCart,
            6,
        ) { nav.go(ShoppingRoute) }
        is AttentionItem.LeaveOverlap -> AttentionCard(
            item.key,
            "${nameOf(item.overlap.a.staffId)} · ${nameOf(item.overlap.b.staffId)}",
            "${fmt.date(item.overlap.start)} – ${fmt.date(item.overlap.end)}",
            stringResource(R.string.alertOverlap),
            Tone.warning,
            Icons.Outlined.CalendarMonth,
            4,
        ) { nav.go(CalendarRoute) }
    }
}

@Composable
private fun AdminHome() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val active = settings.activeProperty
    val today = rememberToday()
    val thisMonth = Dates.monthKeyOf(today)
    val items = remember(data, today, active) { Attention.build(data, today, active) }
    val cards = items.map { cardFor(it) }

    val staffHere = data.staff.filter { it.status == StaffStatus.active && staffInProperty(it, active) }
    val payroll = staffHere.sumOf { Payroll.salaryForMonth(it, thisMonth) }
    val paidCount = staffHere.count { Payroll.isMonthPaid(it, data.payments, thisMonth) }
    val loans = staffHere.sumOf { Payroll.totalLoanBalance(data.loans, data.payments, it.id) }
    val scoped = data.expenses.filter { inProperty(it.propertyId, active) }
    val spent = Spending.total(Spending.counted(Spending.inMonth(scoped, thisMonth)))
    val atRisk = Spending.budgetStatus(data.budgets, scoped, thisMonth).filter { it.level != Spending.BudgetLevel.ok }
    val offToday = staffHere.filter { StaffExtras.onLeave(data.leaves, it.id, today) != null }

    ListScreen(
        title = householdName(),
        actions = {
            PropertyMenuButton()
            IconButton(onClick = { nav.switchTab(Tab.more) }) { Icon(Icons.Outlined.AccountCircle, contentDescription = stringResource(R.string.tabMore)) }
        },
    ) {
        item { Text(greeting(), color = HomeTheme.colors.muted, style = MaterialTheme.typography.bodyLarge) }
        item { SectionHeader(stringResource(R.string.needsAttention)) }
        if (cards.isEmpty()) {
            item {
                OutlineCard {
                    ListRow(
                        title = stringResource(R.string.allClearTitle),
                        subtitle = stringResource(R.string.allClearBody),
                        leading = { IconTile(Icons.Outlined.CheckCircle, tone = Tone.success) },
                    )
                }
            }
        } else {
            item {
                LazyRow(
                    // Cards run to the screen edge, like the web carousel.
                    modifier = Modifier.layout { measurable, constraints ->
                        val extra = Space.screen.roundToPx() * 2
                        val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
                    },
                    contentPadding = PaddingValues(horizontal = Space.screen),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(cards, key = { it.key }) { card -> AttentionCardView(card) }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.thisMonth)) }
        item {
            ListRow(
                title = stringResource(R.string.spendingThisMonth),
                subtitle = if (atRisk.isNotEmpty()) {
                    atRisk.joinToString(" · ") { b -> "${categoryName(data.categories.firstOrNull { it.id == b.budget.categoryId }, settings.lang)} ${(b.fraction * 100).roundToInt()}%" }
                } else {
                    fmt.month(thisMonth)
                },
                leading = { IconTile(Icons.AutoMirrored.Outlined.ReceiptLong) },
                trailing = { AmountColumn(fmt.money(spent)) },
                onClick = { nav.switchTab(Tab.expenses) },
            )
        }
        item {
            ListRow(
                title = stringResource(R.string.payrollThisMonth),
                leading = { IconTile(Icons.Outlined.AccountBalanceWallet) },
                trailing = { AmountColumn(fmt.money(payroll)) },
                divider = true,
                onClick = { nav.switchTab(Tab.staff) },
            )
        }
        item {
            ListRow(
                title = stringResource(R.string.salariesPaid),
                leading = { IconTile(Icons.Outlined.Check) },
                trailing = { StatusBadge(stringResource(R.string.paidOfTotal, fmt.number(paidCount), fmt.number(staffHere.size)), if (paidCount == staffHere.size) Tone.success else Tone.warning) },
                divider = true,
                onClick = { nav.switchTab(Tab.staff) },
            )
        }
        item {
            ListRow(
                title = stringResource(R.string.loansOutstanding),
                leading = { IconTile(Icons.Outlined.Savings) },
                trailing = { AmountColumn(fmt.money(loans)) },
                divider = true,
                onClick = { nav.switchTab(Tab.staff) },
            )
        }
        if (offToday.isNotEmpty()) {
            item {
                ListRow(
                    title = stringResource(R.string.onLeaveToday),
                    subtitle = offToday.joinToString(", ") { it.name },
                    leading = { IconTile(Icons.Outlined.FlightTakeoff) },
                    divider = true,
                    chevron = true,
                    onClick = { nav.go(CalendarRoute) },
                )
            }
        }

        item { SectionHeader(stringResource(R.string.quickActions)) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                QuickAction(Icons.Outlined.Add, stringResource(R.string.addExpense)) { nav.go(ExpenseFormRoute()) }
                QuickAction(Icons.Outlined.QrCodeScanner, stringResource(R.string.scanReceipt)) { nav.go(ScanRoute) }
                QuickAction(Icons.Outlined.Warning, stringResource(R.string.reportProblem)) { nav.go(ReportRoute()) }
                QuickAction(Icons.Outlined.ShoppingCart, stringResource(R.string.segShopping)) { nav.go(ShoppingRoute) }
            }
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(52.dp)) { Icon(icon, contentDescription = label) }
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** A staff login's home (web StaffHome): today's tasks, cash, quick actions, upcoming leave. */
@Composable
private fun StaffHome() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val me = actingStaff()
    val mine = if (me != null) StaffExtras.tasksForDay(data.tasks, today, me.id) else emptyList()
    val myLeave = data.leaves.filter { me != null && it.staffId == me.id && it.end >= today }.sortedBy { it.start }
    ListScreen(title = stringResource(R.string.staffHello, me?.name?.split(" ")?.firstOrNull().orEmpty())) {
        item { Text(greeting(), color = HomeTheme.colors.muted, style = MaterialTheme.typography.bodyLarge) }
        item {
            Column {
                SectionHeader(stringResource(R.string.myTasks))
                TaskList(mine)
                SoftCard(Modifier.padding(top = Space.xl), onClick = { nav.switchTab(Tab.expenses) }) {
                    Text(stringResource(R.string.myCash), style = MaterialTheme.typography.labelMedium, color = HomeTheme.colors.muted)
                    Text(fmt.money(me?.let { Spending.cashBalance(data.cash, it.id) } ?: 0.0), style = MaterialTheme.typography.headlineSmall.tabular())
                }
                SectionHeader(stringResource(R.string.quickActions))
                ListRow(title = stringResource(R.string.logPurchase), leading = { IconTile(Icons.AutoMirrored.Outlined.ReceiptLong) }, chevron = true, onClick = { nav.go(ExpenseFormRoute()) })
                ListRow(title = stringResource(R.string.reportProblem), leading = { IconTile(Icons.Outlined.Warning) }, chevron = true, divider = true, onClick = { nav.go(ReportRoute()) })
                ListRow(title = stringResource(R.string.segShopping), leading = { IconTile(Icons.Outlined.ShoppingCart) }, chevron = true, divider = true, onClick = { nav.switchTab(Tab.shopping) })
                if (myLeave.isNotEmpty()) {
                    SectionHeader(stringResource(R.string.upcomingLeave))
                    myLeave.forEachIndexed { i, l ->
                        ListRow(
                            title = stringResource(leaveLabel(l.type)),
                            subtitle = "${fmt.date(l.start)} – ${fmt.date(l.end)}",
                            leading = { IconTile(Icons.Outlined.FlightTakeoff) },
                            divider = i > 0,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttentionCardView(card: AttentionCard) {
    val (top, bottom) = Tokens.gradient(card.hue)
    val toneColor = when (card.tone) {
        Tone.danger -> Color(0xFFC62F2F)
        Tone.warning -> Color(0xFF9A5800)
        else -> HomeTheme.colors.badgeInk
    }
    Column(Modifier.width(230.dp).clip(RoundedCornerShape(Radius.photo)).clickable(onClick = card.onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(Radius.photo))
                .background(Brush.linearGradient(listOf(top, bottom))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(card.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(52.dp))
            Text(
                card.badge,
                style = MaterialTheme.typography.labelMedium,
                color = toneColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(HomeTheme.colors.badge)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Text(card.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.sm))
        Text(card.line, style = MaterialTheme.typography.bodyMedium, color = HomeTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
