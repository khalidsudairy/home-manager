package app.homemanager.ui.staff.sheets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.model.BenefitType
import app.homemanager.data.model.PaymentMethod
import app.homemanager.data.model.Staff
import app.homemanager.logic.Amounts
import app.homemanager.logic.Dates
import app.homemanager.logic.Payroll
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.benefitLabel
import app.homemanager.ui.format.payMethodLabel
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.tabular

/** Which form is open over the staff profile. */
sealed interface StaffSheet {
    data class Pay(val month: String) : StaffSheet
    data object Raise : StaffSheet
    data object Loan : StaffSheet
    data object Deduction : StaffSheet
    data object Benefit : StaffSheet
    data object Document : StaffSheet
    data object Extend : StaffSheet
}

@Composable
fun StaffSheetHost(staff: Staff, sheet: StaffSheet, onDismiss: () -> Unit) {
    when (sheet) {
        is StaffSheet.Pay -> PaySheet(staff, sheet.month, onDismiss)
        StaffSheet.Raise -> RaiseSheet(staff, onDismiss)
        StaffSheet.Loan -> LoanSheet(staff, onDismiss)
        StaffSheet.Deduction -> DeductionSheet(staff, onDismiss)
        StaffSheet.Benefit -> BenefitSheet(staff, onDismiss)
        StaffSheet.Document -> DocumentSheet(staff, onDismiss)
        StaffSheet.Extend -> ExtendSheet(staff, onDismiss)
    }
}

/* ---------- Pay ---------- */

@Composable
private fun PaySheet(staff: Staff, month: String, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val b = Payroll.monthBreakdown(staff, month, data.staffData)
    val existing = Payroll.paymentFor(data.payments, staff.id, month)
    var amount by remember { mutableStateOf(fmt.number(b.net).replace(",", "")) }
    var paidOn by remember { mutableStateOf<String?>(today) }
    var method by remember { mutableStateOf(PaymentMethod.bank) }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val invalidDate = stringResource(R.string.invalidDate)

    FormSheet(
        title = stringResource(R.string.payTitle, fmt.month(month)),
        onDismiss = onDismiss,
        footer = {
            if (existing != null) {
                SecondaryButton(
                    stringResource(R.string.markUnpaid),
                    onClick = {
                        env.staffActions.unmarkPaid(existing.id)
                        close()
                    },
                    danger = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                GradientButton(
                    stringResource(R.string.confirmPaid),
                    icon = Icons.Outlined.Check,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val value = Amounts.parsePositive(amount)
                        val date = paidOn
                        when {
                            value == null -> error = invalidAmount
                            date == null || !Dates.isValidIsoDate(date) -> error = invalidDate
                            else -> {
                                env.staffActions.markPaid(staff.id, month, value, date, method)
                                close()
                            }
                        }
                    },
                )
            }
        },
    ) {
        ListRow(title = staff.name, subtitle = stringResource(R.string.salaryFor, fmt.month(month)))
        BreakdownLine(stringResource(R.string.baseSalary), fmt.money(b.gross))
        if (b.deductions > 0) BreakdownLine(stringResource(R.string.deductionsLabel), fmt.minusMoney(b.deductions))
        if (b.loanInstallments > 0) BreakdownLine(stringResource(R.string.loanInstallment), fmt.minusMoney(b.loanInstallments))
        HorizontalDivider(color = HomeTheme.colors.line)
        BreakdownLine(stringResource(R.string.amountToPay), fmt.money(b.net), strong = true)
        if (existing != null) {
            Note(stringResource(R.string.alreadyPaid, fmt.money(existing.amount), fmt.date(existing.paidOn), stringResource(payMethodLabel(existing.method))))
        } else {
            AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = error)
            DateInput(stringResource(R.string.paidOnDate), paidOn, { paidOn = it })
            ChoiceChips(
                stringResource(R.string.method),
                listOf(Choice(PaymentMethod.bank, stringResource(R.string.method_bank)), Choice(PaymentMethod.cash, stringResource(R.string.method_cash))),
                method,
            ) { method = it }
        }
    }
}

@Composable
private fun BreakdownLine(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = if (strong) HomeTheme.colors.ink else HomeTheme.colors.muted,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = (if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge).tabular())
    }
}

/* ---------- Raise ---------- */

@Composable
private fun RaiseSheet(staff: Staff, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val today = rememberToday()
    var month by remember { mutableStateOf(Dates.addMonths(Dates.monthKeyOf(today), 1)) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val previous = Payroll.salaryForMonth(staff, Dates.addMonths(month, -1))
    val value = Amounts.parsePositive(amount)

    FormSheet(
        title = stringResource(R.string.raiseTitle),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveRaise), modifier = Modifier.fillMaxWidth(), onClick = {
                if (value == null) {
                    error = invalidAmount
                } else {
                    env.staffActions.addRaise(staff.id, month, value, note)
                    close()
                }
            })
        },
    ) {
        MonthInput(stringResource(R.string.effectiveFrom), month, { month = it })
        AmountInput(stringResource(R.string.newMonthlySalary), amount, { amount = it }, error = error)
        if (value != null && previous > 0) Note(stringResource(R.string.changeFrom, fmt.percent((value - previous) / previous), fmt.money(previous)))
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}

/* ---------- Loan ---------- */

@Composable
private fun LoanSheet(staff: Staff, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val today = rememberToday()
    var amount by remember { mutableStateOf("") }
    var installment by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(Dates.addMonths(Dates.monthKeyOf(today), 1)) }
    var reason by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf(setOf<String>()) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val a = Amounts.parsePositive(amount)
    val inst = Amounts.parsePositive(installment)
    val preview = if (a != null && inst != null) {
        val draft = app.homemanager.data.model.Loan("draft", staff.id, today, a, minOf(inst, a), start)
        stringResource(R.string.loanPlanPreview, fmt.month(Payroll.loanLastMonth(draft)), fmt.number(Payroll.installmentCount(draft)))
    } else {
        null
    }

    FormSheet(
        title = stringResource(R.string.newLoan),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveLoan), modifier = Modifier.fillMaxWidth(), onClick = {
                errors = setOfNotNull(if (a == null) "amount" else null, if (inst == null) "installment" else null)
                if (a != null && inst != null) {
                    env.staffActions.addLoan(staff.id, a, inst, start, reason)
                    close()
                }
            })
        },
    ) {
        AmountInput(stringResource(R.string.loanAmount), amount, { amount = it }, error = if ("amount" in errors) invalidAmount else null)
        AmountInput(stringResource(R.string.monthlyInstallment), installment, { installment = it }, error = if ("installment" in errors) invalidAmount else null)
        MonthInput(stringResource(R.string.firstDeduction), start, { start = it })
        if (preview != null) Note(preview)
        TextInput(stringResource(R.string.reason), reason, { reason = it }, hint = stringResource(R.string.optional))
    }
}

/* ---------- Deduction ---------- */

@Composable
private fun DeductionSheet(staff: Staff, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val today = rememberToday()
    var amount by remember { mutableStateOf("") }
    var month by remember { mutableStateOf(Dates.monthKeyOf(today)) }
    var reason by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf(setOf<String>()) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    val required = stringResource(R.string.required)

    FormSheet(
        title = stringResource(R.string.newDeduction),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveDeduction), modifier = Modifier.fillMaxWidth(), onClick = {
                val value = Amounts.parsePositive(amount)
                errors = setOfNotNull(if (value == null) "amount" else null, if (reason.isBlank()) "reason" else null)
                if (value != null && reason.isNotBlank()) {
                    env.staffActions.addDeduction(staff.id, month, value, reason)
                    close()
                }
            })
        },
    ) {
        AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = if ("amount" in errors) invalidAmount else null)
        MonthInput(stringResource(R.string.takenFrom), month, { month = it })
        TextInput(stringResource(R.string.reason), reason, { reason = it }, error = if ("reason" in errors) required else null)
    }
}

/* ---------- Benefit ---------- */

@Composable
private fun BenefitSheet(staff: Staff, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val today = rememberToday()
    var type by remember { mutableStateOf(BenefitType.ticket) }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf<String?>(today) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)

    FormSheet(
        title = stringResource(R.string.addBenefit),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveBenefit), modifier = Modifier.fillMaxWidth(), onClick = {
                val value = Amounts.parsePositive(amount)
                val d = date
                if (value == null || d == null) {
                    error = invalidAmount
                } else {
                    env.staffActions.addBenefit(staff.id, d, type, value, note)
                    close()
                }
            })
        },
    ) {
        ChoiceChips(stringResource(R.string.benefitType), BenefitType.entries.map { Choice(it, stringResource(benefitLabel(it))) }, type) { type = it }
        AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = error)
        DateInput(stringResource(R.string.date), date, { date = it })
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}

/* ---------- Extend contract ---------- */

@Composable
private fun ExtendSheet(staff: Staff, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val current = Payroll.contractEnd(staff) ?: rememberToday()
    var newEnd by remember { mutableStateOf<String?>(Dates.addDays(current, 365)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidDate = stringResource(R.string.invalidDate)

    FormSheet(
        title = stringResource(R.string.extendContract),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveExtension), modifier = Modifier.fillMaxWidth(), onClick = {
                val end = newEnd
                if (end == null || end <= current) {
                    error = invalidDate
                } else {
                    env.staffActions.extendContract(staff.id, end, note)
                    close()
                }
            })
        },
    ) {
        DateInput(stringResource(R.string.newEndDate), newEnd, { newEnd = it }, error = error)
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}
