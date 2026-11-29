package app.homemanager.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.Project
import app.homemanager.data.model.ProjectKind
import app.homemanager.data.model.ProjectStatus
import app.homemanager.data.settings.AppSettings
import app.homemanager.logic.Amounts
import app.homemanager.logic.Ids
import app.homemanager.logic.ProjectLogic
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.assets.DetailLine
import app.homemanager.ui.common.inProperty
import app.homemanager.ui.components.*
import app.homemanager.ui.expenses.ExpenseRow
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.projectKindLabel
import app.homemanager.ui.format.projectStatusLabel
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.format.propertyNameById
import app.homemanager.ui.navigation.ExpenseFormRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.ProjectDetailRoute
import app.homemanager.ui.navigation.ProjectFormRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space

private fun statusTone(s: ProjectStatus) = when (s) {
    ProjectStatus.idea -> Tone.neutral
    ProjectStatus.planning -> Tone.accent
    ProjectStatus.inProgress -> Tone.warning
    ProjectStatus.done -> Tone.success
}

@Composable
fun ProjectsScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val active = rememberSettings().activeProperty
    val data = rememberStoreState().data
    val projects = data.projects.filter { inProperty(it.propertyId, active) }.sortedBy { it.status.ordinal }
    ListScreen(
        title = stringResource(R.string.projects),
        onBack = { nav.back() },
        actions = { PropertyMenuButton() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.addProject)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { nav.go(ProjectFormRoute()) },
            )
        },
    ) {
        if (projects.isEmpty()) item { EmptyState(Icons.Outlined.Architecture, stringResource(R.string.noProjects)) }
        items(projects.size, key = { projects[it].id }) { i ->
            val p = projects[i]
            val spent = ProjectLogic.spent(p, data.expenses)
            val budget = p.budget
            ListRow(
                title = p.name,
                subtitle = listOf(stringResource(projectKindLabel(p.kind)), propertyNameById(data.properties, p.propertyId)).joinToString(" · "),
                leading = { IconTile(Icons.Outlined.Architecture) },
                trailing = { StatusBadge(stringResource(projectStatusLabel(p.status)), statusTone(p.status)) },
                below = if (budget != null && budget > 0) {
                    {
                        Column(Modifier.padding(top = Space.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ProgressLine((spent / budget).toFloat(), tone = if (spent > budget) Tone.danger else Tone.accent)
                            Text(stringResource(R.string.ofBudget, fmt.money(spent), fmt.money(budget)), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
                        }
                    }
                } else {
                    null
                },
                divider = i > 0,
                onClick = { nav.go(ProjectDetailRoute(p.id)) },
            )
        }
    }
}

@Composable
fun ProjectDetailScreen(projectId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val p = data.projects.firstOrNull { it.id == projectId }
    var addingQuote by remember { mutableStateOf(false) }
    if (p == null) {
        ListScreen(title = "", onBack = { nav.back() }) { item { EmptyState(Icons.Outlined.Architecture, stringResource(R.string.itemRemoved)) } }
        return
    }
    val expenses = data.expenses.filter { it.links?.projectId == p.id }.sortedByDescending { it.date }
    val spent = ProjectLogic.spent(p, data.expenses)
    ListScreen(
        title = p.name,
        onBack = { nav.back() },
        actions = { IconButton(onClick = { nav.go(ProjectFormRoute(p.id)) }) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.edit)) } },
    ) {
        item {
            StatStrip(
                listOf(
                    Stat(stringResource(R.string.budget), p.budget?.let { fmt.money(it) } ?: "—"),
                    Stat(stringResource(R.string.spent), fmt.money(spent), if (p.budget != null && spent > (p.budget ?: 0.0)) Tone.danger else null),
                    Stat(stringResource(R.string.status), stringResource(projectStatusLabel(p.status))),
                ),
                modifier = Modifier.padding(vertical = Space.md),
            )
        }
        val lines = listOfNotNull(
            stringResource(R.string.property) to propertyNameById(data.properties, p.propertyId),
            stringResource(R.string.assetType) to stringResource(projectKindLabel(p.kind)),
            p.start?.let { stringResource(R.string.fromLabel) to fmt.date(it) },
            p.end?.let { stringResource(R.string.endDate) to fmt.date(it) },
            p.notes?.let { stringResource(R.string.notes) to it },
        )
        items(lines.size) { i -> DetailLine(lines[i].first, lines[i].second, i > 0) }

        item { SectionHeader(stringResource(R.string.quotes), action = stringResource(R.string.addQuote), onAction = { addingQuote = true }) }
        items(p.quotes.size, key = { p.quotes[it].id }) { i ->
            val q = p.quotes[i]
            ListRow(
                title = fmt.money(q.amount),
                subtitle = listOfNotNull(data.providers.firstOrNull { it.id == q.providerId }?.name, q.note).joinToString(" · ").ifBlank { null },
                leading = { IconTile(Icons.Outlined.RequestQuote, tone = if (q.accepted == true) Tone.success else Tone.neutral) },
                trailing = {
                    if (q.accepted == true) {
                        StatusBadge(stringResource(R.string.accepted), Tone.success, Icons.Outlined.Check)
                    } else {
                        TextButton(onClick = { env.houseActions.acceptQuote(p.id, q.id) }) { Text(stringResource(R.string.acceptQuote)) }
                    }
                },
                divider = i > 0,
            )
        }
        if (expenses.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.linkedExpenses)) }
            items(expenses.size, key = { expenses[it].id }) { i ->
                ExpenseRow(expenses[i], data.stores, data.categories, i > 0) { nav.go(ExpenseFormRoute(expenses[i].id)) }
            }
        }
    }
    if (addingQuote) QuoteSheet(p, onDismiss = { addingQuote = false })
}

@Composable
private fun QuoteSheet(project: Project, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    val data = rememberStoreState().data
    var providerId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidAmount = stringResource(R.string.invalidAmount)
    FormSheet(
        title = stringResource(R.string.addQuote),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.save), modifier = Modifier.fillMaxWidth(), onClick = {
                val value = Amounts.parsePositive(amount)
                if (value == null) {
                    error = invalidAmount
                } else {
                    env.houseActions.addQuote(project.id, providerId.ifEmpty { null }, value, note)
                    close()
                }
            })
        },
    ) {
        SelectField(stringResource(R.string.providerLabel), listOf(Choice("", stringResource(R.string.none))) + data.providers.map { Choice(it.id, it.name) }, providerId, { providerId = it })
        AmountInput(stringResource(R.string.amount), amount, { amount = it }, error = error)
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}

@Composable
fun ProjectFormScreen(projectId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val data = rememberStoreState().data
    val existing = data.projects.firstOrNull { it.id == projectId }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(existing?.kind ?: ProjectKind.renovation) }
    var status by rememberSaveable { mutableStateOf(existing?.status ?: ProjectStatus.idea) }
    var propertyId by rememberSaveable { mutableStateOf(existing?.propertyId ?: settings.activeProperty.takeIf { it != AppSettings.ALL } ?: data.properties.firstOrNull()?.id.orEmpty()) }
    var budget by rememberSaveable { mutableStateOf(existing?.budget?.let { fmt.number(it).replace(",", "") }.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(existing?.start) }
    var end by rememberSaveable { mutableStateOf(existing?.end) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)

    fun save() {
        if (name.isBlank()) {
            error = required
            return
        }
        val base = existing ?: Project(Ids.newId("prj"))
        env.houseActions.saveProject(
            base.copy(
                name = name.trim(),
                kind = kind,
                status = status,
                propertyId = propertyId,
                budget = Amounts.parsePositive(budget),
                start = start,
                end = end,
                notes = notes.trim().ifEmpty { null },
            ),
        )
        nav.back()
    }

    ListScreen(
        title = stringResource(R.string.addProject),
        onBack = { nav.back() },
        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.padding(top = Space.sm)) {
                TextInput(stringResource(R.string.projectName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Sentences)
                ChoiceChips(stringResource(R.string.assetType), ProjectKind.entries.map { Choice(it, stringResource(projectKindLabel(it))) }, kind) { kind = it }
                ChoiceChips(stringResource(R.string.status), ProjectStatus.entries.map { Choice(it, stringResource(projectStatusLabel(it))) }, status) { status = it }
                if (data.properties.size > 1) {
                    ChoiceChips(stringResource(R.string.property), data.properties.map { Choice(it.id, propertyName(it)) }, propertyId) { propertyId = it }
                }
                AmountInput(stringResource(R.string.budget), budget, { budget = it }, hint = stringResource(R.string.optional))
                DateInput(stringResource(R.string.fromLabel), start, { start = it }, optional = true)
                DateInput(stringResource(R.string.endDate), end, { end = it }, optional = true)
                TextInput(stringResource(R.string.notes), notes, { notes = it }, singleLine = false)
                GradientButton(stringResource(R.string.saveProject), onClick = ::save, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
