package app.homemanager.ui.staff

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.R
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffStatus
import app.homemanager.logic.Alert
import app.homemanager.logic.DateAlertKind
import app.homemanager.logic.Dates
import app.homemanager.logic.Payroll
import app.homemanager.ui.common.staffInProperty
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.alertKindLabel
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.format.roleLabel
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.StaffFormRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.Space

/** Staff list with payroll summary and alert badges (port of (tabs)/staff.tsx). */
@Composable
fun StaffListScreen(selectedId: String?, onOpen: (String) -> Unit) {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val active = rememberSettings().activeProperty
    val today = rememberToday()
    val thisMonth = Dates.monthKeyOf(today)

    val inView = data.staff.filter { staffInProperty(it, active) }
    val working = inView.filter { it.status == StaffStatus.active }.sortedBy { it.name.lowercase() }
    val former = inView.filter { it.status == StaffStatus.left }
    val alerts = Payroll.buildAlerts(data.staffData, today) { staffInProperty(it, active) }
    val payroll = working.sumOf { Payroll.salaryForMonth(it, thisMonth) }
    val unpaid = working.count { !Payroll.isMonthPaid(it, data.payments, thisMonth) }

    ListScreen(
        title = stringResource(R.string.staffTitle),
        actions = { PropertyMenuButton() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.addStaff)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { nav.go(StaffFormRoute()) },
            )
        },
    ) {
        if (working.isNotEmpty()) {
            item {
                StatStrip(
                    listOf(
                        Stat(stringResource(R.string.monthlyPayroll), fmt.money(payroll)),
                        Stat(stringResource(R.string.staffCount), fmt.number(working.size)),
                        Stat(
                            "${stringResource(R.string.unpaidThisMonth)} · ${fmt.month(thisMonth, short = true)}",
                            fmt.number(unpaid),
                            if (unpaid > 0) Tone.danger else Tone.success,
                        ),
                    ),
                    modifier = Modifier.padding(top = Space.sm, bottom = Space.sm),
                )
            }
        } else {
            item {
                EmptyState(
                    icon = Icons.Outlined.Groups,
                    title = stringResource(R.string.noStaffTitle),
                    body = stringResource(R.string.noStaffBody),
                    action = { GradientButton(stringResource(R.string.addStaff), onClick = { nav.go(StaffFormRoute()) }, icon = Icons.Outlined.Add) },
                )
            }
        }
        items(working.size, key = { working[it].id }) { i ->
            StaffRow(working[i], i > 0, alerts.filter { it.staffId == working[i].id }, selectedId == working[i].id, onOpen)
        }
        if (former.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.formerStaff)) }
            items(former.size, key = { former[it].id }) { i -> StaffRow(former[i], i > 0, emptyList(), selectedId == former[i].id, onOpen) }
        }
    }
}

@Composable
private fun StaffRow(s: Staff, divider: Boolean, alerts: List<Alert>, selected: Boolean, onOpen: (String) -> Unit) {
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val thisMonth = Dates.monthKeyOf(rememberToday())
    val places = fmt.listJoin(s.propertyIds.map { propertyNameById(data.properties, it) })
    ListRow(
        title = s.name,
        subtitle = "${stringResource(roleLabel(s.role))} · $places",
        leading = { StaffAvatar(s, 52.dp) },
        trailing = { AmountColumn(fmt.money(Payroll.salaryForMonth(s, thisMonth)), stringResource(R.string.perMonth)) },
        below = if (alerts.isEmpty()) null else {
            {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    // Unpaid months collapse into one badge, then the nearest paper date (web badgesFor).
                    val salary = Payroll.groupSalaryAlerts(alerts).firstOrNull()
                    val shown = (listOfNotNull(alerts.firstOrNull { it is Alert.Salary }) + alerts.filter { it !is Alert.Salary }).take(2)
                    for (a in shown) {
                        when (a) {
                            is Alert.Salary -> StatusBadge(
                                if (salary != null && salary.months.size > 1) {
                                    plural(R.plurals.monthsUnpaid, salary.months.size)
                                } else {
                                    "${fmt.month(a.month, short = true)} · ${stringResource(R.string.unpaid)}"
                                },
                                Tone.danger,
                            )
                            is Alert.Dated -> StatusBadge(
                                "${stringResource(alertKindLabel(a.kind))} · ${expiryText(a.days, a.date, a.kind == DateAlertKind.contract)}",
                                toneForDays(a.days),
                            )
                        }
                    }
                }
            }
        },
        divider = divider,
        modifier = if (selected) Modifier.background(HomeTheme.colors.soft) else Modifier,
        onClick = { onOpen(s.id) },
    )
}
