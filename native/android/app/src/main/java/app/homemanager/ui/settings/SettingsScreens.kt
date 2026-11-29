package app.homemanager.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.settings.Accent
import app.homemanager.data.settings.Lang
import app.homemanager.data.settings.ModePref
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.accentLabel
import app.homemanager.ui.format.kindLabel
import app.homemanager.ui.format.modeLabel
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.propertyName
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.Tokens
import app.homemanager.ui.theme.isDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val settingsScope = CoroutineScope(Dispatchers.Default)

/* ---------- Appearance ---------- */

/** Mode cards with mini previews, accent swatches (8 + dynamic on Android 12+), live preview card. */
@Composable
fun AppearanceScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = isDark(settings.mode, systemDark)
    val accents = if (env.platform.supportsDynamicColor) Accent.DESIGN + Accent.dynamic else Accent.DESIGN

    fun change(accent: Accent = settings.accent, mode: ModePref = settings.mode) {
        env.settings.update { it.copy(accent = accent, mode = mode) }
        settingsScope.launch { env.session.pushAppearance(accent, mode, settings.lang) }
    }

    ListScreen(title = stringResource(R.string.appearance), onBack = { nav.back() }) {
        item { Text(stringResource(R.string.appearanceSub), color = HomeTheme.colors.muted) }
        item { SectionHeader(stringResource(R.string.mode)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                for (mode in ModePref.entries) {
                    val on = mode == settings.mode
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Radius.card))
                            .border(if (on) 2.dp else 1.dp, if (on) HomeTheme.colors.ink else HomeTheme.colors.lineStrong, RoundedCornerShape(Radius.card))
                            .clickable(role = Role.RadioButton) { change(mode = mode) }
                            .semantics { selected = on }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MiniPreview(mode)
                        Text(stringResource(modeLabel(mode)), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        item { SectionHeader(stringResource(R.string.accentColor)) }
        item {
            FlowRow(maxItemsInEachRow = 4, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                for (accent in accents) {
                    val on = accent == settings.accent
                    val label = stringResource(accentLabel(accent))
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable(role = Role.RadioButton) { change(accent = accent) }
                            .semantics {
                                selected = on
                                contentDescription = label
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier
                                .border(2.dp, if (on) HomeTheme.colors.ink else Color.Transparent, CircleShape)
                                .padding(3.dp)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(swatchBrush(accent, dark)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) Icon(Icons.Outlined.Check, contentDescription = null, tint = if (accent == Accent.dynamic) MaterialTheme.colorScheme.onPrimary else Tokens.accent(accent, dark).onAccent)
                        }
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (env.platform.supportsDynamicColor) item { Text(stringResource(R.string.dynamicColorHint), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted, modifier = Modifier.padding(top = Space.sm)) }
        item { SectionHeader(stringResource(R.string.previewTitle)) }
        item {
            OutlineCard {
                var on by remember { mutableStateOf(true) }
                ListRow(
                    title = stringResource(R.string.previewReminders),
                    subtitle = stringResource(R.string.previewRemindersSub),
                    leading = { IconTile(Icons.Outlined.Notifications, tone = Tone.accent) },
                    trailing = { Switch(checked = on, onCheckedChange = { on = it }) },
                )
                GradientButton(stringResource(R.string.markPaid), onClick = {}, modifier = Modifier.fillMaxWidth())
            }
        }
        item { Text(stringResource(R.string.savedToAccount), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted, modifier = Modifier.padding(top = Space.md)) }
    }
}

@Composable
private fun swatchBrush(accent: Accent, dark: Boolean): Brush =
    if (accent == Accent.dynamic) {
        Brush.sweepGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.primary))
    } else {
        val v = Tokens.accent(accent, dark)
        Brush.linearGradient(listOf(v.accent, v.accentEnd))
    }

@Composable
private fun MiniPreview(mode: ModePref) {
    val light = Triple(Color(0xFFFFFFFF), Color(0xFFCFCFCF), Color(0xFFE4E4E4))
    val dark = Triple(Color(0xFF161616), Color(0xFF4A4A4A), Color(0xFF333333))
    @Composable
    fun Half(p: Triple<Color, Color, Color>, modifier: Modifier) {
        Column(modifier.background(p.first).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth(0.6f).height(5.dp).clip(CircleShape).background(p.second))
            Box(Modifier.fillMaxWidth(0.4f).height(5.dp).clip(CircleShape).background(p.third))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, HomeTheme.colors.line, RoundedCornerShape(8.dp)),
    ) {
        when (mode) {
            ModePref.system -> {
                Half(light, Modifier.weight(1f).fillMaxHeight())
                Half(dark, Modifier.weight(1f).fillMaxHeight())
            }
            ModePref.light -> Half(light, Modifier.weight(1f).fillMaxHeight())
            ModePref.dark -> Half(dark, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/* ---------- Language ---------- */

@Composable
fun LanguageScreen() {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val settings = rememberSettings()
    ListScreen(title = stringResource(R.string.language), onBack = { nav.back() }) {
        item { Text(stringResource(R.string.languageSub), color = HomeTheme.colors.muted, modifier = Modifier.padding(bottom = Space.md)) }
        for ((lang, label) in listOf(Lang.en to R.string.languageEnglish, Lang.ar to R.string.languageArabic)) {
            item(key = lang.name) {
                ListRow(
                    title = stringResource(label),
                    leading = { RadioButton(selected = settings.lang == lang, onClick = null) },
                    divider = lang == Lang.ar,
                    onClick = {
                        if (settings.lang != lang) {
                            env.settings.update { it.copy(lang = lang) }
                            settingsScope.launch { env.session.pushAppearance(settings.accent, settings.mode, lang) }
                            // Recreates the activity in the new language and direction.
                            env.platform.setLanguage(lang)
                        }
                    },
                )
            }
        }
    }
}

/* ---------- Properties ---------- */

@Composable
fun PropertiesScreen() {
    val nav = LocalAppNav.current
    val data = rememberStoreState().data
    var adding by remember { mutableStateOf(false) }
    ListScreen(
        title = stringResource(R.string.propertiesTitle),
        onBack = { nav.back() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.addProperty)) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                onClick = { adding = true },
            )
        },
    ) {
        items(data.properties.size, key = { data.properties[it].id }) { i ->
            val p = data.properties[i]
            val count = data.staff.count { it.status == StaffStatus.active && p.id in it.propertyIds }
            ListRow(
                title = propertyName(p),
                subtitle = "${stringResource(kindLabel(p.kind))} · ${plural(R.plurals.staffAtProperty, count)}",
                leading = { IconTile(propertyIcon(p.kind)) },
                divider = i > 0,
            )
        }
    }
    if (adding) AddPropertySheet(onDismiss = { adding = false })
}

/** Name (optional: empty shows the kind) and kind. */
@Composable
fun AddPropertySheet(onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(PropertyKind.home) }
    FormSheet(
        title = stringResource(R.string.addProperty),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveProperty), modifier = Modifier.fillMaxWidth(), onClick = {
                env.staffActions.addProperty(name, kind)
                close()
            })
        },
    ) {
        TextInput(stringResource(R.string.propertyName), name, { name = it }, hint = stringResource(R.string.optional), capitalization = KeyboardCapitalization.Words)
        ChoiceChips(stringResource(R.string.propertyKind), PropertyKind.entries.map { Choice(it, stringResource(kindLabel(it))) }, kind) { kind = it }
    }
}
