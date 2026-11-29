package app.homemanager.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.AssetMath
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.JobLevel
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.AmountInput
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.CorrectedFrom
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.DeleteButton
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.RemovedScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.KeyValue
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.PillChip
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.SegmentTabs
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.StoredImage
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.preview
import app.homemanager.ui.components.rememberFileSaver
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.jobKindLabel
import app.homemanager.ui.format.jobStatusLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.format.reportStatusLabel
import app.homemanager.ui.navigation.JobDetailRoute
import app.homemanager.ui.navigation.JobFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.platform.PickedBytes
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.tabular
import kotlinx.coroutines.launch

enum class MaintenanceSegment { due, repairs, reports, history }

/** Due date or status badge for a job (web components/JobBadge.tsx). */
@Composable
fun JobBadge(job: MaintenanceJob) {
    val today = rememberToday()
    val due = job.nextDue
    if (due == null || job.status == JobStatus.done) {
        StatusBadge(stringResource(jobStatusLabel(job.status)), if (job.status == JobStatus.done) Tone.success else Tone.neutral)
        return
    }
    val level = AssetMath.jobLevel(job, today)
    StatusBadge(
        dueText(Dates.daysBetween(today, due)),
        when (level) {
            JobLevel.overdue -> Tone.danger
            JobLevel.soon -> Tone.warning
            else -> Tone.neutral
        },
    )
}

/** Maintenance (web maintenance/index.tsx): due, repairs, problem reports (with photos), history. */
@Composable
fun MaintenanceScreen(initial: MaintenanceSegment = MaintenanceSegment.due) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val active = settings.activeProperty
    val jobs = data.jobs.filter { inProperty(it.propertyId, active) }
    val reports = data.reports.filter { inProperty(it.propertyId, active) }
    var segment by rememberSaveable { mutableStateOf(initial) }
    val due = jobs.filter { it.kind == JobKind.recurring && it.status != JobStatus.done }.sortedBy { it.nextDue ?: "9999" }
    val repairs = jobs.filter { it.kind == JobKind.repair && it.status != JobStatus.done }
    val jobIds = jobs.map { it.id }.toSet()
    val history = data.jobLogs.filter { it.jobId in jobIds }.sortedByDescending { it.date }
    val c = HomeTheme.colors
    val providerName = { id: String? -> id?.let { p -> data.providers.firstOrNull { it.id == p }?.name } }
    val assetName = { id: String? -> id?.let { a -> data.assets.firstOrNull { it.id == a }?.name } }

    @Composable
    fun jobRow(j: MaintenanceJob, i: Int) {
        ListRow(
            title = j.title,
            subtitle = listOfNotNull(assetName(j.assetId), propertyNameById(data.properties, j.propertyId), providerName(j.providerId)).joinToString(" · "),
            leading = { IconTile(if (j.kind == JobKind.repair) Icons.Outlined.Warning else Icons.Outlined.Build) },
            trailing = { JobBadge(j) },
            divider = i > 0,
            chevron = true,
            onClick = { nav.go(JobDetailRoute(j.id)) },
        )
    }

    FormScreen(
        title = stringResource(R.string.maintenance),
        onBack = nav::back,
        footer = { GradientButton(stringResource(R.string.addJob), onClick = { nav.go(JobFormRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth()) },
    ) {
        SegmentTabs(
            listOf(
                Triple(MaintenanceSegment.due, stringResource(R.string.segDue), Icons.Outlined.CalendarMonth),
                Triple(MaintenanceSegment.repairs, stringResource(R.string.segRepairs), Icons.Outlined.Build),
                Triple(MaintenanceSegment.reports, stringResource(R.string.segReports), Icons.Outlined.Warning),
                Triple(MaintenanceSegment.history, stringResource(R.string.segHistory), Icons.Outlined.History),
            ),
            segment,
            { segment = it },
        )
        Column {
            when (segment) {
                MaintenanceSegment.due -> if (due.isEmpty()) Text(stringResource(R.string.noJobs), color = c.muted) else due.forEachIndexed { i, j -> jobRow(j, i) }
                MaintenanceSegment.repairs -> if (repairs.isEmpty()) Text(stringResource(R.string.noJobs), color = c.muted) else repairs.forEachIndexed { i, j -> jobRow(j, i) }
                MaintenanceSegment.reports -> {
                    if (reports.isEmpty()) Text(stringResource(R.string.noReports), color = c.muted)
                    reports.sortedByDescending { it.date }.forEachIndexed { i, r ->
                        ListRow(
                            title = r.description,
                            subtitle = listOfNotNull(assetName(r.assetId), stringResource(R.string.reportedBy, r.reportedByName), fmt.date(r.date)).joinToString(" · "),
                            leading = { IconTile(Icons.Outlined.Warning, if (r.status == ReportStatus.new) Tone.warning else Tone.neutral) },
                            below = {
                                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                    CorrectedFrom(r.descriptionOriginal)
                                    r.photo?.let { photo ->
                                        // Tap for the full-size photo in a viewer.
                                        StoredImage(
                                            photo,
                                            Modifier
                                                .size(160.dp, 120.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    scope.launch {
                                                        env.files.bytes(photo)?.let { env.platform.openBytes(it, photo.mime ?: "image/jpeg", "report-${r.id}.jpg") }
                                                    }
                                                },
                                        )
                                    }
                                    if (r.status == ReportStatus.new) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                            SecondaryButton(stringResource(R.string.convertToJob), onClick = { nav.go(JobDetailRoute(env.houseActions.convertReport(r))) }, icon = Icons.Outlined.Build)
                                            SecondaryButton(stringResource(R.string.dismiss), onClick = { env.houseActions.dismissReport(r) })
                                        }
                                    } else {
                                        StatusBadge(stringResource(reportStatusLabel(r.status)), if (r.status == ReportStatus.converted) Tone.success else Tone.neutral)
                                    }
                                }
                            },
                            divider = i > 0,
                        )
                    }
                }
                MaintenanceSegment.history -> {
                    if (history.isEmpty()) Text(stringResource(R.string.noHistory), color = c.muted)
                    history.forEachIndexed { i, l ->
                        ListRow(
                            title = jobs.firstOrNull { it.id == l.jobId }?.title.orEmpty(),
                            subtitle = listOfNotNull(fmt.date(l.date), providerName(l.providerId), l.note).joinToString(" · "),
                            leading = { IconTile(Icons.Outlined.History) },
                            trailing = l.cost?.let { cst -> { Text(fmt.money(cst), style = MaterialTheme.typography.titleMedium.tabular()) } },
                            divider = i > 0,
                        )
                    }
                }
            }
        }
    }
}

/** One job (web maintenance/[id].tsx): details, mark done (optionally adding the cost as an expense), history. */
@Composable
fun JobDetailScreen(jobId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val job = data.jobs.firstOrNull { it.id == jobId }
    if (job == null) {
        RemovedScreen(nav::back)
        return
    }
    val logs = data.jobLogs.filter { it.jobId == jobId }.sortedByDescending { it.date }
    val asset = data.assets.firstOrNull { it.id == job.assetId }
    val provider = data.providers.firstOrNull { it.id == job.providerId }
    var doing by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableStateOf<String?>(today) }
    var cost by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var asExpense by rememberSaveable { mutableStateOf(true) }

    FormScreen(
        title = job.title,
        onBack = nav::back,
        footer = if (doing || job.status != JobStatus.done) {
            {
                GradientButton(stringResource(R.string.markJobDone), onClick = {
                    val d = day
                    if (!doing) {
                        doing = true
                    } else if (d != null && Dates.isValidIsoDate(d)) {
                        env.houseActions.completeJob(job.id, d, Amounts.parse(cost)?.takeIf { it > 0 }, note, asExpense)
                        nav.back()
                    }
                }, icon = Icons.Outlined.Check, modifier = Modifier.fillMaxWidth())
            }
        } else {
            null
        },
    ) {
        Row { JobBadge(job) }
        Column {
            KeyValue(stringResource(R.string.jobKind), stringResource(jobKindLabel(job.kind)))
            KeyValue(stringResource(R.string.property), propertyNameById(data.properties, job.propertyId))
            asset?.let { KeyValue(stringResource(R.string.asset), it.name) }
            job.everyMonths?.let { KeyValue(stringResource(R.string.everyMonths), fmt.number(it)) }
            job.nextDue?.let { KeyValue(stringResource(R.string.nextDue), fmt.date(it)) }
            provider?.let { p -> KeyValue(stringResource(R.string.providers), listOfNotNull(p.name, p.phone).joinToString(" · ")) }
        }
        job.notes?.let { Text(it) }
        if (doing) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.lg)) {
                Text(stringResource(R.string.jobDoneTitle), style = MaterialTheme.typography.titleLarge)
                DateInput(stringResource(R.string.date), day, { day = it })
                AmountInput(stringResource(R.string.cost), cost, { cost = it }, hint = stringResource(R.string.optional))
                TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
                Row { PillChip(stringResource(R.string.addAsExpense), asExpense) { asExpense = !asExpense } }
            }
        }
        Column {
            SectionHeader(stringResource(R.string.historyLabel))
            if (logs.isEmpty()) Text(stringResource(R.string.noHistory), color = HomeTheme.colors.muted)
            logs.forEachIndexed { i, l ->
                ListRow(
                    title = fmt.date(l.date),
                    subtitle = listOfNotNull(l.providerId?.let { id -> data.providers.firstOrNull { it.id == id }?.name }, l.note).joinToString(" · "),
                    leading = { IconTile(Icons.Outlined.History) },
                    trailing = l.cost?.let { cst -> { Text(fmt.money(cst), style = MaterialTheme.typography.titleMedium.tabular()) } },
                    divider = i > 0,
                )
            }
        }
        SecondaryButton(stringResource(R.string.edit), onClick = { nav.replace(JobFormRoute(job.id)) }, icon = Icons.Outlined.Edit, modifier = Modifier.fillMaxWidth())
        DeleteButton(onDelete = {
            env.houseActions.deleteJob(job.id)
            nav.back()
        })
    }
}

/** Add a job, or edit one (web maintenance/new.tsx). [assetId] preselects the asset. */
@Composable
fun JobFormScreen(jobId: String?, assetId: String? = null) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val today = rememberToday()
    val existing = data.jobs.firstOrNull { it.id == jobId }
    val preset = data.assets.firstOrNull { it.id == assetId }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(existing?.kind ?: JobKind.recurring) }
    var propertyId by rememberSaveable {
        mutableStateOf(existing?.propertyId ?: preset?.propertyId ?: settings.activeProperty.takeIf { it != AppSettings.ALL } ?: data.properties.firstOrNull()?.id.orEmpty())
    }
    var asset by rememberSaveable { mutableStateOf(existing?.assetId ?: preset?.id) }
    var every by rememberSaveable { mutableStateOf(existing?.everyMonths?.toString() ?: "6") }
    var nextDue by rememberSaveable { mutableStateOf<String?>(existing?.nextDue ?: Dates.addDays(today, 14)) }
    var providerId by rememberSaveable { mutableStateOf(existing?.providerId) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)
    val choices = data.assets.filter { it.propertyId == propertyId && it.status != AssetStatus.wishlist }

    FormScreen(
        title = stringResource(R.string.addJob),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.saveJob), onClick = {
                if (title.isBlank()) {
                    error = required
                } else {
                    val n = nextDue
                    env.houseActions.saveJob(
                        (existing ?: MaintenanceJob(Ids.newId("job"))).copy(
                            propertyId = propertyId,
                            assetId = asset,
                            title = title.trim(),
                            kind = kind,
                            everyMonths = if (kind == JobKind.recurring) maxOf(every.toIntOrNull()?.takeIf { it != 0 } ?: 6, 1) else null,
                            nextDue = n?.takeIf { Dates.isValidIsoDate(it) },
                            status = existing?.status ?: JobStatus.open,
                            providerId = providerId,
                            notes = notes.trim().ifEmpty { null },
                        ),
                    )
                    nav.back()
                }
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        TextInput(stringResource(R.string.jobTitle), title, { title = it }, error = error)
        ChoiceChips(stringResource(R.string.jobKind), listOf(Choice(JobKind.recurring, stringResource(R.string.kind_recurring)), Choice(JobKind.repair, stringResource(R.string.kind_repair))), kind) { kind = it }
        ChoiceChips(stringResource(R.string.property), data.properties.map { Choice(it.id, propertyName(it)) }, propertyId) {
            propertyId = it
            asset = null
        }
        if (choices.isNotEmpty()) {
            ChoiceChips("${stringResource(R.string.asset)} · ${stringResource(R.string.optional)}", choices.map { Choice<String?>(it.id, it.name) }, asset) { v -> asset = if (v == asset) null else v }
        }
        if (kind == JobKind.recurring) TextInput(stringResource(R.string.everyMonths), every, { every = it.filter(Char::isDigit) }, keyboardType = KeyboardType.Number)
        DateInput(stringResource(R.string.nextDue), nextDue, { nextDue = it }, optional = kind == JobKind.repair)
        if (data.providers.isNotEmpty()) {
            ChoiceChips("${stringResource(R.string.providers)} · ${stringResource(R.string.optional)}", data.providers.map { Choice<String?>(it.id, it.name) }, providerId) { v -> providerId = if (v == providerId) null else v }
        }
        TextInput(stringResource(R.string.notes), notes, { notes = it }, hint = stringResource(R.string.optional), singleLine = false)
    }
}

/**
 * Report a problem (web reports/new.tsx), for staff and Admins, with an optional photo. The photo is
 * stored at `receipts/<userId>/report-<reportId>.jpg`, the one folder staff may upload to.
 */
@Composable
fun ReportScreen(assetId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val isStaff = !rememberIsAdmin()
    val me = actingStaff()
    val myName = currentPersonName()
    val preset = data.assets.firstOrNull { it.id == assetId }
    val properties = if (isStaff && me != null) data.properties.filter { it.id in me.propertyIds } else data.properties
    var propertyId by rememberSaveable { mutableStateOf(preset?.propertyId ?: properties.firstOrNull()?.id.orEmpty()) }
    var asset by rememberSaveable { mutableStateOf(preset?.id) }
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<PickedBytes?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    val saver = rememberFileSaver()
    val picker = env.platform.rememberMediaPicker(multiple = false) { picked ->
        picked.firstOrNull()?.let {
            photo = it
            photoError = null
        }
    }
    val required = stringResource(R.string.required)
    val choices = data.assets.filter { it.propertyId == propertyId && it.status !in setOf(AssetStatus.wishlist, AssetStatus.sold, AssetStatus.disposed) }

    fun send() {
        if (text.isBlank()) {
            error = required
            return
        }
        saving = true
        scope.launch {
            val id = Ids.newId("rep")
            var stored: app.homemanager.data.model.StoredFile? = null
            val p = photo
            if (p != null) {
                val userId = settings.session?.userId ?: "me"
                val out = saver.save(p, "receipts/$userId", "report-$id.jpg")
                if (out.error != null) {
                    photoError = out.error
                    saving = false
                    return@launch
                }
                stored = out.file
            }
            val fixed = env.autocorrect.correct(text.trim())
            env.houseActions.sendReport(propertyId, asset, fixed.text, fixed.original, myName, if (isStaff) me?.id else null, stored, id)
            saving = false
            nav.back()
        }
    }

    FormScreen(
        title = stringResource(R.string.reportProblem),
        onBack = nav::back,
        footer = { GradientButton(stringResource(R.string.sendReport), onClick = ::send, icon = Icons.Outlined.Check, enabled = !saving, modifier = Modifier.fillMaxWidth()) },
    ) {
        if (properties.size > 1) {
            ChoiceChips(stringResource(R.string.property), properties.map { Choice(it.id, propertyName(it)) }, propertyId) {
                propertyId = it
                asset = null
            }
        }
        if (choices.isNotEmpty()) {
            ChoiceChips("${stringResource(R.string.whichItem)} · ${stringResource(R.string.optional)}", choices.map { Choice<String?>(it.id, it.name) }, asset) { v -> asset = if (v == asset) null else v }
        }
        TextInput(stringResource(R.string.problemDescription), text, { text = it }, singleLine = false, error = error)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${stringResource(R.string.photo)} · ${stringResource(R.string.optional)}", style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
            photo?.let { StoredImage(it.preview(), Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp))) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(if (photo != null) R.string.changePhoto else R.string.addPhotos), onClick = { picker.pickPhotos() }, icon = Icons.Outlined.Upload, modifier = Modifier.weight(1f))
                if (photo != null) {
                    SecondaryButton(stringResource(R.string.removePhoto), onClick = { photo = null }, icon = Icons.Outlined.Delete, modifier = Modifier.weight(1f))
                } else {
                    SecondaryButton(stringResource(R.string.takePhoto), onClick = { picker.takePhoto() }, icon = Icons.Outlined.PhotoCamera, modifier = Modifier.weight(1f))
                }
            }
            photoError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        Note(stringResource(R.string.autocorrectNote))
    }
}
