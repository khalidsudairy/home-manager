package app.homemanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.StaffStatus
import app.homemanager.logic.Alert
import app.homemanager.logic.DateAlertKind
import app.homemanager.logic.Dates
import app.homemanager.logic.ExpenseLogic
import app.homemanager.logic.InventoryLogic
import app.homemanager.logic.MaintenanceLogic
import app.homemanager.logic.Payroll
import app.homemanager.ui.common.householdName
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.common.staffInProperty
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.alertKindLabel
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.MaintenanceRoute
import app.homemanager.ui.navigation.ShoppingRoute
import app.homemanager.ui.navigation.Tab
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.Tokens
import java.time.LocalTime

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
fun HomeScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val active = rememberSettings().activeProperty
    val isAdmin = rememberIsAdmin()
    val today = rememberToday()
    val thisMonth = Dates.monthKeyOf(today)

    val visible = data.staff.filter { it.status == StaffStatus.active && staffInProperty(it, active) }
    val alerts = if (isAdmin) Payroll.buildAlerts(data.staffData, today) { staffInProperty(it, active) } else emptyList()
    val nameOf = { id: String -> data.staff.firstOrNull { it.id == id }?.name.orEmpty() }

    val cards = ArrayList<AttentionCard>()
    for (a in alerts) {
        when (a) {
            is Alert.Salary -> cards.add(
                AttentionCard(
                    key = "salary-${a.staffId}-${a.month}",
                    title = nameOf(a.staffId),
                    line = "${stringResource(R.string.alertSalary, fmt.month(a.month, withYear = Dates.yearOf(a.month) != Dates.yearOf(thisMonth)))} · ${fmt.money(a.amount)}",
                    badge = stringResource(R.string.unpaid),
                    tone = Tone.danger,
                    icon = Icons.Outlined.AccountBalanceWallet,
                    hue = 3,
                    onClick = { nav.openStaff(a.staffId) },
                ),
            )
            is Alert.Dated -> cards.add(
                AttentionCard(
                    key = "${a.kind}-${a.staffId}",
                    title = nameOf(a.staffId),
                    line = stringResource(alertKindLabel(a.kind)),
                    badge = expiryText(a.days, a.date, contract = a.kind == DateAlertKind.contract),
                    tone = toneForDays(a.days),
                    icon = when (a.kind) {
                        DateAlertKind.iqama -> Icons.Outlined.Badge
                        DateAlertKind.passport -> Icons.Outlined.Flight
                        DateAlertKind.contract -> Icons.Outlined.Description
                    },
                    hue = when (a.kind) {
                        DateAlertKind.iqama -> 0
                        DateAlertKind.passport -> 4
                        DateAlertKind.contract -> 1
                    },
                    onClick = { nav.openStaff(a.staffId) },
                ),
            )
        }
    }
    // Maintenance due within a week, and low stock.
    for (job in MaintenanceLogic.upcoming(data.jobs.filter { inProperty(it.propertyId, active) })) {
        val due = job.nextDue ?: continue
        val days = Dates.daysBetween(today, due)
        if (days > 7 || !isAdmin) continue
        cards.add(
            AttentionCard(
                key = "job-${job.id}",
                title = job.title,
                line = stringResource(R.string.alertMaintenance),
                badge = dueText(days),
                tone = if (days < 0) Tone.danger else Tone.warning,
                icon = Icons.Outlined.Build,
                hue = 6,
                onClick = { nav.go(MaintenanceRoute) },
            ),
        )
    }
    val low = data.inventory.filter { inProperty(it.propertyId, active) && InventoryLogic.isLow(it) }
    if (low.isNotEmpty()) {
        cards.add(
            AttentionCard(
                key = "low-stock",
                title = stringResource(R.string.shoppingAndStock),
                line = low.take(3).joinToString(", ") { it.name },
                badge = plural(R.plurals.alertLowStock, low.size),
                tone = Tone.warning,
                icon = Icons.Outlined.ShoppingCart,
                hue = 5,
                onClick = { if (isAdmin) nav.go(ShoppingRoute) else nav.switchTab(Tab.shopping) },
            ),
        )
    }

    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> R.string.greetMorning
            hour < 17 -> R.string.greetAfternoon
            else -> R.string.greetEvening
        }
    }

    ListScreen(
        title = householdName(),
        actions = {
            PropertyMenuButton()
            IconButton(onClick = { nav.switchTab(Tab.more) }) {
                Icon(Icons.Outlined.AccountCircle, contentDescription = stringResource(R.string.tabProfile))
            }
        },
    ) {
        item { Text(stringResource(greeting), color = HomeTheme.colors.muted, style = MaterialTheme.typography.bodyLarge) }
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

        if (isAdmin) {
            val payroll = visible.sumOf { Payroll.salaryForMonth(it, thisMonth) }
            val paidCount = visible.count { Payroll.paymentFor(data.payments, it.id, thisMonth) != null }
            val loans = visible.sumOf { Payroll.totalLoanBalance(data.loans, data.payments, it.id) }
            item { SectionHeader(stringResource(R.string.thisMonth), action = stringResource(R.string.seeAll), onAction = { nav.switchTab(Tab.staff) }) }
            item {
                ListRow(
                    title = stringResource(R.string.payrollThisMonth),
                    subtitle = fmt.month(thisMonth),
                    leading = { IconTile(Icons.Outlined.AccountBalanceWallet) },
                    trailing = { AmountColumn(fmt.money(payroll)) },
                    onClick = { nav.switchTab(Tab.staff) },
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.salariesPaid),
                    leading = { IconTile(Icons.Outlined.Check) },
                    trailing = {
                        StatusBadge(
                            stringResource(R.string.paidOfTotal, fmt.number(paidCount), fmt.number(visible.size)),
                            tone = if (paidCount == visible.size) Tone.success else Tone.warning,
                        )
                    },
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
        }
        val spent = ExpenseLogic.totalForMonth(data.expenses.filter { inProperty(it.propertyId, active) }, thisMonth)
        item {
            if (!isAdmin) SectionHeader(stringResource(R.string.thisMonth))
            ListRow(
                title = stringResource(R.string.spendingThisMonth),
                subtitle = fmt.month(thisMonth),
                leading = { IconTile(Icons.AutoMirrored.Outlined.ReceiptLong) },
                trailing = { AmountColumn(fmt.money(spent)) },
                divider = isAdmin,
                onClick = { nav.switchTab(Tab.expenses) },
            )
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
