package app.homemanager.ui.staff

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.homemanager.R
import app.homemanager.data.actions.StaffInput
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.Staff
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
import app.homemanager.ui.platform.PickedBytes
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import kotlinx.coroutines.launch

/** Add or edit a staff member (port of components/StaffForm.tsx), with a profile photo. */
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
    var allowance by rememberSaveable { mutableStateOf(existing?.leaveAllowanceDays?.toString() ?: "30") }
    var photoPick by remember { mutableStateOf<PickedBytes?>(null) }
    var photoRemoved by rememberSaveable { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val saver = rememberFileSaver()
    val scope = rememberCoroutineScope()
    val picker = env.platform.rememberMediaPicker(multiple = false) { picked ->
        picked.firstOrNull()?.let {
            photoPick = it
            photoRemoved = false
            photoError = null
        }
    }
    // "Salary paid up to": for a new worker who started before this month, last month by default, so
    // months paid before the app don't all show as unpaid. Follows the start date until changed.
    var paidPicked by rememberSaveable { mutableStateOf(existing != null) }
    var paidValue by rememberSaveable { mutableStateOf(existing?.paidThrough) }
    val thisMonthKey = Dates.monthKeyOf(today)
    val startMonth = startDate?.takeIf { Dates.isValidIsoDate(it) }?.let { Dates.monthKeyOf(it) } ?: thisMonthKey
    val lastMonth = Dates.addMonths(thisMonthKey, -1)
    val paidThrough = if (paidPicked) paidValue else if (startMonth <= lastMonth) lastMonth else null
    fun paidEarlier() {
        val current = paidThrough ?: return
        val prev = Dates.addMonths(current, -1)
        paidPicked = true
        paidValue = if (prev < startMonth) null else prev
    }
    fun paidLater() {
        val next = paidThrough?.let { Dates.addMonths(it, 1) } ?: startMonth
        if (next <= thisMonthKey) {
            paidPicked = true
            paidValue = next
        }
    }
    var errors by remember { mutableStateOf(setOf<String>()) }

    val required = stringResource(R.string.required)
    val invalidAmount = stringResource(R.string.invalidAmount)
    val pickOne = stringResource(R.string.pickAtLeastOne)
    // With raises recorded, salary changes go through "Add raise".
    val salaryEditable = levels.size <= 1

    fun finish(id: String, isNew: Boolean) {
        nav.back()
        if (isNew) nav.pendingStaffId = id
    }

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
            leaveAllowanceDays = allowance.trim().toIntOrNull()?.takeIf { it > 0 },
            paidThrough = paidThrough?.takeIf { it >= startMonth },
        )
        val id = existing?.id ?: env.staffActions.addStaff(input)
        if (existing != null) env.staffActions.updateStaff(existing.id, input)
        val pick = photoPick
        if (pick == null && !photoRemoved) {
            finish(id, existing == null)
            return
        }
        // Profile photo: upload (or keep on the phone in sample-data mode), then attach it.
        saving = true
        scope.launch {
            val old = env.store.data.staff.firstOrNull { it.id == id }?.photo
            if (old != null) env.files.delete(old)
            val photo = if (pick != null) {
                val out = saver.save(pick, "staff/$id", "photo-${System.currentTimeMillis()}.jpg")
                if (out.error != null) {
                    photoError = out.error
                    saving = false
                    return@launch
                }
                out.file
            } else {
                null
            }
            env.staffActions.setPhoto(id, photo)
            saving = false
            finish(id, existing == null)
        }
    }

    ListScreen(
        title = stringResource(if (existing == null) R.string.newStaffTitle else R.string.editStaffTitle),
        onBack = { nav.back() },
        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                SectionHeader(stringResource(R.string.sectionBasics))
                val previewPhoto = photoPick?.preview() ?: if (photoRemoved) null else existing?.photo
                Row(horizontalArrangement = Arrangement.spacedBy(Space.lg), verticalAlignment = Alignment.CenterVertically) {
                    StaffAvatar(Staff(id = existing?.id ?: "new", name = name.ifBlank { "?" }, startDate = today, hue = existing?.hue ?: 0, photo = previewPhoto), 72.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text("${stringResource(R.string.profilePhoto)} · ${stringResource(R.string.optional)}", style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            SecondaryButton(stringResource(if (previewPhoto != null) R.string.changePhoto else R.string.addPhotos), onClick = { picker.pickPhotos() }, icon = Icons.Outlined.Upload)
                            SecondaryButton(stringResource(R.string.takePhoto), onClick = { picker.takePhoto() }, icon = Icons.Outlined.PhotoCamera)
                        }
                        if (previewPhoto != null) {
                            TextButton(onClick = {
                                photoPick = null
                                photoRemoved = true
                            }) { Text(stringResource(R.string.removePhoto)) }
                        }
                    }
                }
                photoError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                TextInput(stringResource(R.string.fullName), name, { name = it }, error = if ("name" in errors) required else null, capitalization = KeyboardCapitalization.Words)
                ChoiceChips(stringResource(R.string.role), StaffRole.entries.map { Choice(it, stringResource(roleLabel(it))) }, role) { role = it }
                TextInput(stringResource(R.string.nationality), nationality, { nationality = it }, capitalization = KeyboardCapitalization.Words)
                TextInput(stringResource(R.string.phone), phone, { phone = it }, keyboardType = KeyboardType.Phone, hint = stringResource(R.string.optional))

                SectionHeader(stringResource(R.string.sectionWork))
                DateInput(stringResource(R.string.startDate), startDate, { startDate = it }, error = if ("start" in errors) required else null)
                if (salaryEditable) {
                    AmountInput(stringResource(R.string.startingMonthlySalary), salary, { salary = it }, error = if ("salary" in errors) invalidAmount else null)
                }
                TextInput(stringResource(R.string.leaveAllowance), allowance, { allowance = it.filter(Char::isDigit) }, hint = stringResource(R.string.leaveAllowanceHint), keyboardType = KeyboardType.Number)
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(stringResource(R.string.paidUpTo), style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        // Auto-mirrored arrows: "earlier" points to the start side in both directions.
                        OutlinedIconButton(onClick = ::paidEarlier) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.earlierMonth))
                        }
                        Text(
                            paidThrough?.takeIf { it >= startMonth }?.let { fmt.month(it) } ?: stringResource(R.string.paidUpToNone),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedIconButton(onClick = ::paidLater) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.laterMonth))
                        }
                    }
                    Text(stringResource(R.string.paidUpToHint), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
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
                GradientButton(stringResource(R.string.save), onClick = ::save, enabled = !saving, modifier = Modifier.fillMaxWidth().padding(top = Space.lg))
                if (startDate != null && !Dates.isValidIsoDate(startDate)) Text(stringResource(R.string.invalidDate), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
