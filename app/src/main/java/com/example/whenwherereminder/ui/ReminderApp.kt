package com.example.whenwherereminder.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.whenwherereminder.R
import com.example.whenwherereminder.notification.ReminderNotifications
import com.example.whenwherereminder.trigger.MonitoringControl

private const val REMINDERS = "reminders"
private const val LOCATIONS = "locations"
private const val REMINDER_EDITOR = "reminderEditor"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderApp(activity: ComponentActivity, model: ReminderViewModel) {
    val reminders by model.reminders.collectAsState()
    val locations by model.locations.collectAsState()
    val operation by model.operation.collectAsState()
    val request by model.openReminder.collectAsState()
    val accessRefresh by model.accessRefresh.collectAsState()
    val monitoring by MonitoringControl.state.collectAsState()

    var screen by rememberSaveable { mutableStateOf(REMINDERS) }
    var reminderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var locationEditorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var newlySavedLocationId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var monitoringError by rememberSaveable { mutableStateOf(false) }
    var missingReminder by rememberSaveable { mutableStateOf(false) }
    val access = rememberReminderAccess(activity, accessRefresh, model::refreshAccess)
    val reminderAlertsEnabled = key(accessRefresh) { ReminderNotifications(activity).canPost() }

    LaunchedEffect(request, reminders) {
        val id = request ?: return@LaunchedEffect
        val current = reminders ?: return@LaunchedEffect
        if (current.any { it.id == id }) {
            screen = REMINDER_EDITOR
            reminderId = id
            locationEditorId = null
            newlySavedLocationId = null
            showSetup = false
        } else {
            missingReminder = true
        }
        model.acknowledgeReminder()
    }

    LaunchedEffect(operation) {
        if (operation.closeReminderEditor) {
            screen = REMINDERS
            reminderId = null
            model.clearOperation()
        }
        operation.savedLocationId?.let { id ->
            if (screen == REMINDER_EDITOR && locationEditorId == 0L) {
                newlySavedLocationId = id
            }
            locationEditorId = null
            model.clearOperation()
        }
    }

    val goBack = {
        screen = REMINDERS
        reminderId = null
        newlySavedLocationId = null
    }
    BackHandler(enabled = screen != REMINDERS) {
        if (!operation.busy) goBack()
    }

    Scaffold(
        floatingActionButton = {
            if (screen == REMINDERS && !operation.busy) {
                FloatingActionButton(onClick = {
                    reminderId = null
                    screen = REMINDER_EDITOR
                }) {
                    Icon(painterResource(R.drawable.ic_add_reminder), stringResource(R.string.new_reminder))
                }
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    val label = when (screen) {
                        LOCATIONS -> R.string.saved_locations
                        REMINDER_EDITOR -> if (reminderId == null) R.string.new_reminder
                            else R.string.edit_reminder
                        else -> R.string.reminders
                    }
                    Text(stringResource(label))
                },
                navigationIcon = {
                    if (screen != REMINDERS) {
                        TextButton(onClick = goBack, enabled = !operation.busy) {
                            Text(stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (screen == REMINDERS) {
                        TextButton(onClick = { screen = LOCATIONS }, enabled = !operation.busy) {
                            Text(stringResource(R.string.locations))
                        }
                    }
                },
            )
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                if (operation.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                when (screen) {
                    LOCATIONS -> SavedLocationsScreen(
                        locations = locations,
                        busy = operation.busy,
                        onEdit = { locationEditorId = it },
                        onDelete = model::deleteLocation,
                    )
                    REMINDER_EDITOR -> {
                        val existing = reminders?.firstOrNull { it.id == reminderId }
                        if (reminderId == null || existing != null) {
                            key(reminderId) {
                                EditReminderScreen(
                                    existing = existing,
                                    locations = locations,
                                    newlySavedLocationId = newlySavedLocationId,
                                    onNewLocationSelected = { newlySavedLocationId = null },
                                    busy = operation.busy,
                                    onNewLocation = { locationEditorId = 0L },
                                    onSave = model::saveReminder,
                                    onCancel = goBack,
                                )
                            }
                        } else if (reminders != null) {
                            Text(stringResource(R.string.reminder_missing), Modifier.padding(24.dp))
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                    else -> ReminderListScreen(
                        reminders = reminders,
                        busy = operation.busy,
                        monitoringHeader = {
                            if (!reminderAlertsEnabled) {
                                TextButton(onClick = access.requestNotifications) {
                                    Text(stringResource(R.string.time_notifications_needed))
                                }
                            }
                            MonitoringSummary(
                                monitoring = monitoring,
                                accessReady = access.ready,
                                onSetup = { showSetup = true },
                                onStart = { if (!MonitoringControl.start(activity)) monitoringError = true },
                                onStop = { MonitoringControl.stop(activity) },
                            )
                        },
                        onEdit = {
                            reminderId = it
                            screen = REMINDER_EDITOR
                        },
                        onSetEnabled = model::setEnabled,
                        onComplete = model::completeReminder,
                        onDelete = model::deleteReminder,
                    )
                }
            }
        }
    }

    locationEditorId?.let { id ->
        val existing = locations.firstOrNull { it.id == id }
        if (id == 0L || existing != null) {
            key(id) {
                EditLocationDialog(
                    activity = activity,
                    existing = existing,
                    busy = operation.busy,
                    access = access,
                    onSave = model::saveLocation,
                    onDismiss = { locationEditorId = null },
                )
            }
        }
    }
    if (showSetup) {
        ReminderSetupDialog(access = access, onDismiss = { showSetup = false })
    }
    val error = operation.message ?: when {
        monitoringError -> R.string.monitoring_start_error
        missingReminder -> R.string.reminder_missing
        else -> null
    }
    error?.let { message ->
        val dismiss = {
            missingReminder = false
            monitoringError = false
            model.clearOperation()
        }
        AlertDialog(
            onDismissRequest = dismiss,
            text = { Text(stringResource(message)) },
            confirmButton = {
                TextButton(onClick = dismiss) { Text(stringResource(R.string.ok)) }
            },
        )
    }
    access.prompt?.let { PermissionRationaleDialog(it) }
}

@Composable
private fun MonitoringSummary(
    monitoring: MonitoringControl.State,
    accessReady: Boolean,
    onSetup: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val running = monitoring == MonitoringControl.State.Waiting || monitoring == MonitoringControl.State.Locating
    val status = when (monitoring) {
        MonitoringControl.State.Stopped -> R.string.monitoring_off
        MonitoringControl.State.Starting -> R.string.monitoring_starting
        MonitoringControl.State.Waiting -> R.string.monitoring_waiting
        MonitoringControl.State.Locating -> R.string.monitoring_active
        MonitoringControl.State.NeedsResume -> R.string.monitoring_resume_detail
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(if (accessReady) status else R.string.setup_needed),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                running -> TextButton(onClick = onStop) { Text(stringResource(R.string.monitoring_stop)) }
                !accessReady -> TextButton(onClick = onSetup) { Text(stringResource(R.string.reminder_setup)) }
                monitoring == MonitoringControl.State.Starting -> Unit
                else -> TextButton(onClick = onStart) {
                    Text(stringResource(if (monitoring == MonitoringControl.State.NeedsResume)
                        R.string.monitoring_resume else R.string.monitoring_start))
                }
            }
        }
    }
}
