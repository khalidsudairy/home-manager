package app.homemanager.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffStatus
import app.homemanager.logic.Dates
import app.homemanager.logic.Payroll
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.benefitLabel
import app.homemanager.ui.format.docLabel
import app.homemanager.ui.format.expiryText
import app.homemanager.ui.format.payMethodLabel
import app.homemanager.ui.format.toneForDays
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space

/* ---------- Pay ---------- */

@Composable
fun PayTab(staff: Staff, onMonth: (String) -> Unit) {
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val months = Payroll.employedMonths(staff, today)
    val years = yearsOf(months)
    var year by remember(staff.id) { mutableIntStateOf(years.firstOrNull() ?: Dates.yearOf(today)) }
    val shown = months.filter { Dates.yearOf(it) == year }.reversed()

    Column(Modifier.padding(top = Space.lg)) {
        ChoiceChips(null, years.map { Choice(it, it.toString()) }, year) { year = it }
        shown.forEachIndexed { i, m ->
            val payment = Payroll.paymentFor(data.payments, staff.id, m)
            val b = Payroll.monthBreakdown(staff, m, data.staffData)
            val minus = b.deductions + b.loanInstallments
            val subtitle = when {
                payment != null -> "${stringResource(R.string.paidOn, fmt.date(payment.paidOn))} · ${stringResource(payMethodLabel(payment.method))}"
                minus > 0 -> stringResource(R.string.netBreakdown, fmt.money(b.gross), fmt.money(minus))
                else -> stringResource(R.string.unpaid)
            }
            ListRow(
                title = fmt.month(m, withYear = false),
                subtitle = subtitle,
                divider = i > 0,
                onClick = { onMonth(m) },
                trailing = {
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AmountColumn(fmt.money(payment?.amount ?: b.net))
                        if (payment != null) {
                            StatusBadge(stringResource(R.string.paid), Tone.success, Icons.Outlined.Check)
                        } else {
                            StatusBadge(stringResource(R.string.unpaid), Tone.danger)
                        }
                    }
                },
            )
        }
        val paidAll = Payroll.paidAllTime(data.payments, staff.id)
        SectionHeader(stringResource(R.string.totalCost))
        ListRow(
            title = stringResource(R.string.paidInYear, year.toString()),
            leading = { IconTile(Icons.Outlined.CalendarMonth) },
            trailing = { AmountColumn(fmt.money(Payroll.paidInYear(data.payments, staff.id, year))) },
        )
        ListRow(
            title = stringResource(R.string.paidSince, fmt.date(staff.startDate)),
            leading = { IconTile(Icons.Outlined.AccountBalanceWallet) },
            trailing = { AmountColumn(fmt.money(paidAll)) },
            divider = true,
        )
        ListRow(
            title = stringResource(R.string.totalCost),
            leading = { IconTile(Icons.Outlined.CardGiftcard) },
            trailing = { AmountColumn(fmt.money(paidAll + Payroll.benefitsTotal(data.benefits, staff.id))) },
            divider = true,
        )
    }
}

/* ---------- Raises ---------- */

@Composable
fun RaisesTab(staff: Staff, onAdd: () -> Unit) {
    val fmt = LocalFmt.current
    val today = rememberToday()
    val levels = Payroll.sortedLevels(staff)
    val from = Dates.monthKeyOf(staff.startDate)
    val to = Dates.monthKeyOf(today).let { if (it < from) from else it }
    Column {
        SectionHeader(stringResource(R.string.salaryOverYears))
        SalaryChart(levels, from, to)
        val reversed = levels.reversed()
        reversed.forEachIndexed { i, level ->
            val prev = reversed.getOrNull(i + 1)
            ListRow(
                title = "${fmt.money(level.amount)} ${stringResource(R.string.perMonth)}",
                subtitle = listOfNotNull(fmt.month(level.effectiveMonth), level.note).joinToString(" · "),
                leading = { IconTile(if (prev != null) RaiseIcon else Icons.Outlined.Flag, tone = if (prev != null) Tone.accent else Tone.neutral) },
                trailing = {
                    if (prev != null && prev.amount > 0) {
                        StatusBadge(fmt.percent((level.amount - prev.amount) / prev.amount), Tone.success)
                    } else {
                        StatusBadge(stringResource(R.string.startingSalary))
                    }
                },
                divider = i > 0,
            )
        }
        if (staff.status == StaffStatus.active) {
            GradientButton(stringResource(R.string.addRaise), onClick = onAdd, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
        }
    }
}

/* ---------- Loans and deductions ---------- */

@Composable
fun LoansTab(staff: Staff, onLoan: () -> Unit, onDeduction: () -> Unit) {
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val loans = data.loans.filter { it.staffId == staff.id }.sortedByDescending { it.date }
    val deductions = Payroll.deductionsFor(data.deductions, staff.id)
    Column {
        SectionHeader(stringResource(R.string.loansTitle))
        if (loans.isEmpty()) {
            Text(stringResource(R.string.noLoans), color = HomeTheme.colors.muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            for (loan in loans) {
                val repaid = Payroll.loanRepaid(loan, data.payments)
                val left = Payroll.loanBalance(loan, data.payments)
                OutlineCard {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(R.string.loanOf, fmt.money(loan.amount)), style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(loan.reason, stringResource(R.string.installmentPlan, fmt.money(loan.installment), fmt.month(loan.startMonth))).joinToString(" · "),
                                color = HomeTheme.colors.muted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (left == 0.0) {
                            StatusBadge(stringResource(R.string.fullyRepaid), Tone.success, Icons.Outlined.Check)
                        } else {
                            StatusBadge(stringResource(R.string.amountLeft, fmt.money(left)), Tone.warning)
                        }
                    }
                    ProgressLine(if (loan.amount > 0) (repaid / loan.amount).toFloat() else 0f)
                    Text(
                        "${stringResource(R.string.paidBackOf, fmt.money(repaid), fmt.money(loan.amount))} · " +
                            stringResource(R.string.loanPlanPreview, fmt.month(Payroll.loanLastMonth(loan)), fmt.number(Payroll.installmentCount(loan))),
                        style = MaterialTheme.typography.bodySmall,
                        color = HomeTheme.colors.muted,
                    )
                }
            }
        }
        SectionHeader(stringResource(R.string.deductionsTitle))
        if (deductions.isEmpty()) Text(stringResource(R.string.noDeductions), color = HomeTheme.colors.muted)
        deductions.forEachIndexed { i, d ->
            ListRow(
                title = d.reason,
                subtitle = stringResource(R.string.salaryFor, fmt.month(d.month)),
                leading = { IconTile(Icons.Outlined.Remove) },
                trailing = { AmountColumn(fmt.minusMoney(d.amount)) },
                divider = i > 0,
            )
        }
        if (staff.status == StaffStatus.active) {
            Row(Modifier.padding(top = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                SecondaryButton(stringResource(R.string.newLoan), onClick = onLoan, icon = Icons.Outlined.Add, modifier = Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.newDeduction), onClick = onDeduction, icon = Icons.Outlined.Remove, modifier = Modifier.weight(1f))
            }
        }
    }
}

/* ---------- Benefits ---------- */

@Composable
fun BenefitsTab(staff: Staff, onAdd: () -> Unit) {
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val items = data.benefits.filter { it.staffId == staff.id }.sortedByDescending { it.date }
    Column {
        Column(
            Modifier
                .padding(top = Space.xl)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.card))
                .background(HomeTheme.colors.soft)
                .padding(Space.lg),
        ) {
            Text(stringResource(R.string.benefitsTotal), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
            Text(fmt.money(Payroll.benefitsTotal(data.benefits, staff.id)), style = MaterialTheme.typography.headlineMedium)
        }
        if (items.isEmpty()) EmptyState(Icons.Outlined.CardGiftcard, stringResource(R.string.noBenefits))
        items.forEachIndexed { i, b ->
            ListRow(
                title = stringResource(benefitLabel(b.type)),
                subtitle = listOfNotNull(fmt.date(b.date), b.note).joinToString(" · "),
                leading = { IconTile(benefitIcon(b.type)) },
                trailing = { AmountColumn(fmt.money(b.amount)) },
                divider = i > 0,
            )
        }
        GradientButton(stringResource(R.string.addBenefit), onClick = onAdd, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
    }
}

/* ---------- Papers ---------- */

@Composable
fun PapersTab(staff: Staff, onExtend: () -> Unit, onAddDocument: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val today = rememberToday()
    val docs = data.documents.filter { it.belongsToStaff(staff.id) }.sortedByDescending { it.addedOn }
    val end = Payroll.contractEnd(staff)

    @Composable
    fun dated(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, paper: IdPaper?, showHijri: Boolean) {
        if (paper == null) {
            ListRow(title = label, subtitle = stringResource(R.string.notSet), leading = { IconTile(icon) })
            return
        }
        val days = Dates.daysBetween(today, paper.expiry)
        val tone = toneForDays(days)
        val hijri = if (showHijri) env.platform.hijri(paper.expiry, lang) else null
        ListRow(
            title = label,
            subtitle = "${stringResource(R.string.numberLabel, paper.number)} · ${fmt.date(paper.expiry)}",
            leading = { IconTile(icon, tone = if (tone == Tone.success) Tone.neutral else tone) },
            below = {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(expiryText(days, paper.expiry), tone)
                    if (hijri != null) Text(stringResource(R.string.hijri, hijri), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
                }
            },
        )
    }

    Column {
        SectionHeader(stringResource(R.string.keyDates))
        dated(stringResource(R.string.iqama), Icons.Outlined.Badge, staff.iqama, showHijri = true)
        HorizontalDivider(color = HomeTheme.colors.line)
        dated(stringResource(R.string.passport), Icons.Outlined.Flight, staff.passport, showHijri = false)
        HorizontalDivider(color = HomeTheme.colors.line)
        val contract = staff.contract
        if (contract != null && end != null) {
            val days = Dates.daysBetween(today, end)
            val tone = toneForDays(days)
            ListRow(
                title = stringResource(R.string.contract),
                subtitle = listOfNotNull(
                    stringResource(R.string.contractPeriod, fmt.date(contract.start), fmt.date(end)),
                    if (contract.extensions.isNotEmpty()) stringResource(R.string.extensionsCount, fmt.number(contract.extensions.size)) else null,
                ).joinToString(" · "),
                leading = { IconTile(Icons.Outlined.Description, tone = if (tone == Tone.success) Tone.neutral else tone) },
                below = { StatusBadge(expiryText(days, end, contract = true), tone, modifier = Modifier.padding(top = 6.dp)) },
            )
            if (staff.status == StaffStatus.active) {
                SecondaryButton(stringResource(R.string.extendContract), onClick = onExtend, icon = Icons.Outlined.CalendarMonth, modifier = Modifier.padding(top = Space.md))
            }
        } else {
            ListRow(title = stringResource(R.string.contract), subtitle = stringResource(R.string.notSet), leading = { IconTile(Icons.Outlined.Description) })
        }

        SectionHeader(stringResource(R.string.documents))
        if (docs.isEmpty()) Text(stringResource(R.string.noDocuments), color = HomeTheme.colors.muted)
        docs.forEachIndexed { i, d ->
            val days = d.expiry?.let { Dates.daysBetween(today, it) }
            val local = env.platform.findLocalFile(d.fileName)
            ListRow(
                title = d.name,
                subtitle = listOfNotNull(
                    stringResource(docLabel(d.type)),
                    d.pages?.let { stringResource(R.string.pagesCount, fmt.number(it)) } ?: d.fileName,
                    fmt.date(d.addedOn),
                ).joinToString(" · "),
                leading = { IconTile(documentIcon(d.type)) },
                trailing = if (days != null && days <= 90) ({ StatusBadge(expiryText(days, d.expiry ?: today), toneForDays(days)) }) else null,
                divider = i > 0,
                onClick = local?.let { path -> { env.platform.openFile(path, null); Unit } },
            )
        }
        GradientButton(stringResource(R.string.addDocument), onClick = onAddDocument, icon = Icons.Outlined.UploadFile, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
    }
}

internal val StaffDocumentTypes: List<DocumentType> = DocumentType.STAFF
