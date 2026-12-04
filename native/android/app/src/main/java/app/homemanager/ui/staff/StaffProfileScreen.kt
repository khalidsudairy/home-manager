package app.homemanager.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffStatus
import app.homemanager.logic.Dates
import app.homemanager.logic.Nationalities
import app.homemanager.logic.Payroll
import app.homemanager.data.settings.Lang
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.durationText
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.format.roleLabel
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.StaffFormRoute
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.staff.sheets.StaffSheet
import app.homemanager.ui.staff.sheets.StaffSheetHost
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.Tokens
import app.homemanager.ui.theme.tabular

enum class ProfileSegment { pay, raises, loans, benefits, leave, tasks, papers }

/** Staff profile (port of staff/[id]/index.tsx): hero, stat strip, tabs, bottom "Mark paid" bar. */
@Composable
fun StaffProfileScreen(staffId: String, showBack: Boolean, onBack: () -> Unit) {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val staff = data.staff.firstOrNull { it.id == staffId }
    if (staff == null) {
        EmptyState(Icons.Outlined.PersonOff, stringResource(R.string.itemRemoved))
        return
    }
    val today = rememberToday()
    val thisMonth = Dates.monthKeyOf(today)
    var segment by rememberSaveable(staffId) { mutableStateOf(ProfileSegment.pay) }
    var sheet by remember { mutableStateOf<StaffSheet?>(null) }
    val unpaid = Payroll.unpaidMonths(staff, data.payments, today)
    val firstUnpaid = unpaid.firstOrNull()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            BottomActionBar {
                if (firstUnpaid != null) {
                    Column(Modifier.weight(1f)) {
                        Text(fmt.money(Payroll.monthBreakdown(staff, firstUnpaid, data.staffData).net), style = MaterialTheme.typography.titleMedium.tabular())
                        Text(
                            stringResource(R.string.salaryFor, fmt.month(firstUnpaid)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HomeTheme.colors.muted,
                            textDecoration = TextDecoration.Underline,
                            maxLines = 1,
                        )
                    }
                    GradientButton(stringResource(R.string.markPaid), onClick = { sheet = StaffSheet.Pay(firstUnpaid) })
                } else {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(if (staff.status == StaffStatus.active) R.string.allPaid else R.string.status_left),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (staff.status == StaffStatus.active) {
                            Text(
                                stringResource(R.string.nextSalary, fmt.month(Dates.addMonths(thisMonth, 1))),
                                style = MaterialTheme.typography.bodyMedium,
                                color = HomeTheme.colors.muted,
                            )
                        }
                    }
                    SecondaryButton(stringResource(R.string.editProfile), onClick = { nav.go(StaffFormRoute(staff.id)) }, icon = Icons.Outlined.Edit)
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                item { Hero(staff, showBack, onBack, onEdit = { nav.go(StaffFormRoute(staff.id)) }) }
                item { Header(staff, today) }
                item {
                    StatStrip(
                        listOf(
                            Stat(stringResource(R.string.monthlySalary), fmt.money(Payroll.salaryForMonth(staff, thisMonth))),
                            Stat(stringResource(R.string.paidInYear, Dates.yearOf(thisMonth).toString()), fmt.money(Payroll.paidInYear(data.payments, staff.id, Dates.yearOf(thisMonth)))),
                            Payroll.totalLoanBalance(data.loans, data.payments, staff.id).let {
                                Stat(stringResource(R.string.loanBalance), fmt.money(it), if (it > 0) Tone.danger else null)
                            },
                        ),
                        modifier = Modifier.padding(horizontal = Space.screen, vertical = Space.lg),
                    )
                }
                item { Segments(segment) { segment = it } }
                item {
                    Column(Modifier.padding(horizontal = Space.screen).padding(bottom = Space.xxl)) {
                        when (segment) {
                            ProfileSegment.pay -> PayTab(staff, onMonth = { sheet = StaffSheet.Pay(it) })
                            ProfileSegment.raises -> RaisesTab(staff, onAdd = { sheet = StaffSheet.Raise })
                            ProfileSegment.loans -> LoansTab(staff, onLoan = { sheet = StaffSheet.Loan }, onDeduction = { sheet = StaffSheet.Deduction })
                            ProfileSegment.benefits -> BenefitsTab(staff, onAdd = { sheet = StaffSheet.Benefit })
                            ProfileSegment.leave -> LeaveTab(staff)
                            ProfileSegment.tasks -> TasksTab(staff)
                            ProfileSegment.papers -> PapersTab(staff, onExtend = { sheet = StaffSheet.Extend })
                        }
                    }
                }
            }
        }
    }
    sheet?.let { StaffSheetHost(staff, it, onDismiss = { sheet = null }) }
}

@Composable
private fun Hero(staff: Staff, showBack: Boolean, onBack: () -> Unit, onEdit: () -> Unit) {
    val (top, bottom) = Tokens.gradient(staff.hue)
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(top, bottom)))
            .statusBarsPadding()
            .height(230.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
            if (showBack) FloatButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
            Spacer(Modifier.weight(1f))
            FloatButton(Icons.Outlined.Edit, stringResource(R.string.editProfile), onEdit)
        }
        StaffAvatar(
            staff,
            size = 96.dp,
            modifier = Modifier.align(Alignment.Center).padding(bottom = 22.dp).border(3.dp, Color.White.copy(alpha = 0.7f), CircleShape),
        )
    }
}

/** Round white button over a photo (DESIGN.md). */
@Composable
private fun FloatButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF222222)),
    ) { Icon(icon, contentDescription = label) }
}

@Composable
private fun Header(staff: Staff, today: String) {
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val mainTag = stringResource(R.string.mainTag)
    val names = staff.propertyIds.map { id -> id to propertyNameById(data.properties, id) }
    val places = names.joinToString(" · ") { (id, name) ->
        if (id == staff.mainPropertyId && staff.propertyIds.size > 1) "$name ($mainTag)" else name
    }
    val serviceEnd = if (staff.status == StaffStatus.left && staff.endDate != null) staff.endDate else today
    Column(
        Modifier
            .offset(y = (-22).dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 22.dp, start = Space.screen, end = Space.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(staff.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text("${stringResource(roleLabel(staff.role))} · ${Nationalities.label(staff.nationality, rememberSettings().lang == Lang.ar)}", color = HomeTheme.colors.muted, textAlign = TextAlign.Center)
        Text(stringResource(R.string.worksAt, places), color = HomeTheme.colors.muted, textAlign = TextAlign.Center)
        StatusBadge(
            if (staff.status == StaffStatus.active) {
                stringResource(R.string.serviceLength, durationText(Dates.lengthOfService(staff.startDate, serviceEnd)))
            } else {
                "${stringResource(R.string.status_left)} · ${staff.endDate?.let { fmt.date(it) }.orEmpty()}"
            },
            icon = Icons.Outlined.Schedule,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun Segments(selected: ProfileSegment, onSelect: (ProfileSegment) -> Unit) {
    val tabs = listOf(
        Triple(ProfileSegment.pay, R.string.segPay, Icons.Outlined.AccountBalanceWallet),
        Triple(ProfileSegment.raises, R.string.segRaises, Icons.AutoMirrored.Outlined.TrendingUp),
        Triple(ProfileSegment.loans, R.string.segLoans, Icons.Outlined.Savings),
        Triple(ProfileSegment.benefits, R.string.segBenefits, Icons.Outlined.CardGiftcard),
        Triple(ProfileSegment.leave, R.string.segLeave, Icons.Outlined.FlightTakeoff),
        Triple(ProfileSegment.tasks, R.string.segTasks, Icons.AutoMirrored.Outlined.Assignment),
        Triple(ProfileSegment.papers, R.string.segPapers, Icons.Outlined.Description),
    )
    PrimaryScrollableTabRow(
        selectedTabIndex = tabs.indexOfFirst { it.first == selected },
        edgePadding = Space.screen,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        for ((value, label, icon) in tabs) {
            Tab(
                selected = value == selected,
                onClick = { onSelect(value) },
                text = { Text(stringResource(label)) },
                icon = { Icon(icon, contentDescription = null) },
                selectedContentColor = HomeTheme.colors.ink,
                unselectedContentColor = HomeTheme.colors.muted,
            )
        }
    }
}

/** Months worked, newest year first (for the Pay tab year chips). */
internal fun yearsOf(months: List<MonthKey>): List<Int> = months.map { Dates.yearOf(it) }.distinct().sortedDescending()
