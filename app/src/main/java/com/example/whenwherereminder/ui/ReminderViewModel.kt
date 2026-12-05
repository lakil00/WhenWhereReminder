package com.example.whenwherereminder.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.whenwherereminder.R
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.SavedLocation
import com.example.whenwherereminder.trigger.ReminderRuntime
import com.example.whenwherereminder.trigger.MonitoringControl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class ReminderViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RoomReminderRepository.create(application)
    private val runtime = ReminderRuntime(application)

    val reminders = repository.reminders.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val locations = repository.locations.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _accessRefresh = MutableStateFlow(0)
    val accessRefresh = _accessRefresh.asStateFlow()
    private val _openReminder = MutableStateFlow<Long?>(null)
    val openReminder = _openReminder.asStateFlow()

    private val _operation = MutableStateFlow(Operation())
    val operation = _operation.asStateFlow()

    fun refreshAccess() {
        _accessRefresh.value += 1
        MonitoringControl.restoreDisplay(getApplication<Application>())
        MonitoringControl.requestRefresh()
        runtime.reconcile()
    }

    fun openReminder(id: Long) {
        _openReminder.value = id
    }

    fun acknowledgeReminder() {
        _openReminder.value = null
    }

    fun clearOperation() {
        _operation.value = Operation()
    }

    fun saveReminder(reminder: Reminder) = perform {
        repository.saveReminder(reminder)
        Operation(closeReminderEditor = true)
    }

    fun setEnabled(id: Long, enabled: Boolean) = perform {
        repository.setEnabled(id, enabled)
        Operation()
    }

    fun completeReminder(id: Long) = perform {
        repository.completeReminder(id)
        Operation()
    }

    fun deleteReminder(id: Long) = perform {
        repository.deleteReminder(id)
        Operation()
    }

    fun saveLocation(location: SavedLocation) = perform {
        Operation(savedLocationId = repository.saveLocation(location))
    }

    fun deleteLocation(id: Long) = perform {
        val removed = repository.deleteLocation(id)
        Operation(message = if (removed) null else R.string.location_in_use)
    }

    private fun perform(action: suspend () -> Operation) {
        if (_operation.value.busy) return
        _operation.value = Operation(busy = true)
        viewModelScope.launch {
            _operation.value = try {
                val result = action()
                runtime.reconcile()
                result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Operation(message = R.string.operation_failed)
            }
        }
    }

    data class Operation(
        val busy: Boolean = false,
        @param:StringRes val message: Int? = null,
        val closeReminderEditor: Boolean = false,
        val savedLocationId: Long? = null,
    )
}
