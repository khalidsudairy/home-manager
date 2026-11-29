package app.homemanager.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.LeaveType
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskKind
import app.homemanager.data.model.StaffTaskRepeat
import app.homemanager.data.settings.Lang
import app.homemanager.logic.Dates
import app.homemanager.logic.StaffExtras
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.common.currentPersonName
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.DeleteButton
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.ListRow
import app.homemanager.ui.components.MultiChoiceChips
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.PillChip
import app.homemanager.ui.components.SectionHeader
import app.homemanager.ui.components.StaffAvatar
import app.homemanager.ui.components.StatusBadge
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.leaveLabel
import app.homemanager.ui.format.plural
import app.homemanager.ui.format.repeatLabel
import app.homemanager.ui.navigation.LeaveRoute
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.navigation.StockCheckRoute
import app.homemanager.ui.navigation.TaskRoute
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.rememberToday
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import app.homemanager.ui.theme.Tokens
import app.homemanager.ui.theme.tabular
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Add leave (web staff/leave.tsx): the days it covers, and a warning when it overlaps someone else's. */
@Composable
fun LeaveScreen(staffId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val staff = data.staff.filter { it.status == StaffStatus.active }
    var who by rememberSaveable { mutableStateOf(staffId ?: staff.firstOrNull()?.id.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(LeaveType.annual) }
    var start by rememberSaveable { mutableStateOf<String?>(Dates.addDays(today, 7)) }
    var end by rememberSaveable { mutableStateOf<String?>(Dates.addDays(today, 13)) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val s = start
    val e = end
    val valid = Dates.isValidIsoDate(s) && Dates.isValidIsoDate(e) && s != null && e != null && s <= e
    val clashes = if (valid && s != null && e != null) data.leaves.filter { it.staffId != who && StaffExtras.overlaps(it.start, it.end, s, e) } else emptyList()
    val invalid = stringResource(R.string.invalidDate)
    val nameOf = { id: String -> data.staff.firstOrNull { it.id == id }?.name.orEmpty() }

    FormScreen(
        title = stringResource(R.string.addLeave),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.saveLeave), onClick = {
                if (!valid || s == null || e == null || who.isEmpty()) {
                    error = invalid
                } else {
                    env.staffActions.saveLeave(who, type, s, e, note.trim().ifEmpty { null })
                    nav.back()
                }
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        if (staffId == null) {
            ChoiceChips(stringResource(R.string.assignTo), staff.map { Choice(it.id, it.name) }, who) { who = it }
        }
        ChoiceChips(stringResource(R.string.leaveType), LeaveType.entries.map { Choice(it, stringResource(leaveLabel(it))) }, type) { type = it }
        DateInput(stringResource(R.string.fromLabel), start, { start = it })
        DateInput(stringResource(R.string.toLabel), end, { end = it }, error = error)
        if (valid && s != null && e != null) StatusBadge(plural(R.plurals.days, StaffExtras.leaveDays(s, e)), Tone.accent)
        for (c in clashes) {
            if (s == null || e == null) break
            Note(
                stringResource(
                    R.string.overlapWarning,
                    nameOf(who),
                    nameOf(c.staffId),
                    fmt.date(if (c.start > s) c.start else s),
                    fmt.date(if (c.end < e) c.end else e),
                ),
                tone = Tone.warning,
            )
        }
        TextInput(stringResource(R.string.note), note, { note = it }, hint = stringResource(R.string.optional))
    }
}

/** Sunday-first short or narrow weekday names (Saudi week), Gregorian, from a known Sunday (1 Nov 2026). */
fun weekdayNames(lang: Lang, narrow: Boolean): List<String> {
    val locale = if (lang == Lang.ar) Locale.forLanguageTag("ar") else Locale.UK
    return (0..6).map { d ->
        val day = Dates.parseIsoDate("2026-11-0${1 + d}")
        if (narrow) day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale) else day.format(DateTimeFormatter.ofPattern("EEE", locale))
    }
}

/** Month grid of who is off, overlap warnings and upcoming leave (web staff/calendar.tsx). */
@Composable
fun CalendarScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val today = rememberToday()
    val staff = data.staff.filter { it.status == StaffStatus.active }
    var month by rememberSaveable { mutableStateOf(Dates.monthKeyOf(today)) }
    var picked by rememberSaveable { mutableStateOf(today) }
    val first = Dates.parseIsoDate("$month-01")
    val lead = first.dayOfWeek.value % 7
    val daysIn = first.lengthOfMonth()
    val cells: MutableList<String?> = MutableList(lead) { null }
    for (i in 1..daysIn) cells.add("$month-${i.toString().padStart(2, '0')}")
    while (cells.size % 7 != 0) cells.add(null)
    val weekNames = remember(lang) { weekdayNames(lang, narrow = true) }
    val offOn = { d: String -> staff.filter { StaffExtras.onLeave(data.leaves, it.id, d) != null } }
    val overlaps = StaffExtras.leaveOverlaps(data.leaves, today)
    val upcoming = data.leaves.filter { it.end >= today }.sortedBy { it.start }
    val nameOf = { id: String -> staff.firstOrNull { it.id == id }?.name.orEmpty() }
    val c = HomeTheme.colors

    FormScreen(
        title = stringResource(R.string.staffCalendar),
        onBack = nav::back,
        footer = { GradientButton(stringResource(R.string.addLeave), onClick = { nav.go(LeaveRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth()) },
    ) {
        for (o in overlaps) {
            Note(stringResource(R.string.overlapWarning, nameOf(o.a.staffId), nameOf(o.b.staffId), fmt.date(o.start), fmt.date(o.end)), tone = Tone.warning)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedIconButton(onClick = { month = Dates.addMonths(month, -1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.back))
            }
            Text(fmt.month(month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            OutlinedIconButton(onClick = { month = Dates.addMonths(month, 1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.continueLabel))
            }
        }
        Column {
            Row {
                for (w in weekNames) {
                    Text(w, style = MaterialTheme.typography.labelSmall, color = c.muted, modifier = Modifier.weight(1f).padding(bottom = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            for (row in 0 until cells.size / 7) {
                Row {
                    for (d in cells.subList(row * 7, row * 7 + 7)) {
                        if (d == null) {
                            Spacer(Modifier.weight(1f).height(54.dp))
                            continue
                        }
                        val off = offOn(d)
                        val clash = off.size > 1
                        val isToday = d == today
                        val label = fmt.date(d)
                        Column(
                            Modifier
                                .weight(1f)
                                .height(54.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (clash) c.warningSoft else if (d == picked) c.soft else Color.Transparent)
                                .then(if (isToday) Modifier.border(1.5.dp, c.ink, RoundedCornerShape(10.dp)) else Modifier)
                                .clickable { picked = d }
                                .semantics { contentDescription = label }
                                .padding(top = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                (d.substring(8).toIntOrNull() ?: 0).toString(),
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (p in off.take(3)) Box(Modifier.size(6.dp).clip(CircleShape).background(Tokens.gradient(p.hue).second))
                            }
                        }
                    }
                }
            }
        }
        Column {
            Text(fmt.date(picked), style = MaterialTheme.typography.titleSmall)
            val pickedOff = offOn(picked)
            if (pickedOff.isEmpty()) Text(stringResource(R.string.noLeave), color = c.muted)
            for (p in pickedOff) {
                val l = StaffExtras.onLeave(data.leaves, p.id, picked) ?: continue
                ListRow(
                    title = p.name,
                    subtitle = "${stringResource(leaveLabel(l.type))} · ${fmt.date(l.start)} – ${fmt.date(l.end)}",
                    leading = { StaffAvatar(p, 36.dp) },
                )
            }
        }
        Column {
            SectionHeader(stringResource(R.string.upcomingLeave))
            if (upcoming.isEmpty()) Text(stringResource(R.string.noLeave), color = c.muted)
            upcoming.forEachIndexed { i, l ->
                val p = staff.firstOrNull { it.id == l.staffId } ?: return@forEachIndexed
                val current = l.start <= today && today <= l.end
                ListRow(
                    title = p.name,
                    subtitle = "${stringResource(leaveLabel(l.type))} · ${fmt.date(l.start)} – ${fmt.date(l.end)}",
                    leading = { StaffAvatar(p, 40.dp) },
                    trailing = { StatusBadge(if (current) stringResource(R.string.onLeaveToday) else plural(R.plurals.days, StaffExtras.leaveDays(l)), if (current) Tone.warning else Tone.neutral) },
                    divider = i > 0,
                )
            }
        }
    }
}

/**
 * Today's tasks with tick boxes (web components/TaskList.tsx). A stock-check task opens the quick
 * count instead; finishing the count ticks it.
 */
@Composable
fun TaskList(tasks: List<StaffTask>, showWho: Boolean = false, editable: Boolean = false) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val me = currentPersonName()
    if (tasks.isEmpty()) {
        Text(stringResource(R.string.noTasksToday), color = HomeTheme.colors.muted)
        return
    }
    Column {
        tasks.forEachIndexed { i, task ->
            val done = StaffExtras.isDone(data.taskCompletions, task.id, today)
            val toggle = {
                if (done == null && task.kind == StaffTaskKind.stockCheck) {
                    nav.go(StockCheckRoute(task.propertyId, task.id))
                } else {
                    env.staffActions.toggleTask(task, today, me)
                }
            }
            ListRow(
                title = task.title,
                subtitle = listOfNotNull(
                    if (showWho) data.staff.firstOrNull { it.id == task.staffId }?.name else null,
                    done?.let { stringResource(R.string.doneBy, it.doneBy) } ?: stringResource(R.string.notDoneYet),
                ).joinToString(" · "),
                leading = {
                    Box(contentAlignment = Alignment.Center) {
                        Checkbox(checked = done != null, onCheckedChange = { toggle() })
                        if (done == null && task.kind == StaffTaskKind.stockCheck) {
                            Icon(Icons.Outlined.Assignment, contentDescription = null, tint = HomeTheme.colors.muted, modifier = Modifier.size(12.dp))
                        }
                    }
                },
                divider = i > 0,
                onClick = if (editable) ({ nav.go(TaskRoute(taskId = task.id)) }) else toggle,
            )
        }
    }
}

/** Everyone's tasks today (web staff/tasks.tsx). */
@Composable
fun TasksScreen() {
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val data = rememberStoreState().data
    val today = rememberToday()
    val staff = data.staff.filter { it.status == StaffStatus.active }
    FormScreen(
        title = stringResource(R.string.staffTasks),
        onBack = nav::back,
        footer = { GradientButton(stringResource(R.string.addTask), onClick = { nav.go(TaskRoute()) }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth()) },
    ) {
        for (s in staff) {
            val all = data.tasks.filter { it.staffId == s.id && it.active }
            if (all.isEmpty()) continue
            val todays = StaffExtras.tasksForDay(data.tasks, today, s.id)
            val ids = todays.map { it.id }.toSet()
            val done = todays.count { StaffExtras.isDone(data.taskCompletions, it.id, today) != null }
            Column {
                ListRow(
                    title = s.name,
                    subtitle = if (todays.isNotEmpty()) stringResource(R.string.tasksDone, fmt.number(done), fmt.number(todays.size)) else stringResource(R.string.noTasksToday),
                    leading = { StaffAvatar(s, 40.dp) },
                )
                TaskList(todays)
                for (x in all.filter { it.id !in ids }) {
                    ListRow(
                        title = x.title,
                        subtitle = stringResource(repeatLabel(x.repeat)),
                        divider = true,
                        chevron = true,
                        onClick = { nav.go(TaskRoute(taskId = x.id)) },
                    )
                }
            }
        }
    }
}

/** Add or edit a task (web staff/task.tsx): daily, on certain weekdays, or once; optionally a stock check. */
@Composable
fun TaskFormScreen(taskId: String?, staffId: String?) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val lang = rememberSettings().lang
    val data = rememberStoreState().data
    val today = rememberToday()
    val staff = data.staff.filter { it.status == StaffStatus.active }
    val existing = data.tasks.firstOrNull { it.id == taskId }
    var who by rememberSaveable { mutableStateOf(existing?.staffId ?: staffId ?: staff.firstOrNull()?.id.orEmpty()) }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var repeat by rememberSaveable { mutableStateOf(existing?.repeat ?: StaffTaskRepeat.daily) }
    var days by rememberSaveable { mutableStateOf(existing?.weekdays ?: listOf(0, 1, 2, 3, 4)) }
    var due by rememberSaveable { mutableStateOf<String?>(existing?.dueDate ?: today) }
    var stockCheck by rememberSaveable { mutableStateOf(existing?.kind == StaffTaskKind.stockCheck) }
    var error by remember { mutableStateOf<String?>(null) }
    val names = remember(lang) { weekdayNames(lang, narrow = false) }
    val required = stringResource(R.string.required)
    val invalid = stringResource(R.string.invalidDate)

    FormScreen(
        title = stringResource(R.string.addTask),
        onBack = nav::back,
        footer = {
            GradientButton(stringResource(R.string.saveTask), onClick = {
                val person = staff.firstOrNull { it.id == who }
                val d = due
                when {
                    title.isBlank() || person == null -> error = required
                    repeat == StaffTaskRepeat.once && (d == null || !Dates.isValidIsoDate(d)) -> error = invalid
                    else -> {
                        env.staffActions.saveTask(existing, who, existing?.propertyId ?: person.mainPropertyId, title.trim(), repeat, days, d, stockCheck)
                        nav.back()
                    }
                }
            }, modifier = Modifier.fillMaxWidth())
        },
    ) {
        ChoiceChips(stringResource(R.string.assignTo), staff.map { Choice(it.id, it.name) }, who) { who = it }
        TextInput(stringResource(R.string.taskTitle), title, { title = it }, error = error)
        ChoiceChips(stringResource(R.string.repeatLabel), StaffTaskRepeat.entries.map { Choice(it, stringResource(repeatLabel(it))) }, repeat) { repeat = it }
        if (repeat == StaffTaskRepeat.weekly) {
            MultiChoiceChips(stringResource(R.string.onDays), (0..6).map { Choice(it, names[it]) }, days.toSet(), { d ->
                days = if (d in days) days - d else days + d
            })
        }
        if (repeat == StaffTaskRepeat.once) DateInput(stringResource(R.string.date), due, { due = it })
        Row { PillChip(stringResource(R.string.countTitle), stockCheck) { stockCheck = !stockCheck } }
        if (existing != null) {
            DeleteButton(onDelete = {
                env.staffActions.deleteTask(existing.id)
                nav.back()
            })
        }
    }
}
