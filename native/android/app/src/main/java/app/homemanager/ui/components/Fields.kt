package app.homemanager.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MonthKey
import app.homemanager.logic.Dates
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Space
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun TextInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    singleLine: Boolean = true,
    suffix: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        isError = error != null,
        suffix = suffix?.let { { Text(it) } },
        supportingText = (error ?: hint)?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization),
    )
}

/** Amount in SAR with a numeric keyboard. Arabic digits are accepted when parsing (Amounts.parse). */
@Composable
fun AmountInput(label: String, value: String, onValueChange: (String) -> Unit, error: String? = null, hint: String? = null) {
    TextInput(
        label = label,
        value = value,
        onValueChange = onValueChange,
        error = error,
        hint = hint,
        keyboardType = KeyboardType.Decimal,
        capitalization = KeyboardCapitalization.None,
        suffix = stringResource(R.string.sar),
    )
}

/** A read-only field that opens something when tapped (date picker, list of options). */
@Composable
private fun PickerField(label: String, text: String, icon: @Composable () -> Unit, error: String?, hint: String?, onOpen: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Release) onOpen() }
    }
    OutlinedTextField(
        value = text,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { IconButton(onClick = onOpen) { icon() } },
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } },
        interactionSource = interaction,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun millisOf(iso: IsoDate): Long = Dates.parseIsoDate(iso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun isoOf(millis: Long): IsoDate = Dates.toIsoDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())

/** Date field with the Material date picker. [value] null shows "Not set"; [optional] adds a Clear button. */
@Composable
fun DateInput(
    label: String,
    value: IsoDate?,
    onValueChange: (IsoDate?) -> Unit,
    optional: Boolean = false,
    error: String? = null,
    hint: String? = null,
) {
    val fmt = LocalFmt.current
    var open by remember { mutableStateOf(false) }
    PickerField(
        label = label,
        text = value?.let { fmt.date(it) } ?: "",
        icon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
        error = error,
        hint = hint ?: if (optional) stringResource(R.string.optional) else null,
        onOpen = { open = true },
    )
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = value?.let(::millisOf) ?: millisOf(Dates.todayIso()))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onValueChange(isoOf(it)) }
                    open = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                Row {
                    if (optional) {
                        TextButton(onClick = {
                            onValueChange(null)
                            open = false
                        }) { Text(stringResource(R.string.clear)) }
                    }
                    TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

/** Month field ('YYYY-MM') with a simple year + 12-month picker. */
@Composable
fun MonthInput(label: String, value: MonthKey, onValueChange: (MonthKey) -> Unit, error: String? = null) {
    val fmt = LocalFmt.current
    var open by remember { mutableStateOf(false) }
    PickerField(
        label = label,
        text = if (Dates.isValidMonthKey(value)) fmt.month(value) else "",
        icon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
        error = error,
        hint = null,
        onOpen = { open = true },
    )
    if (open) {
        var year by remember { mutableIntStateOf(Dates.yearOf(value).takeIf { it > 0 } ?: Dates.yearOf(Dates.todayIso())) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.pickMonth)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { year -= 1 }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previousYear))
                        }
                        Text(year.toString(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        IconButton(onClick = { year += 1 }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.nextYear))
                        }
                    }
                    FlowRow(maxItemsInEachRow = 3, horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        for (m in 1..12) {
                            val key = "%04d-%02d".format(year, m)
                            PillChip(fmt.month(key, short = true), key == value) {
                                onValueChange(key)
                                open = false
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

data class Choice<T>(val value: T, val label: String)

/** Small sets of options as chips (method, type, status). */
@Composable
fun <T> ChoiceChips(label: String?, options: List<Choice<T>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            for (o in options) PillChip(o.label, o.value == selected) { onSelect(o.value) }
        }
    }
}

/** Several choices allowed (properties a worker works at). */
@Composable
fun <T> MultiChoiceChips(label: String?, options: List<Choice<T>>, selected: Set<T>, onToggle: (T) -> Unit, error: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelLarge, color = HomeTheme.colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            for (o in options) PillChip(o.label, o.value in selected) { onToggle(o.value) }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

/** Longer lists (store, category, provider, asset): a field that opens a dialog with radio buttons. */
@Composable
fun <T> SelectField(label: String, options: List<Choice<T>>, selected: T, onSelect: (T) -> Unit, hint: String? = null) {
    var open by remember { mutableStateOf(false) }
    PickerField(
        label = label,
        text = options.firstOrNull { it.value == selected }?.label ?: "",
        icon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null) },
        error = null,
        hint = hint,
        onOpen = { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(options) { o ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.RadioButton) {
                                    onSelect(o.value)
                                    open = false
                                }
                                .padding(vertical = Space.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = o.value == selected, onClick = null)
                            Text(o.label, modifier = Modifier.padding(start = Space.sm))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
