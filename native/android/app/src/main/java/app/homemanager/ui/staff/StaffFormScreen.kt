package app.homemanager.ui.staff

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.homemanager.R
import app.homemanager.data.actions.StaffInput
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.StaffRole
import app.homemanager.data.model.StaffStatus
import app.homemanager.logic.Amounts
import app.homemanager.logic.Dates
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.roleLabel
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.Space

/** Add or edit a staff member (port of components/StaffForm.tsx). */
@Composable
fun StaffFormScreen(staffId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val existing = data.staff.firstOrNull { it.id == staffId }
    val properties = data.properties

    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var role by rememberSaveable { mutableStateOf(existing?.role ?: StaffRole.driver) }
    var nationality by rememberSaveable { mutableStateOf(existing?.nationality.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(existing?.phone.orEmpty()) }
    var startDate by rememberSaveable { mutableStateOf<String?>(existing?.startDate ?: today) }
    val levels = existing?.salaryLevels.orEmpty()
    var salary by rememberSaveable { mutableStateOf(levels.minByOrNull { it.effectiveMonth }?.amount?.let { fmt.number(it).replace(",", "") }.orEmpty()) }
    var propertyIds by remember { mutableStateOf(existing?.propertyIds?.toSet() ?: setOfNotNull(properties.firstOrNull()?.id)) }
    var mainProperty by rememberSaveable { mutableStateOf(existing?.mainPropertyId ?: properties.firstOrNull()?.id.orEmpty()) }
    var status by rememberSaveable { mutableStateOf(existing?.status ?: StaffStatus.active) }
    var endDate by rememberSaveable { mutableStateOf(existing?.endDate) }
    var iqamaNumber by rememberSaveable { mutableStateOf(existing?.iqama?.number.orEmpty()) }
    var iqamaExpiry by rememberSaveable { mutableStateOf(existing?.iqama?.expiry) }
    var passportNumber by rememberSaveable { mutableStateOf(existing?.passport?.number.orEmpty()) }
    var passportExpiry by rememberSaveable { mutableStateOf(existing?.passport?.expiry) }
    var contractStart by rememberSaveable { mutableStateOf(existing?.contract?.start) }
    var contractEnd by rememberSaveable { mutableStateOf(existing?.contract?.end) }
    var errors by remember { mutableStateOf(setOf<String>()) }

    val required = stringResource(R.string.required)
    val invalidAmount = stringResource(R.string.invalidAmount)
    val pickOne = stringResource(R.string.pickAtLeastOne)
    // With raises recorded, salary changes go through "Add raise".
    val salaryEditable = levels.size <= 1

    fun save() {
        val start = startDate
        val parsedSalary = Amounts.parsePositive(salary)
        val e = mutableSetOf<String>()
        if (name.isBlank()) e += "name"
        if (start == null) e += "start"
        if (salaryEditable && parsedSalary == null) e += "salary"
        if (propertyIds.isEmpty()) e += "properties"
        errors = e
        if (e.isNotEmpty() || start == null) return
        val input = StaffInput(
            name = name,
            role = role,
            nationality = nationality,
            phone = phone,
            startDate = start,
            salary = parsedSalary ?: levels.firstOrNull()?.amount ?: 0.0,
            propertyIds = properties.map { it.id }.filter { it in propertyIds },
            mainPropertyId = mainProperty,
            status = status,
            endDate = if (status == StaffStatus.left) endDate ?: today else null,
            iqama = iqamaExpiry?.let { IdPaper(iqamaNumber.trim(), it) },
            passport = passportExpiry?.let { IdPaper(passportNumber.trim(), it) },
            contractStart = contractStart,
            contractEnd = contractEnd,
        )
        if (existing == null) env.staffActions.addStaff(input) else env.staffActions.updateStaff(existing.id, input)
        nav.back()
    }

    ListScreen(
        title = stringResource(if (existing == null) R.string.newStaffTitle else R.string.editStaffTitle),
        onBack = { nav.back() },
        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                SectionHeader(stringResource(R.string.sectionBasics))
                TextInput(stringResource(R.string.fullName), name, { name = it }, error = if ("name" in errors) required else null, capitalization = KeyboardCapitalization.Words)
                ChoiceChips(stringResource(R.string.role), StaffRole.entries.map { Choice(it, stringResource(roleLabel(it))) }, role) { role = it }
                TextInput(stringResource(R.string.nationality), nationality, { nationality = it }, capitalization = KeyboardCapitalization.Words)
                TextInput(stringResource(R.string.phone), phone, { phone = it }, keyboardType = KeyboardType.Phone, hint = stringResource(R.string.optional))

                SectionHeader(stringResource(R.string.sectionWork))
                DateInput(stringResource(R.string.startDate), startDate, { startDate = it }, error = if ("start" in errors) required else null)
                if (salaryEditable) {
                    AmountInput(stringResource(R.string.startingMonthlySalary), salary, { salary = it }, error = if ("salary" in errors) invalidAmount else null)
                }
                MultiChoiceChips(
                    stringResource(R.string.worksAtLabel),
                    properties.map { Choice(it.id, propertyName(it)) },
                    propertyIds,
                    onToggle = { id -> propertyIds = if (id in propertyIds) propertyIds - id else propertyIds + id },
                    error = if ("properties" in errors) pickOne else null,
                )
                if (propertyIds.size > 1) {
                    ChoiceChips(
                        stringResource(R.string.mainProperty),
                        properties.filter { it.id in propertyIds }.map { Choice(it.id, propertyName(it)) },
                        mainProperty,
                    ) { mainProperty = it }
                    Text(stringResource(R.string.mainPropertyHint), style = MaterialTheme.typography.bodySmall)
                }
                ChoiceChips(
                    stringResource(R.string.status),
                    listOf(Choice(StaffStatus.active, stringResource(R.string.status_active)), Choice(StaffStatus.left, stringResource(R.string.status_left))),
                    status,
                ) { status = it }
                if (status == StaffStatus.left) DateInput(stringResource(R.string.lastDay), endDate ?: today, { endDate = it })

                SectionHeader(stringResource(R.string.sectionPapers))
                TextInput(stringResource(R.string.iqamaNumber), iqamaNumber, { iqamaNumber = it }, keyboardType = KeyboardType.Number, capitalization = KeyboardCapitalization.None)
                DateInput(stringResource(R.string.iqamaExpiry), iqamaExpiry, { iqamaExpiry = it }, optional = true)
                TextInput(stringResource(R.string.passportNumber), passportNumber, { passportNumber = it }, capitalization = KeyboardCapitalization.Characters)
                DateInput(stringResource(R.string.passportExpiry), passportExpiry, { passportExpiry = it }, optional = true)
                DateInput(stringResource(R.string.contractStart), contractStart, { contractStart = it }, optional = true)
                DateInput(stringResource(R.string.contractEnd), contractEnd, { contractEnd = it }, optional = true)
                if (contractStart != null && contractEnd != null && (contractEnd ?: "") <= (contractStart ?: "")) {
                    Text(stringResource(R.string.invalidDate), color = MaterialTheme.colorScheme.error)
                }
                GradientButton(stringResource(R.string.save), onClick = ::save, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
                if (startDate != null && !Dates.isValidIsoDate(startDate)) Text(stringResource(R.string.invalidDate), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
