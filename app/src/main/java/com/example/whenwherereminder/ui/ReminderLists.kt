package com.example.whenwherereminder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.whenwherereminder.R
import com.example.whenwherereminder.domain.engine.RuleEngine
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import com.example.whenwherereminder.domain.model.SavedLocation
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

internal val dayFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
internal val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun ReminderListScreen(
    reminders: List<Reminder>?,
    busy: Boolean,
    monitoringHeader: @Composable () -> Unit,
    onEdit: (Long) -> Unit,
    onSetEnabled: (Long, Boolean) -> Unit,
    onComplete: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }
    val zone = ZoneId.systemDefault()

    LazyColumn(
        modifier = Modifier.testTag("reminder-list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { monitoringHeader() }
        when {
            reminders == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            reminders.isEmpty() -> item {
                Text(
                    stringResource(R.string.no_reminders),
                    modifier = Modifier.padding(vertical = 20.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> items(reminders, key = { it.id }) { reminder ->
                val window = remember(reminder, zone) {
                    RuleEngine.window(reminder, zone)
                }
                val start = RuleEngine.start(reminder, zone)
                val expired = reminder.mode == ReminderMode.AND && (window == null || now >= window.endMillis)
                val status = when {
                    reminder.completed -> R.string.status_completed
                    !reminder.enabled -> R.string.status_disabled
                    reminder.notified -> R.string.status_notified
                    expired -> R.string.status_expired
                    reminder.mode.usesLocation && reminder.mode != ReminderMode.AND -> R.string.status_active
                    start != null && now >= start -> R.string.status_active
                    else -> R.string.status_scheduled
                }

                ListCard(
                    title = reminder.title,
                    modifier = Modifier.testTag("reminder-${reminder.id}"),
                    busy = busy,
                    onEdit = { onEdit(reminder.id) },
                    editLabel = R.string.edit_reminder,
                    menu = { close ->
                        if (!reminder.completed) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (reminder.enabled) R.string.disable else R.string.enable,
                                        ),
                                    )
                                },
                                onClick = {
                                    close()
                                    onSetEnabled(reminder.id, !reminder.enabled)
                                },
                                enabled = reminder.enabled || !expired,
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mark_complete)) },
                                onClick = {
                                    close()
                                    onComplete(reminder.id)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                close()
                                pendingDelete = reminder.id
                            },
                        )
                    },
                ) {
                    Text(stringResource(reminder.mode.label))
                    val date = reminder.date
                    val startTime = reminder.startTime
                    val endTime = reminder.endTime
                    if (date != null && startTime != null) {
                        Text(
                            if (endTime != null) stringResource(
                                R.string.reminder_schedule, date.format(dayFormat),
                                startTime.format(timeFormat), endTime.format(timeFormat),
                            ) else stringResource(R.string.reminder_at, date.format(dayFormat), startTime.format(timeFormat)),
                        )
                    }
                    reminder.locationName?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        modifier = Modifier.padding(top = 4.dp),
                        shape = MaterialTheme.shapes.small,
                        color = if (status == R.string.status_active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (status == R.string.status_active) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            stringResource(status),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { id ->
        DeleteConfirmation(
            title = R.string.delete_reminder,
            text = R.string.delete_reminder_message,
            onDismiss = { pendingDelete = null },
            onConfirm = { onDelete(id) },
        )
    }
}

@Composable
internal fun SavedLocationsScreen(
    locations: List<SavedLocation>,
    busy: Boolean,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(onClick = { onEdit(0) }, enabled = !busy) {
                Text(stringResource(R.string.add_location))
            }
        }
        if (locations.isEmpty()) item { Text(stringResource(R.string.no_locations)) }
        items(locations, key = { it.id }) { location ->
            ListCard(
                title = location.name,
                busy = busy,
                onEdit = { onEdit(location.id) },
                editLabel = R.string.edit_location,
                menu = { close ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = {
                            close()
                            pendingDelete = location.id
                        },
                    )
                },
            ) {
                Text(stringResource(R.string.location_radius_label, location.radiusMeters))
            }
        }
    }
    pendingDelete?.let { id ->
        DeleteConfirmation(
            title = R.string.delete_location,
            text = R.string.delete_location_message,
            onDismiss = { pendingDelete = null },
            onConfirm = { onDelete(id) },
        )
    }
}

@Composable
private fun ListCard(
    title: String,
    busy: Boolean,
    onEdit: () -> Unit,
    editLabel: Int,
    modifier: Modifier = Modifier,
    menu: @Composable (close: () -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
            Row {
                TextButton(onClick = onEdit, enabled = !busy) { Text(stringResource(editLabel)) }
                Column {
                    TextButton(onClick = { expanded = true }, enabled = !busy) {
                        Text(stringResource(R.string.more_actions))
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        menu { expanded = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteConfirmation(title: Int, text: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
