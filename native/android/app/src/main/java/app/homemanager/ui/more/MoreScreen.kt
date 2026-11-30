package app.homemanager.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.StaffRole
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.settings.Lang
import app.homemanager.data.settings.SessionKind
import app.homemanager.data.store.DataSource
import app.homemanager.sync.SyncStatus
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.actingStaff
import app.homemanager.ui.common.householdName
import app.homemanager.ui.components.*
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.accentLabel
import app.homemanager.ui.format.kindLabel
import app.homemanager.ui.format.roleLabel
import app.homemanager.ui.format.modeLabel
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.navigation.*
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.settings.AddPropertySheet
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/** More (web (tabs)/more.tsx): manage, properties, account and settings, sample data, sign out. */
@Composable
fun MoreScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val state = rememberStoreState()
    val session = settings.session
    val isAdmin = session?.isAdmin != false
    val me = actingStaff()
    val local = state.source == DataSource.sample
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    var addProperty by remember { mutableStateOf(false) }
    val displayName = if (isAdmin) session?.displayName?.ifBlank { null } ?: session?.email?.ifBlank { null } ?: stringResource(R.string.you) else me?.name.orEmpty()

    ListScreen(title = stringResource(R.string.tabMore)) {
        item {
            OutlineCard(Modifier.padding(top = Space.sm)) {
                ListRow(
                    title = displayName,
                    subtitle = "${stringResource(R.string.household)}: ${householdName()}",
                    leading = { if (me != null && !isAdmin) StaffAvatar(me, 52.dp) else Avatar(displayName.ifBlank { "Me" }, 5, size = 52.dp) },
                    trailing = { StatusBadge(if (isAdmin) stringResource(R.string.admin) else stringResource(roleLabel(me?.role ?: StaffRole.other)), Tone.accent) },
                )
            }
        }

        if (isAdmin) {
            item { SectionHeader(stringResource(R.string.sectionManage)) }
            val features = listOf(
                Triple(Icons.Outlined.Build, R.string.maintenance, MaintenanceRoute() as Any),
                Triple(Icons.Outlined.Phone, R.string.providers, ProvidersRoute as Any),
                Triple(Icons.Outlined.Handyman, R.string.projects, ProjectsRoute as Any),
                Triple(Icons.Outlined.ShoppingCart, R.string.shoppingAndStock, ShoppingRoute as Any),
                Triple(Icons.Outlined.CalendarMonth, R.string.staffCalendar, CalendarRoute as Any),
                Triple(Icons.AutoMirrored.Outlined.Assignment, R.string.staffTasks, TasksRoute as Any),
            )
            items(features.size) { i ->
                val (icon, label, route) = features[i]
                ListRow(title = stringResource(label), leading = { IconTile(icon) }, chevron = true, divider = i > 0, onClick = { nav.go(route) })
            }

            item { SectionHeader(stringResource(R.string.propertiesTitle)) }
            val properties = state.data.properties
            items(properties.size, key = { "p-${properties[it].id}" }) { i ->
                val p = properties[i]
                val count = state.data.staff.count { it.status == StaffStatus.active && p.id in it.propertyIds }
                ListRow(
                    title = propertyName(p),
                    subtitle = "${stringResource(kindLabel(p.kind))} · ${plural(R.plurals.staffAtProperty, count)}",
                    leading = { IconTile(propertyIcon(p.kind)) },
                    divider = i > 0,
                )
            }
            item {
                ListRow(title = stringResource(R.string.addProperty), leading = { IconTile(Icons.Outlined.Add) }, chevron = true, divider = true, onClick = { addProperty = true })
            }
        }

        item { SectionHeader(stringResource(R.string.sectionAccount)) }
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
        if (isAdmin) item { RemindersRow() }
        if (isAdmin) {
            item {
                ListRow(
                    title = stringResource(R.string.account),
                    subtitle = if (local) stringResource(R.string.localModeTitle) else if (state.pendingCount > 0) plural(R.plurals.pendingChanges, state.pendingCount) else stringResource(R.string.cloudModeTitle),
                    leading = { IconTile(if (local) Icons.Outlined.CloudOff else Icons.Outlined.Cloud) },
                    chevron = true,
                    divider = true,
                    onClick = { nav.go(AccountRoute) },
                )
            }
            item { ListRow(title = stringResource(R.string.activityLog), leading = { IconTile(Icons.Outlined.History) }, chevron = true, divider = true, onClick = { nav.go(ActivityRoute) }) }
            if (local) {
                item {
                    ListRow(
                        title = stringResource(R.string.previewAsStaff),
                        subtitle = stringResource(R.string.previewAsStaffSub),
                        leading = { IconTile(Icons.Outlined.Visibility) },
                        chevron = true,
                        divider = true,
                        onClick = { nav.go(PreviewRoute) },
                    )
                }
            }
        } else if (local) {
            item {
                ListRow(
                    title = stringResource(R.string.exitStaffPreview),
                    leading = { IconTile(Icons.Outlined.SwapHoriz) },
                    divider = true,
                    onClick = {
                        env.session.previewAsStaff(null)
                        nav.switchTab(Tab.home)
                    },
                )
            }
        }
        if (state.unreadableCount > 0) item { Note(stringResource(R.string.unreadableRecords), Modifier.padding(top = Space.sm)) }

        if (isAdmin && local) {
            item { SectionHeader(stringResource(R.string.sampleData)) }
            item {
                ListRow(
                    title = stringResource(R.string.resetSample),
                    subtitle = stringResource(R.string.resetSampleBody),
                    leading = { IconTile(Icons.Outlined.Refresh) },
                    chevron = true,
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
                "${stringResource(R.string.appName)} 0.2 · ${stringResource(if (local) R.string.sampleData else R.string.cloudModeTitle)}",
                style = MaterialTheme.typography.bodySmall,
                color = HomeTheme.colors.muted,
                modifier = Modifier.fillMaxWidth().padding(top = Space.xxl),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    if (addProperty) AddPropertySheet(onDismiss = { addProperty = false })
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

/**
 * More › Reminders (same setting as the iOS app): a notification at 9:00 for what Home flags, for
 * Admins, off until turned on here. Turning it on asks for the notification permission first.
 */
@Composable
private fun RemindersRow() {
    val env = LocalAppEnv.current
    val settings = rememberSettings()
    var denied by remember { mutableStateOf(false) }
    val allowed = env.platform.notificationsAllowed()
    val ask = env.platform.rememberNotificationPermission { granted ->
        denied = !granted
        env.settings.update { it.copy(remindersEnabled = granted) }
    }
    val on = settings.remindersEnabled && allowed
    Column {
        ListRow(
            title = stringResource(R.string.remindersToggle),
            subtitle = stringResource(R.string.remindersTitle),
            leading = { IconTile(Icons.Outlined.NotificationsActive) },
            trailing = {
                Switch(checked = on, onCheckedChange = { want ->
                    if (want) ask() else env.settings.update { it.copy(remindersEnabled = false) }
                })
            },
            divider = true,
        )
        Text(stringResource(R.string.remindersNote), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted)
        if (denied || (settings.remindersEnabled && !allowed)) {
            Text(stringResource(R.string.remindersDenied), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.warning, modifier = Modifier.padding(top = Space.sm))
            TextButton(onClick = { env.platform.openNotificationSettings() }) { Text(stringResource(R.string.openSettings)) }
        }
    }
}

/** Sample mode, or the Supabase sync state with "Sync now". */
@Composable
fun SyncCard() {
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
