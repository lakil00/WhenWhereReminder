package com.example.whenwherereminder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.whenwherereminder.R
import com.example.whenwherereminder.domain.engine.TimeWindow
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import com.example.whenwherereminder.domain.model.SavedLocation
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val MILLIS_PER_DAY = 86_400_000L

@Composable
internal fun EditReminderScreen(
    existing: Reminder?,
    locations: List<SavedLocation>,
    newlySavedLocationId: Long?,
    onNewLocationSelected: () -> Unit,
    busy: Boolean,
    onNewLocation: () -> Unit,
    onSave: (Reminder) -> Unit,
    onCancel: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val defaultStart = remember {
        val now = LocalDateTime.now()
        val nextMinute = now.withSecond(0).withNano(0).plusMinutes(1)
        if (nextMinute.plusHours(1).toLocalDate() != now.toLocalDate()) {
            now.toLocalDate().plusDays(1).atTime(9, 0)
        } else {
            nextMinute
        }
    }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    var dateValue by rememberSaveable {
        mutableStateOf((existing?.date ?: defaultStart.toLocalDate()).toString())
    }
    var startValue by rememberSaveable {
        mutableStateOf((existing?.startTime ?: defaultStart.toLocalTime()).toString())
    }
    var endValue by rememberSaveable {
        mutableStateOf((existing?.endTime ?: defaultStart.plusHours(1).toLocalTime()).toString())
    }
    var mode by rememberSaveable { mutableStateOf(existing?.mode ?: ReminderMode.AND) }
    var showModes by remember { mutableStateOf(false) }
    val date = LocalDate.parse(dateValue)
    val start = LocalTime.parse(startValue)
    val end = LocalTime.parse(endValue)
    var selectedId by rememberSaveable { mutableStateOf(existing?.locationId) }
    var keepOriginalTarget by rememberSaveable { mutableStateOf(existing?.mode?.usesLocation == true) }
    var radius by rememberSaveable {
        mutableStateOf((existing?.radiusMeters ?: 250).toString())
    }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var picker by rememberSaveable { mutableIntStateOf(0) }
    var showLocations by remember { mutableStateOf(false) }
    val selection = locations.firstOrNull { it.id == selectedId }

    fun selectLocation(location: SavedLocation) {
        selectedId = location.id
        radius = location.radiusMeters.toString()
        keepOriginalTarget = false
    }

    LaunchedEffect(newlySavedLocationId, locations) {
        if (newlySavedLocationId != null) {
            locations.firstOrNull { it.id == newlySavedLocationId }?.let {
                selectLocation(it)
                onNewLocationSelected()
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.title)) },
            singleLine = true,
            enabled = !busy,
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.description_optional)) },
            minLines = 2,
            enabled = !busy,
        )
        Column(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { showModes = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reminder_mode, stringResource(mode.label)))
            }
            DropdownMenu(expanded = showModes, onDismissRequest = { showModes = false }) {
                ReminderMode.entries.forEach { option ->
                    DropdownMenuItem(text = { Text(stringResource(option.label)) }, onClick = {
                        mode = option
                        error = null
                        showModes = false
                    })
                }
            }
        }
        if (mode.usesTime) {
            OutlinedButton(onClick = { picker = 1 }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.date_label, date.format(dayFormat)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { picker = 2 }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.start_time_label, start.format(timeFormat)))
                }
                if (mode == ReminderMode.AND) OutlinedButton(onClick = { picker = 3 }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.end_time_label, end.format(timeFormat)))
                }
            }
        }
        if (mode.usesLocation) {
            Column(Modifier.fillMaxWidth()) {
                val name = existing?.locationName.takeIf { keepOriginalTarget } ?: selection?.name
                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        showLocations = true
                    },
                    enabled = !busy && locations.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(name?.let { stringResource(R.string.location_label, it) }
                        ?: stringResource(R.string.choose_location))
                }
                DropdownMenu(expanded = showLocations, onDismissRequest = { showLocations = false }) {
                    locations.forEach { location ->
                        DropdownMenuItem(
                            text = { Text(location.name) },
                            onClick = {
                                selectLocation(location)
                                showLocations = false
                            },
                        )
                    }
                }
                TextButton(onClick = onNewLocation, enabled = !busy) {
                    Text(stringResource(R.string.add_location))
                }
            }
            RadiusField(radius = radius, onChange = { radius = it }, enabled = !busy)
        }
        error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val window = TimeWindow.resolve(date, start, end, ZoneId.systemDefault())
                    val meters = radius.trim().toIntOrNull()
                    error = when {
                        title.isBlank() -> R.string.enter_title
                        mode == ReminderMode.AND && window == null -> R.string.invalid_time_range
                        mode == ReminderMode.AND && window != null && window.endMillis <= System.currentTimeMillis() -> R.string.window_expired
                        mode.usesLocation && selection == null -> R.string.choose_location_error
                        mode.usesLocation && (meters == null || meters <= 0) -> R.string.invalid_radius
                        else -> null
                    }
                    if (error == null) {
                        val selected = selection.takeIf { mode.usesLocation }
                        val target = existing?.takeIf { mode.usesLocation && keepOriginalTarget }
                        onSave(
                            Reminder(
                                id = existing?.id ?: 0,
                                title = title.trim(),
                                description = description.trim(),
                                date = date.takeIf { mode.usesTime },
                                startTime = start.takeIf { mode.usesTime },
                                endTime = end.takeIf { mode == ReminderMode.AND },
                                locationId = selected?.id,
                                locationName = target?.locationName ?: selected?.name,
                                latitude = target?.latitude ?: selected?.latitude,
                                longitude = target?.longitude ?: selected?.longitude,
                                radiusMeters = if (mode.usesLocation) checkNotNull(meters) else 250,
                                mode = mode,
                                enabled = existing?.enabled ?: true,
                            ),
                        )
                    }
                },
                enabled = !busy,
            ) {
                Text(stringResource(R.string.save))
            }
            TextButton(onClick = onCancel, enabled = !busy) {
                Text(stringResource(R.string.cancel))
            }
        }
    }

    when (picker) {
        1 -> PickDate(date, onDismiss = { picker = 0 }) { dateValue = it.toString() }
        2 -> PickTime(R.string.start_time, start, onDismiss = { picker = 0 }) {
            startValue = it.toString()
        }
        3 -> PickTime(R.string.end_time, end, onDismiss = { picker = 0 }) {
            endValue = it.toString()
        }
    }
}

@Composable
internal fun RadiusField(radius: String, onChange: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(
        value = radius,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.radius_meters)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        enabled = enabled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDate(value: LocalDate, onDismiss: () -> Unit, onSelected: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = value.toEpochDay() * MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onSelected(LocalDate.ofEpochDay(it / MILLIS_PER_DAY)) }
                    onDismiss()
                },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTime(label: Int, value: LocalTime, onDismiss: () -> Unit, onSelected: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(value.hour, value.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(label)) },
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(onClick = {
                onSelected(LocalTime.of(state.hour, state.minute))
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

internal val ReminderMode.label: Int
    get() = when (this) {
        ReminderMode.AND -> R.string.mode_and
        ReminderMode.TIME -> R.string.mode_time
        ReminderMode.LOCATION -> R.string.mode_location
        ReminderMode.OR -> R.string.mode_or
    }
