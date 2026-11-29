package app.homemanager.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mail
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.ActivityAction
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.store.DataSource
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.householdName
import app.homemanager.ui.common.rememberIsAdmin
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.IconTile
import app.homemanager.ui.components.KeyValue
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.StaffAvatar
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.activityActionLabel
import app.homemanager.ui.format.collectionLabel
import app.homemanager.ui.format.roleLabel
import app.homemanager.ui.more.SyncCard
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.Tab
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Account and sync (web settings/account.tsx): sync state, invite another Admin, household name. */
@Composable
fun AccountScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val scope = rememberCoroutineScope()
    val settings = rememberSettings()
    val state = rememberStoreState()
    val isAdmin = rememberIsAdmin()
    val household = householdName()
    var code by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val local = state.source == DataSource.sample
    val networkError = stringResource(R.string.networkError)

    FormScreen(title = stringResource(R.string.account), onBack = nav::back) {
        if (local) {
            SoftCard {
                IconTile(Icons.Outlined.CloudOff)
                Text(stringResource(R.string.localModeTitle), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.localModeBody), color = HomeTheme.colors.muted)
            }
            if (env.session.isServerConfigured) {
                GradientButton(stringResource(R.string.connectAccount), onClick = { scope.launch { env.session.signOut() } }, icon = Icons.Outlined.Cloud, modifier = Modifier.fillMaxWidth())
            } else {
                Note(stringResource(R.string.serverNotConfigured), tone = Tone.warning)
            }
            HouseholdNamesForm()
        } else {
            SoftCard {
                IconTile(Icons.Outlined.Cloud, Tone.success)
                Text(stringResource(R.string.cloudModeTitle), style = MaterialTheme.typography.titleMedium)
                KeyValue(stringResource(R.string.email), settings.session?.email.orEmpty())
                KeyValue(stringResource(R.string.household), household)
            }
            SyncCard()
            if (isAdmin) {
                HouseholdNamesForm()
                Text(stringResource(R.string.inviteAdmin), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.inviteBody), color = HomeTheme.colors.muted)
                code?.let { Note(stringResource(R.string.inviteCode, it)) }
                error?.let { Note(it, tone = Tone.warning) }
                GradientButton(stringResource(R.string.inviteAdmin), onClick = {
                    scope.launch {
                        try {
                            code = env.session.createInvite()
                            error = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: networkError
                        }
                    }
                }, icon = Icons.Outlined.Mail, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * The household's name in English and Arabic (web HouseholdNamesForm). The Arabic one is used in
 * Arabic text such as the clearance letter. Saved on the server for a connected Admin, then kept here.
 */
@Composable
private fun HouseholdNamesForm() {
    val env = LocalAppEnv.current
    val scope = rememberCoroutineScope()
    val session = rememberSettings().session
    var name by rememberSaveable { mutableStateOf(session?.householdName.orEmpty()) }
    var nameAr by rememberSaveable { mutableStateOf(session?.householdNameAr.orEmpty()) }
    var message by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val savedText = stringResource(R.string.savedLabel)
    val networkError = stringResource(R.string.networkError)
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        TextInput(stringResource(R.string.householdNameLabel), name, { name = it }, hint = stringResource(R.string.ourHome))
        TextInput(stringResource(R.string.householdNameArLabel), nameAr, { nameAr = it }, hint = stringResource(R.string.householdNameArHint))
        SecondaryButton(stringResource(R.string.save), onClick = {
            scope.launch {
                message = try {
                    env.session.saveHouseholdNames(name, nameAr)
                    true to savedText
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false to (e.message ?: networkError)
                }
            }
        }, modifier = Modifier.fillMaxWidth())
        message?.let { (ok, text) -> Note(text, tone = if (ok) Tone.neutral else Tone.warning) }
    }
}

/** What changed, by whom and when (web settings/activity.tsx). Kept on this device, newest first. */
@Composable
fun ActivityScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val activity = rememberStoreState().activity
    val time = remember { DateTimeFormatter.ofPattern("HH:mm") }
    FormScreen(title = stringResource(R.string.activityLog), onBack = nav::back) {
        if (activity.isEmpty()) Text(stringResource(R.string.activityEmpty), color = HomeTheme.colors.muted)
        androidx.compose.foundation.layout.Column {
            activity.take(200).forEachIndexed { i, a ->
                val at = try {
                    "${fmt.date(a.at.take(10))} · ${Instant.parse(a.at).atZone(ZoneId.systemDefault()).format(time)}"
                } catch (_: Exception) {
                    a.at
                }
                val coll = collectionLabel(a.collection)?.let { stringResource(it) } ?: a.collection
                ListRow(
                    title = "${a.who} ${stringResource(activityActionLabel(a.action))} · $coll",
                    subtitle = listOf(a.label, at).filter { it.isNotBlank() }.joinToString(" · "),
                    leading = {
                        IconTile(
                            when (a.action) {
                                ActivityAction.delete -> Icons.Outlined.Delete
                                ActivityAction.add -> Icons.Outlined.Add
                                ActivityAction.change -> Icons.Outlined.Edit
                            },
                            if (a.action == ActivityAction.delete) Tone.danger else Tone.neutral,
                        )
                    },
                    divider = i > 0,
                )
            }
        }
    }
}

/** Sample-data mode only: see the app as a staff member would (web settings/preview.tsx). */
@Composable
fun PreviewScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val staff = rememberStoreState().data.staff.filter { it.status == StaffStatus.active }
    FormScreen(title = stringResource(R.string.previewAsStaff), onBack = nav::back) {
        Text(stringResource(R.string.previewAsStaffSub), color = HomeTheme.colors.muted)
        androidx.compose.foundation.layout.Column {
            staff.forEachIndexed { i, s ->
                ListRow(
                    title = s.name,
                    subtitle = stringResource(roleLabel(s.role)),
                    leading = { StaffAvatar(s, 44.dp) },
                    divider = i > 0,
                    chevron = true,
                    onClick = {
                        env.session.previewAsStaff(s.id)
                        nav.switchTab(Tab.home)
                    },
                )
            }
        }
    }
}
