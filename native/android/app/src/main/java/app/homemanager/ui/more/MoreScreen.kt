package app.homemanager.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.settings.Lang
import app.homemanager.data.settings.SessionKind
import app.homemanager.data.store.DataSource
import app.homemanager.sync.SyncStatus
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.householdName
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.accentLabel
import app.homemanager.ui.format.modeLabel
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.navigation.*
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/** Other features, then account, appearance, language, sync, sample data and sign out. */
@Composable
fun MoreScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val settings = rememberSettings()
    val state = rememberStoreState()
    val session = settings.session
    val isAdmin = session?.isAdmin != false
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }

    ListScreen(title = stringResource(R.string.tabMore)) {
        item {
            OutlineCard {
                ListRow(
                    title = session?.email?.ifBlank { null } ?: householdName(),
                    subtitle = "${stringResource(R.string.household)}: ${householdName()}",
                    leading = { Avatar(session?.displayName?.ifBlank { null } ?: session?.email ?: "Me", 5, size = 52.dp) },
                    trailing = { StatusBadge(stringResource(if (isAdmin) R.string.admin else R.string.staffBadge), Tone.accent) },
                )
            }
        }

        item { SectionHeader(stringResource(R.string.sectionManage)) }
        val features = buildList {
            if (isAdmin) add(Triple(Icons.Outlined.Build, R.string.maintenance, MaintenanceRoute as Any))
            if (isAdmin) add(Triple(Icons.Outlined.Engineering, R.string.providers, ProvidersRoute as Any))
            if (isAdmin) add(Triple(Icons.Outlined.Architecture, R.string.projects, ProjectsRoute as Any))
            if (isAdmin) add(Triple(Icons.Outlined.ShoppingCart, R.string.shoppingAndStock, ShoppingRoute as Any))
            if (isAdmin) add(Triple(Icons.Outlined.Store, R.string.segStores, StoresRoute as Any))
        }
        items(features.size) { i ->
            val (icon, label, route) = features[i]
            ListRow(title = stringResource(label), leading = { IconTile(icon) }, chevron = true, divider = i > 0, onClick = { nav.go(route) })
        }

        item { SectionHeader(stringResource(R.string.settingsTitle)) }
        item {
            ListRow(
                title = stringResource(R.string.appearance),
                subtitle = "${stringResource(accentLabel(settings.accent))} · ${stringResource(modeLabel(settings.mode))}",
                leading = { IconTile(Icons.Outlined.Palette) },
                chevron = true,
                onClick = { nav.go(AppearanceRoute) },
            )
        }
        item {
            ListRow(
                title = stringResource(R.string.language),
                subtitle = stringResource(if (settings.lang == Lang.ar) R.string.languageArabic else R.string.languageEnglish),
                leading = { IconTile(Icons.Outlined.Language) },
                chevron = true,
                divider = true,
                onClick = { nav.go(LanguageRoute) },
            )
        }
        if (isAdmin) {
            item {
                ListRow(
                    title = stringResource(R.string.propertiesTitle),
                    subtitle = fmt.listJoin(state.data.properties.take(3).map { propertyName(it) }),
                    leading = { IconTile(Icons.Outlined.HomeWork) },
                    chevron = true,
                    divider = true,
                    onClick = { nav.go(PropertiesRoute) },
                )
            }
        }

        item { SectionHeader(stringResource(R.string.account)) }
        item { SyncCard() }
        if (state.unreadableCount > 0) item { Note(stringResource(R.string.unreadableRecords), Modifier.padding(top = Space.sm)) }
        if (state.source == DataSource.sample) {
            item {
                ListRow(
                    title = stringResource(R.string.resetSample),
                    subtitle = stringResource(R.string.resetSampleBody),
                    leading = { IconTile(Icons.Outlined.Refresh) },
                    onClick = { confirmReset = true },
                )
            }
        }
        item {
            ListRow(
                title = stringResource(R.string.signOut),
                leading = { IconTile(Icons.AutoMirrored.Outlined.Logout) },
                divider = true,
                onClick = { scope.launch { env.session.signOut() } },
            )
        }
        item {
            Text(
                "${stringResource(R.string.appName)} 0.1" + if (session?.kind == SessionKind.sample) " · ${stringResource(R.string.sampleData)}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = HomeTheme.colors.muted,
                modifier = Modifier.fillMaxWidth().padding(top = Space.xxl),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.resetSample)) },
            text = { Text(stringResource(R.string.resetSampleBody)) },
            confirmButton = {
                TextButton(onClick = {
                    env.store.resetToSample()
                    env.settings.update { it.copy(activeProperty = "all") }
                    confirmReset = false
                }) { Text(stringResource(R.string.resetConfirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Sample mode, or the Supabase sync state with "Sync now". */
@Composable
private fun SyncCard() {
    val env = LocalAppEnv.current
    val fmt = LocalFmt.current
    val state = rememberStoreState()
    val scope = rememberCoroutineScope()
    val sync = env.sync
    OutlineCard {
        if (state.source == DataSource.sample || sync == null) {
            Text(stringResource(R.string.localModeTitle), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.localModeBody), color = HomeTheme.colors.muted, style = MaterialTheme.typography.bodyMedium)
            if (!env.session.isServerConfigured) Text(stringResource(R.string.serverNotConfigured), color = HomeTheme.colors.muted, style = MaterialTheme.typography.bodySmall)
            if (env.session.isServerConfigured) {
                SecondaryButton(stringResource(R.string.connectAccount), onClick = { scope.launch { env.session.signOut() } }, modifier = Modifier.fillMaxWidth())
            }
        } else {
            val status by sync.status.collectAsStateWithLifecycle()
            Text(stringResource(R.string.cloudModeTitle), style = MaterialTheme.typography.titleMedium)
            val line = when (val s = status) {
                SyncStatus.Syncing -> stringResource(R.string.syncing)
                is SyncStatus.Failed -> stringResource(R.string.syncError, s.message)
                else -> state.lastSyncAt?.let { stringResource(R.string.lastSynced, fmt.date(it.take(10)) + " " + it.drop(11).take(5)) } ?: stringResource(R.string.notSyncedYet)
            }
            Text(line, color = if (status is SyncStatus.Failed) HomeTheme.colors.danger else HomeTheme.colors.muted, style = MaterialTheme.typography.bodyMedium)
            if (state.pendingCount > 0) Text(plural(R.plurals.pendingChanges, state.pendingCount), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.warning)
            SecondaryButton(stringResource(R.string.syncNow), onClick = { scope.launch { sync.syncQuietly() } }, icon = Icons.Outlined.Sync, modifier = Modifier.fillMaxWidth())
        }
    }
}
