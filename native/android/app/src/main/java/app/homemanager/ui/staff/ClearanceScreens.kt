package app.homemanager.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import app.homemanager.R
import app.homemanager.data.model.Clearance
import app.homemanager.data.model.ClearanceLine
import app.homemanager.data.model.ClearanceLineKind
import app.homemanager.data.model.Staff
import app.homemanager.data.settings.Lang
import app.homemanager.logic.Amounts
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.Nationalities
import app.homemanager.logic.StaffExtras
import app.homemanager.logic.StaffLogin
import app.homemanager.sync.AuthFailure
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.HouseholdNames
import app.homemanager.ui.common.householdNames
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.RemovedScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.KeyValue
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.OutlineCard
import app.homemanager.ui.components.SIG_H
import app.homemanager.ui.components.SIG_W
import app.homemanager.ui.components.SecondaryButton
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.SignaturePad
import app.homemanager.ui.components.SoftCard
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.format.Fmt
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.roleLabel
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.platform.PlatformServices
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.random.Random

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** The letter's two paragraphs, word for word as the web app writes them (staff/[id]/clearance.tsx). */
internal fun letterText(platform: PlatformServices, staff: Staff, household: HouseholdNames, lastDay: String): Pair<String, String> {
    val en = Fmt(Lang.en, "SAR")
    val ar = Fmt(Lang.ar, "ريال")
    val iq = staff.iqama?.number ?: "—"
    val pp = staff.passport?.number ?: "—"
    val roleEn = platform.stringIn(Lang.en, roleLabel(staff.role)).lowercase()
    val roleAr = platform.stringIn(Lang.ar, roleLabel(staff.role))
    val textEn = "I, ${staff.name}, of ${Nationalities.adjective(staff.nationality, arabic = false)} nationality, holder of iqama no. $iq and passport no. $pp, confirm that I worked for ${household.en} as a $roleEn from ${en.date(staff.startDate)} to ${en.date(lastDay)}. I have received in full all my dues listed below, and I have no further claims against my employer."
    val textAr = "أقر أنا ${staff.name}، الجنسية ${Nationalities.adjective(staff.nationality, arabic = true)}، حامل الإقامة رقم $iq وجواز السفر رقم $pp، بأنني عملت لدى ${household.ar} بمهنة $roleAr من ${ar.date(staff.startDate)} حتى ${ar.date(lastDay)}، وأنني استلمت كامل مستحقاتي المبينة أدناه، ولا يحق لي المطالبة بأي مستحقات أخرى تجاه صاحب العمل."
    return textEn to textAr
}

/** The printable letter: the same HTML the web app prints (the print dialog can save it as a PDF). */
internal fun clearanceHtml(c: Clearance, staff: Staff, text: Pair<String, String>, today: String): String {
    val en = Fmt(Lang.en, "SAR")
    val ar = Fmt(Lang.ar, "ريال")
    val sig = { d: String? ->
        if (d != null) {
            "<svg viewBox=\"0 0 ${SIG_W.toInt()} ${SIG_H.toInt()}\" width=\"240\" height=\"96\"><path d=\"$d\" stroke=\"#111\" stroke-width=\"2.2\" fill=\"none\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/></svg>"
        } else {
            "<div style=\"height:96px\"></div>"
        }
    }
    val rows = c.lines.joinToString("") { l ->
        "<tr><td>${esc(l.labelEn)}</td><td class=\"num\">${if (l.kind == ClearanceLineKind.deducted) "−" else ""}${en.number(l.amount)} SAR</td><td dir=\"rtl\">${esc(l.labelAr)}</td></tr>"
    }
    val net = StaffExtras.clearanceTotal(c)
    val signed = c.signedOn ?: today
    return """<!doctype html><html><head><meta charset="utf-8"><title>Clearance · ${esc(staff.name)}</title>
<style>body{font-family:system-ui,"Segoe UI",Tahoma,sans-serif;margin:32px;color:#111}h1{font-size:20px;margin:0}.cols{display:flex;gap:24px}.cols>div{flex:1}
p{line-height:1.6;font-size:13.5px}table{width:100%;border-collapse:collapse;margin:16px 0;font-size:13px}td{border-bottom:1px solid #ddd;padding:6px 4px}
.num{text-align:center;white-space:nowrap}.tot td{font-weight:700;border-bottom:2px solid #111}.sig{display:flex;justify-content:space-between;margin-top:24px}.sig div{text-align:center;font-size:12px}</style></head><body>
<div class="cols"><div><h1>Final clearance</h1></div><div dir="rtl"><h1>مخالصة نهائية</h1></div></div>
<div class="cols"><div><p>${esc(text.first)}</p></div><div dir="rtl"><p>${esc(text.second)}</p></div></div>
<table>$rows<tr class="tot"><td>Net settlement</td><td class="num">${en.number(net)} SAR</td><td dir="rtl">صافي التسوية</td></tr></table>
${c.notes?.let { "<p>${esc(it)}</p>" } ?: ""}
<div class="sig"><div>${sig(c.employerSignature)}<br>Employer · صاحب العمل</div><div>${sig(c.workerSignature)}<br>${esc(staff.name)} · العامل</div></div>
<p style="font-size:11px;color:#666">${en.date(signed)} · ${ar.date(signed)}</p>
</body></html>"""
}

/**
 * Final clearance letter (مخالصة نهائية), port of staff/[id]/clearance.tsx. The suggested lines are
 * only unpaid salary and loans left; legal amounts (end-of-service, leave pay) are for the Admin
 * to add, with the legal note shown above.
 */
@Composable
fun ClearanceScreen(staffId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val session = rememberSettings().session
    val household = householdNames(session, env.platform.stringIn(Lang.en, R.string.ourHome), env.platform.stringIn(Lang.ar, R.string.ourHome))
    val staff = data.staff.firstOrNull { it.id == staffId }
    if (staff == null) {
        RemovedScreen(nav::back)
        return
    }
    val existing = data.clearances.firstOrNull { it.staffId == staffId }
    var lastDay by rememberSaveable { mutableStateOf<String?>(existing?.lastDay ?: staff.endDate ?: today) }
    val lines = remember(staffId) {
        mutableStateListOf<ClearanceLine>().apply {
            addAll(existing?.lines ?: StaffExtras.defaultClearanceLines(staff, data.staffData, lastDay ?: today) { Ids.newId("cl") })
        }
    }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var employerSig by remember { mutableStateOf(existing?.employerSignature) }
    var workerSig by remember { mutableStateOf(existing?.workerSignature) }
    var saved by remember { mutableStateOf(false) }
    val print = env.platform.rememberPrinter()

    val owed = lines.filter { it.kind == ClearanceLineKind.owed }.sumOf { it.amount }
    val deducted = lines.filter { it.kind == ClearanceLineKind.deducted }.sumOf { it.amount }
    val net = StaffExtras.clearanceTotal(lines.toList())
    val day = lastDay?.takeIf { Dates.isValidIsoDate(it) } ?: today
    val text = letterText(env.platform, staff, household, day)
    fun update(id: String, change: (ClearanceLine) -> ClearanceLine) {
        val i = lines.indexOfFirst { it.id == id }
        if (i >= 0) lines[i] = change(lines[i])
    }
    fun record() = Clearance(
        id = existing?.id ?: Ids.newId("clr"),
        staffId = staff.id,
        createdOn = existing?.createdOn ?: today,
        lastDay = day,
        lines = lines.toList(),
        notes = notes.trim().ifEmpty { null },
        employerSignature = employerSig,
        workerSignature = workerSig,
        signedOn = if (employerSig != null && workerSig != null) existing?.signedOn ?: today else null,
    )

    FormScreen(
        title = stringResource(R.string.clearanceTitle),
        onBack = nav::back,
        footer = {
            SecondaryButton(stringResource(R.string.printPdf), onClick = { print("Clearance · ${staff.name}", clearanceHtml(record(), staff, text, today)) }, icon = Icons.Outlined.Print, modifier = Modifier.weight(1f))
            GradientButton(stringResource(R.string.saveClearance), onClick = {
                env.staffActions.saveClearance(record())
                saved = true
            }, modifier = Modifier.weight(1f))
        },
    ) {
        Text(stringResource(R.string.clearanceSub, staff.name), color = HomeTheme.colors.muted)
        Note(stringResource(R.string.legalNote), tone = Tone.warning)
        DateInput(stringResource(R.string.lastWorkingDay), lastDay, { lastDay = it })

        SectionHeader(stringResource(R.string.owed))
        for (l in lines.toList()) {
            OutlineCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        ChoiceChips(
                            null,
                            listOf(Choice(ClearanceLineKind.owed, stringResource(R.string.owed)), Choice(ClearanceLineKind.deducted, stringResource(R.string.deducted))),
                            l.kind,
                        ) { k -> update(l.id) { it.copy(kind = k) } }
                    }
                    IconButton(onClick = { lines.removeAll { it.id == l.id } }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.delete)) }
                }
                TextInput(stringResource(R.string.lineLabelEn), l.labelEn, { v -> update(l.id) { it.copy(labelEn = v) } })
                TextInput(stringResource(R.string.lineLabelAr), l.labelAr, { v -> update(l.id) { it.copy(labelAr = v) } })
                AmountLine(l) { v -> update(l.id) { it.copy(amount = v) } }
            }
        }
        SecondaryButton(stringResource(R.string.addLine), onClick = { lines.add(ClearanceLine(Ids.newId("cl"), amount = 0.0)) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth())
        Column {
            KeyValue(stringResource(R.string.owed), fmt.money(owed))
            KeyValue(stringResource(R.string.deducted), fmt.minusMoney(deducted))
            KeyValue(stringResource(R.string.netSettlement), fmt.money(net), strong = true)
        }
        TextInput(stringResource(R.string.notes), notes, { notes = it }, hint = stringResource(R.string.optional), singleLine = false)

        SectionHeader(stringResource(R.string.letterPreview))
        SoftCard {
            Text(text.first, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr), textAlign = TextAlign.Left, modifier = Modifier.fillMaxWidth())
            HorizontalDivider(color = HomeTheme.colors.line)
            Text(text.second, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Rtl), textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
        }

        // Signatures are drawn left to right in both languages, like on paper.
        androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.lg)) {
                SignaturePad(stringResource(R.string.employerSignature), employerSig) { employerSig = it }
                SignaturePad("${stringResource(R.string.workerSignature)} · ${staff.name}", workerSig) { workerSig = it }
            }
        }
        existing?.signedOn?.let { Text(stringResource(R.string.signedOnLabel, fmt.date(it)), style = MaterialTheme.typography.bodySmall, color = HomeTheme.colors.muted) }
        if (saved) Note(stringResource(R.string.done))
    }
}

/** Amount field that keeps what was typed (so "12." is not turned into "12"). */
@Composable
private fun AmountLine(line: ClearanceLine, onAmount: (Double) -> Unit) {
    val fmtAmount = if (line.amount % 1.0 == 0.0) line.amount.toLong().toString() else line.amount.toString()
    var text by remember(line.id) { mutableStateOf(fmtAmount) }
    TextInput(
        stringResource(R.string.amount),
        text,
        {
            text = it
            onAmount(Amounts.parse(it) ?: 0.0)
        },
        keyboardType = KeyboardType.Decimal,
        suffix = stringResource(R.string.sar),
    )
}

/** First name in lower-case Latin letters and digits plus two random digits (web suggestUsername). */
internal fun suggestUsername(name: String, random: Random = Random.Default): String {
    val first = name.trim().lowercase().split(Regex("\\s+")).firstOrNull()?.replace(Regex("[^a-z0-9]"), "").orEmpty().ifEmpty { "staff" }
    return "$first.${10 + random.nextInt(89)}"
}

internal fun randomPin(random: Random = Random.Default): String = (100000 + random.nextInt(900000)).toString()

/** Create, reset or remove a staff login: username + 6-digit PIN (web staff/[id]/login.tsx). */
@Composable
fun StaffLoginScreen(staffId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val scope = rememberCoroutineScope()
    val staff = rememberStoreState().data.staff.firstOrNull { it.id == staffId }
    if (staff == null) {
        RemovedScreen(nav::back)
        return
    }
    var username by rememberSaveable { mutableStateOf(staff.username ?: suggestUsername(staff.name)) }
    var pin by rememberSaveable { mutableStateOf(randomPin()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val connected = env.session.isConnected
    val pinInvalid = stringResource(R.string.pinInvalid)
    val usernameInvalid = stringResource(R.string.usernameInvalid)
    val created = stringResource(R.string.loginCreated, staff.name)
    val doneText = stringResource(R.string.done)
    val networkError = stringResource(R.string.networkError)

    fun run(action: String) {
        if (action != "remove" && !StaffLogin.isValidPin(pin)) {
            error = pinInvalid
            return
        }
        if (action == "create" && !StaffLogin.isValidUsername(username)) {
            error = usernameInvalid
            return
        }
        busy = true
        error = null
        scope.launch {
            try {
                val res = env.session.staffLogin(action, staff.id, username, pin.takeIf { action != "remove" }, staff.propertyIds, staff.name)
                when (action) {
                    "create" -> {
                        val userId = (res["userId"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        env.staffActions.setLogin(staff.id, StaffLogin.normalizeUsername(username), userId)
                        message = created
                    }
                    "remove" -> {
                        env.staffActions.setLogin(staff.id, null, null)
                        message = doneText
                    }
                    else -> message = created
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthFailure.Network) {
                error = networkError
            } catch (e: Exception) {
                error = e.message ?: networkError
            } finally {
                busy = false
            }
        }
    }

    FormScreen(
        title = "${stringResource(R.string.staffLogin)} · ${staff.name}",
        onBack = nav::back,
        footer = if (connected && staff.username == null) {
            { GradientButton(stringResource(R.string.createLogin), onClick = { run("create") }, icon = Icons.Outlined.Key, enabled = !busy, modifier = Modifier.fillMaxWidth()) }
        } else {
            null
        },
    ) {
        if (!connected) Note(stringResource(R.string.loginNeedsServer), tone = Tone.warning)
        staff.username?.let { Text(stringResource(R.string.hasLogin, it), style = MaterialTheme.typography.titleMedium) }
        TextInput(
            stringResource(R.string.username),
            username,
            { if (staff.username == null) username = it.lowercase() },
            capitalization = KeyboardCapitalization.None,
        )
        TextInput(stringResource(R.string.pinLabel), pin, { pin = it.filter(Char::isDigit).take(6) }, keyboardType = KeyboardType.NumberPassword, error = error)
        message?.let { m ->
            Note(m)
            if (pin.isNotEmpty()) {
                Column {
                    KeyValue(stringResource(R.string.username), username, strong = true)
                    KeyValue(stringResource(R.string.pinLabel), pin, strong = true)
                }
            }
        }
        if (connected && staff.username != null) {
            SecondaryButton(stringResource(R.string.resetPin), onClick = { run("reset_pin") }, icon = Icons.Outlined.Refresh, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.removeLogin), onClick = { run("remove") }, icon = Icons.Outlined.Delete, danger = true, modifier = Modifier.fillMaxWidth())
        }
    }
}
