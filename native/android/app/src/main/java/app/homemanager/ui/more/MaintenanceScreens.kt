package app.homemanager.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.homemanager.R
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.settings.AppSettings
import app.homemanager.data.store.Collections
import app.homemanager.logic.Amounts
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.MaintenanceLogic
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.assets.DetailLine
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.dueText
import app.homemanager.ui.format.jobKindLabel
import app.homemanager.ui.format.jobStatusLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.navigation.JobDetailRoute
import app.homemanager.ui.navigation.JobFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space

private fun dueTone(days: Int) = when {
    days < 0 -> Tone.danger
    days <= 14 -> Tone.warning
    else -> Tone.neutral
}

/** Due jobs, open repairs, staff problem reports and history. */
@Composable
fun MaintenanceScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val active = rememberSettings().activeProperty
    val data = rememberStoreState().data
    val today = rememberToday()
    val jobs = data.jobs.filter { inProperty(it.propertyId, active) }
    val due = MaintenanceLogic.upcoming(jobs.filter { it.kind == JobKind.recurring })
    val repairs = jobs.filter { it.kind == JobKind.repair && it.status != JobStatus.done }
    val reports = data.reports.filter { inProperty(it.propertyId, active) && it.status == ReportStatus.new }
    val history = data.jobLogs.filter { log -> jobs.any { it.id == log.jobId } }.sortedByDescending { it.date }.take(20)

    ListScreen(
        title = stringResource(R.string.maintenance),
        onBack = { nav.back() },
        actions = { PropertyMenuButton() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.addJob)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { nav.go(JobFormRoute()) },
            )
        },
    ) {
        item { SectionHeader(stringResource(R.string.segDue)) }
        if (due.isEmpty()) item { Text(stringResource(R.string.noJobs), color = HomeTheme.colors.muted) }
        items(due.size, key = { "d-${due[it].id}" }) { i -> JobRow(due[i], today, i > 0) { nav.go(JobDetailRoute(due[i].id)) } }

        item { SectionHeader(stringResource(R.string.segRepairs)) }
        if (repairs.isEmpty()) item { Text(stringResource(R.string.noJobs), color = HomeTheme.colors.muted) }
        items(repairs.size, key = { "r-${repairs[it].id}" }) { i -> JobRow(repairs[i], today, i > 0) { nav.go(JobDetailRoute(repairs[i].id)) } }

        item { SectionHeader(stringResource(R.string.segReports)) }
        if (reports.isEmpty()) item { Text(stringResource(R.string.noReports), color = HomeTheme.colors.muted) }
        items(reports.size, key = { "p-${reports[it].id}" }) { i ->
            val r = reports[i]
            val asset = data.assets.firstOrNull { it.id == r.assetId }
            ListRow(
                title = r.description,
                subtitle = listOfNotNull(asset?.name, stringResource(R.string.reportedBy, r.reportedByName), fmt.date(r.date)).joinToString(" · "),
                leading = { IconTile(Icons.Outlined.ReportProblem, tone = Tone.warning) },
                divider = i > 0,
                below = {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.sm)) {
                        TextButton(onClick = {
                            val jobId = Ids.newId("job")
                            env.store.edit {
                                upsert(Collections.jobs, MaintenanceJob(jobId, r.propertyId, r.assetId, r.description, JobKind.repair, reportId = r.id))
                                upsert(Collections.reports, r.copy(status = ReportStatus.converted, jobId = jobId))
                            }
                        }) { Text(stringResource(R.string.convertToJob)) }
                        TextButton(onClick = { env.store.upsert(Collections.reports, r.copy(status = ReportStatus.dismissed)) }) { Text(stringResource(R.string.dismiss)) }
                    }
                },
            )
        }

        item { SectionHeader(stringResource(R.string.segHistory)) }
        if (history.isEmpty()) item { Text(stringResource(R.string.noHistory), color = HomeTheme.colors.muted) }
        items(history.size, key = { "h-${history[it].id}" }) { i ->
            val log = history[i]
            ListRow(
                title = data.jobs.firstOrNull { it.id == log.jobId }?.title.orEmpty(),
                subtitle = listOfNotNull(fmt.date(log.date), data.providers.firstOrNull { it.id == log.providerId }?.name, log.note).joinToString(" · "),
                leading = { IconTile(Icons.Outlined.History) },
                trailing = if (log.cost != null) ({ AmountColumn(fmt.money(log.cost)) }) else null,
                divider = i > 0,
            )
        }
    }
}

@Composable
private fun JobRow(job: MaintenanceJob, today: String, divider: Boolean, onClick: () -> Unit) {
    val data = rememberStoreState().data
    val days = job.nextDue?.let { Dates.daysBetween(today, it) }
    ListRow(
        title = job.title,
        subtitle = listOfNotNull(
            data.assets.firstOrNull { it.id == job.assetId }?.name,
            propertyNameById(data.properties, job.propertyId),
            data.providers.firstOrNull { it.id == job.providerId }?.name,
        ).joinToString(" · "),
        leading = { IconTile(if (job.kind == JobKind.repair) Icons.Outlined.Handyman else Icons.Outlined.Build) },
        trailing = { if (days != null) StatusBadge(dueText(days), dueTone(days)) else StatusBadge(stringResource(jobStatusLabel(job.status))) },
        divider = divider,
        onClick = onClick,
    )
}

@Composable
fun JobDetailScreen(jobId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val job = data.jobs.firstOrNull { it.id == jobId }
    var doneSheet by remember { mutableStateOf(false) }
    if (job == null) {
        ListScreen(title = "", onBack = { nav.back() }) { item { EmptyState(Icons.Outlined.Build, stringResource(R.string.itemRemoved)) } }
        return
    }
    val provider = data.providers.firstOrNull { it.id == job.providerId }
    val logs = data.jobLogs.filter { it.jobId == job.id }.sortedByDescending { it.date }

    ListScreen(
        title = job.title,
        onBack = { nav.back() },
        actions = { IconButton(onClick = { nav.go(JobFormRoute(job.id)) }) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.edit)) } },
        bottomBar = {
            if (job.status != JobStatus.done) {
                BottomActionBar {
                    Column(Modifier.weight(1f)) {
                        Text(job.nextDue?.let { dueText(Dates.daysBetween(today, it)) } ?: stringResource(jobStatusLabel(job.status)), style = MaterialTheme.typography.titleMedium)
                    }
                    GradientButton(stringResource(R.string.markJobDone), onClick = { doneSheet = true }, icon = Icons.Outlined.Check)
                }
            }
        },
    ) {
        val lines = listOfNotNull(
            stringResource(R.string.jobKind) to stringResource(jobKindLabel(job.kind)),
            stringResource(R.string.status) to stringResource(jobStatusLabel(job.status)),
            stringResource(R.string.property) to propertyNameById(data.properties, job.propertyId),
            data.assets.firstOrNull { it.id == job.assetId }?.let { stringResource(R.string.asset) to it.name },
            job.everyMonths?.let { stringResource(R.string.everyMonths) to stringResource(R.string.everyNMonths, fmt.number(it)) },
            job.nextDue?.let { stringResource(R.string.nextDue) to fmt.date(it) },
            provider?.let { stringResource(R.string.providerLabel) to it.name },
            job.notes?.let { stringResource(R.string.notes) to it },
        )
        items(lines.size) { i -> DetailLine(lines[i].first, lines[i].second, i > 0) }
        val phone = provider?.phone
        if (phone != null) {
            item {
                SecondaryButton("${stringResource(R.string.callLabel)} · $phone", onClick = { env.platform.dial(phone) }, icon = Icons.Outlined.Call, modifier = Modifier.fillMaxWidth().padding(top = Space.md))
            }
        }
        item { SectionHeader(stringResource(R.string.historyLabel)) }
        if (logs.isEmpty()) item { Text(stringResource(R.string.noHistory), color = HomeTheme.colors.muted) }
        items(logs.size) { i ->
            ListRow(
                title = fmt.date(logs[i].date),
                subtitle = listOfNotNull(data.providers.firstOrNull { it.id == logs[i].providerId }?.name, logs[i].note).joinToString(" · ").ifBlank { null },
                leading = { IconTile(Icons.Outlined.History) },
                trailing = if (logs[i].cost != null) ({ AmountColumn(fmt.money(logs[i].cost ?: 0.0)) }) else null,
                divider = i > 0,
            )
        }
    }
    if (doneSheet) JobDoneSheet(job, onDismiss = { doneSheet = false })
}

@Composable
private fun JobDoneSheet(job: MaintenanceJob, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val today = rememberToday()
    var date by remember { mutableStateOf<String?>(today) }
    var cost by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    FormSheet(
        title = stringResource(R.string.jobDoneTitle),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.markJobDone), modifier = Modifier.fillMaxWidth(), onClick = {
                env.houseActions.completeJob(job.id, date ?: today, Amounts.parsePositive(cost), note)
                close()
            })
        },
    ) {
        DateInput(stringResource(R.string.date), date, { date = it })
        AmountInput(stringResource(R.string.cost), cost, { cost = it }, hint = stringResource(R.string.optional))
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}

@Composable
fun JobFormScreen(jobId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val existing = data.jobs.firstOrNull { it.id == jobId }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(existing?.kind ?: JobKind.recurring) }
    var propertyId by rememberSaveable { mutableStateOf(existing?.propertyId ?: settings.activeProperty.takeIf { it != AppSettings.ALL } ?: data.properties.firstOrNull()?.id.orEmpty()) }
    var assetId by rememberSaveable { mutableStateOf(existing?.assetId.orEmpty()) }
    var providerId by rememberSaveable { mutableStateOf(existing?.providerId.orEmpty()) }
    var every by rememberSaveable { mutableStateOf(existing?.everyMonths?.toString().orEmpty()) }
    var nextDue by rememberSaveable { mutableStateOf(existing?.nextDue) }
    var status by rememberSaveable { mutableStateOf(existing?.status ?: JobStatus.open) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)

    fun save() {
        if (title.isBlank()) {
            error = required
            return
        }
        val base = existing ?: MaintenanceJob(Ids.newId("job"))
        env.houseActions.saveJob(
            base.copy(
                title = title.trim(),
                kind = kind,
                propertyId = propertyId,
                assetId = assetId.ifEmpty { null },
                providerId = providerId.ifEmpty { null },
                everyMonths = if (kind == JobKind.recurring) every.trim().toIntOrNull() else null,
                nextDue = nextDue,
                status = status,
                notes = notes.trim().ifEmpty { null },
            ),
        )
        nav.back()
    }

    ListScreen(
        title = stringResource(R.string.addJob),
        onBack = { nav.back() },
        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.saveJob)) } },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.padding(top = Space.sm)) {
                TextInput(stringResource(R.string.jobTitle), title, { title = it }, error = error)
                ChoiceChips(stringResource(R.string.jobKind), JobKind.entries.map { Choice(it, stringResource(jobKindLabel(it))) }, kind) { kind = it }
                if (data.properties.size > 1) {
                    ChoiceChips(stringResource(R.string.property), data.properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
                }
                SelectField(
                    stringResource(R.string.asset),
                    listOf(Choice("", stringResource(R.string.none))) + data.assets.filter { it.propertyId == propertyId }.map { Choice(it.id, it.name) },
                    assetId,
                    { assetId = it },
                )
                SelectField(
                    stringResource(R.string.providerLabel),
                    listOf(Choice("", stringResource(R.string.none))) + data.providers.map { Choice(it.id, it.name) },
                    providerId,
                    { providerId = it },
                )
                if (kind == JobKind.recurring) TextInput(stringResource(R.string.everyMonths), every, { every = it }, keyboardType = KeyboardType.Number)
                DateInput(stringResource(R.string.nextDue), nextDue, { nextDue = it }, optional = true)
                ChoiceChips(stringResource(R.string.status), JobStatus.entries.map { Choice(it, stringResource(jobStatusLabel(it))) }, status) { status = it }
                TextInput(stringResource(R.string.notes), notes, { notes = it }, singleLine = false)
                GradientButton(stringResource(R.string.saveJob), onClick = ::save, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
