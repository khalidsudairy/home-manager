package app.homemanager.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.homemanager.R
import app.homemanager.data.model.Provider
import app.homemanager.data.model.ProviderTrade
import app.homemanager.logic.Ids
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.assets.DetailLine
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.jobStatusLabel
import app.homemanager.ui.format.tradeLabel
import app.homemanager.ui.navigation.JobDetailRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.ProviderDetailRoute
import app.homemanager.ui.navigation.ProviderFormRoute
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space

private fun stars(rating: Double?): String? = rating?.let { "★ " + if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }

@Composable
fun ProvidersScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val data = rememberStoreState().data
    val providers = data.providers.sortedWith(compareBy<Provider> { it.trade.ordinal }.thenBy { it.name.lowercase() })
    ListScreen(
        title = stringResource(R.string.providers),
        onBack = { nav.back() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.addProvider)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { nav.go(ProviderFormRoute()) },
            )
        },
    ) {
        if (providers.isEmpty()) item { EmptyState(Icons.Outlined.Engineering, stringResource(R.string.noProviders)) }
        items(providers.size, key = { providers[it].id }) { i ->
            val p = providers[i]
            ListRow(
                title = p.name,
                subtitle = listOfNotNull(stringResource(tradeLabel(p.trade)), p.company, stars(p.rating)).joinToString(" · "),
                leading = { IconTile(Icons.Outlined.Engineering) },
                trailing = if (p.phone != null) {
                    { IconButton(onClick = { env.platform.dial(p.phone) }) { Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.callLabel)) } }
                } else {
                    null
                },
                divider = i > 0,
                onClick = { nav.go(ProviderDetailRoute(p.id)) },
            )
        }
    }
}

@Composable
fun ProviderDetailScreen(providerId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val p = data.providers.firstOrNull { it.id == providerId }
    if (p == null) {
        ListScreen(title = "", onBack = { nav.back() }) { item { EmptyState(Icons.Outlined.Engineering, stringResource(R.string.itemRemoved)) } }
        return
    }
    val jobs = data.jobs.filter { it.providerId == p.id }
    val logs = data.jobLogs.filter { it.providerId == p.id }
    val lines = listOfNotNull(
        p.company?.let { stringResource(R.string.company) to it },
        p.phone?.let { stringResource(R.string.phone) to it },
        p.notes?.let { stringResource(R.string.notes) to it },
    )
    ListScreen(
        title = p.name,
        onBack = { nav.back() },
        actions = { IconButton(onClick = { nav.go(ProviderFormRoute(p.id)) }) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.edit)) } },
    ) {
        item {
            StatStrip(
                listOf(
                    Stat(stringResource(R.string.trade), stringResource(tradeLabel(p.trade))),
                    Stat(stringResource(R.string.jobsCount), fmt.number(jobs.size)),
                    Stat(stringResource(R.string.totalSpent), fmt.money(logs.sumOf { it.cost ?: 0.0 })),
                ),
                modifier = Modifier.padding(vertical = Space.md),
            )
        }
        p.rating?.takeIf { it > 0 }?.let { r ->
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = Space.sm), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(stringResource(R.string.rating), color = HomeTheme.colors.muted, modifier = Modifier.weight(1f))
                    Stars(r.toInt())
                }
            }
        }
        items(lines.size) { i -> DetailLine(lines[i].first, lines[i].second, true) }
        val phone = p.phone
        if (phone != null) {
            item { GradientButton("${stringResource(R.string.callLabel)} · $phone", onClick = { env.platform.dial(phone) }, icon = Icons.Outlined.Call, modifier = Modifier.fillMaxWidth().padding(top = Space.md)) }
            item {
                var copied by remember { mutableStateOf(false) }
                SecondaryButton(
                    if (copied) stringResource(R.string.copied) else "${stringResource(R.string.copyNumber)} · $phone",
                    onClick = {
                        env.platform.copyText(phone)
                        copied = true
                    },
                    icon = Icons.Outlined.ContentCopy,
                    modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                )
            }
        }
        item { SectionHeader(stringResource(R.string.jobsCount)) }
        if (jobs.isEmpty()) item { Text(stringResource(R.string.noJobs), color = HomeTheme.colors.muted) }
        items(jobs.size) { i ->
            ListRow(
                title = jobs[i].title,
                subtitle = stringResource(jobStatusLabel(jobs[i].status)),
                leading = { IconTile(Icons.Outlined.Build) },
                chevron = true,
                divider = i > 0,
                onClick = { nav.go(JobDetailRoute(jobs[i].id)) },
            )
        }
    }
}

@Composable
fun ProviderFormScreen(providerId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val data = rememberStoreState().data
    val existing = data.providers.firstOrNull { it.id == providerId }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var company by rememberSaveable { mutableStateOf(existing?.company.orEmpty()) }
    var trade by rememberSaveable { mutableStateOf(existing?.trade ?: ProviderTrade.plumber) }
    var phone by rememberSaveable { mutableStateOf(existing?.phone.orEmpty()) }
    var rating by rememberSaveable { mutableIntStateOf(existing?.rating?.toInt() ?: 0) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)

    fun save() {
        if (name.isBlank()) {
            error = required
            return
        }
        val base = existing ?: Provider(Ids.newId("pv"))
        env.houseActions.saveProvider(
            base.copy(
                name = name.trim(),
                company = company.trim().ifEmpty { null },
                trade = trade,
                phone = phone.trim().ifEmpty { null },
                rating = if (rating > 0) rating.toDouble() else null,
                notes = notes.trim().ifEmpty { null },
            ),
        )
        nav.back()
    }

    ListScreen(
        title = stringResource(R.string.addProvider),
        onBack = { nav.back() },
        actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.padding(top = Space.sm)) {
                TextInput(stringResource(R.string.providerName), name, { name = it }, error = error, capitalization = KeyboardCapitalization.Words)
                TextInput(stringResource(R.string.company), company, { company = it }, hint = stringResource(R.string.optional), capitalization = KeyboardCapitalization.Words)
                ChoiceChips(stringResource(R.string.trade), ProviderTrade.entries.map { Choice(it, stringResource(tradeLabel(it))) }, trade) { trade = it }
                TextInput(stringResource(R.string.phone), phone, { phone = it }, keyboardType = KeyboardType.Phone)
                Text(stringResource(R.string.rating), style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
                Stars(rating, onChange = { rating = it }, size = 28.dp)
                TextInput(stringResource(R.string.notes), notes, { notes = it }, singleLine = false)
                GradientButton(stringResource(R.string.saveProvider), onClick = ::save, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
