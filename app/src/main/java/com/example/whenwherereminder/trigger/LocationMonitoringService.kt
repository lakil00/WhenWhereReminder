package com.example.whenwherereminder.trigger

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.engine.LocationEvidence
import com.example.whenwherereminder.domain.engine.RuleEngine
import java.time.ZoneId
import com.example.whenwherereminder.notification.ReminderNotifications
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class LocationMonitoringService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository by lazy { RoomReminderRepository.create(this) }
    private val alerts by lazy { ReminderNotifications(this) }
    private val statusNotification by lazy { MonitoringNotifications(this) }
    private val client by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val fixes = MutableStateFlow<Location?>(null)
    private var subscription: Job? = null
    private var collectingLocation = false
    private val locationSettings = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = MonitoringControl.requestRefresh()
    }
    private val callbacks = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (collectingLocation) fixes.value = result.lastLocation
        }
    }

    override fun onCreate() {
        super.onCreate()
        val settings = IntentFilter(LocationManager.MODE_CHANGED_ACTION)
        if (Build.VERSION.SDK_INT >= 28) {
            settings.addAction(NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(this, locationSettings, settings, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!MonitoringControl.requested(this) || !MonitoringControl.canMonitor(this)) {
            pauseMonitoring()
            return START_NOT_STICKY
        }
        if (subscription != null) return START_STICKY
        try {
            ServiceCompat.startForeground(
                this, MonitoringNotifications.ONGOING_ID, statusNotification.ongoing(false),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            )
        } catch (_: SecurityException) {
            pauseMonitoring()
            return START_NOT_STICKY
        } catch (_: IllegalStateException) {
            pauseMonitoring()
            return START_NOT_STICKY
        }

        statusNotification.cancelResume()
        MonitoringControl.publish(MonitoringControl.State.Waiting)
        subscription = scope.launch {
            combine(repository.reminders, MonitoringControl.refresh) { reminders, _ -> reminders }
                .collectLatest { reminders ->
                    while (MonitoringControl.requested(this@LocationMonitoringService)) {
                        if (!MonitoringControl.canMonitor(this@LocationMonitoringService)) {
                            pauseMonitoring()
                            break
                        }
                        val now = System.currentTimeMillis()
                        val zone = ZoneId.systemDefault()
                        val pending = reminders.filter(RuleEngine::pending)
                        val locating = pending.any { RuleEngine.locationMayTrigger(it, now, zone) }
                        if (!setCollecting(locating)) break
                        val boundary = pending.mapNotNull { RuleEngine.window(it, zone) }.mapNotNull {
                            when {
                                it.startMillis > now -> it.startMillis
                                it.endMillis > now -> it.endMillis
                                else -> null
                            }
                        }.minOrNull()
                        delay((boundary?.minus(now) ?: 60_000L).coerceIn(1L, 60_000L))
                    }
                }
        }
        scope.launch {
            fixes.collect { fix ->
                if (fix != null && collectingLocation && MonitoringControl.requested(this@LocationMonitoringService)) {
                    evaluate(fix)
                }
            }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun setCollecting(enabled: Boolean): Boolean {
        if (enabled == collectingLocation) return true
        collectingLocation = enabled
        if (enabled) {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15_000L)
                .setMinUpdateIntervalMillis(5_000L)
                .setMaxUpdateAgeMillis(0L)
                .build()
            try {
                client.requestLocationUpdates(request, callbacks, Looper.getMainLooper())
                    .addOnFailureListener {
                        if (collectingLocation) pauseMonitoring()
                    }
            } catch (_: SecurityException) {
                pauseMonitoring()
                return false
            }
        } else {
            client.removeLocationUpdates(callbacks)
            fixes.value = null
        }
        MonitoringControl.publish(if (enabled) MonitoringControl.State.Locating else MonitoringControl.State.Waiting)
        try {
            statusNotification.update(enabled)
        } catch (_: SecurityException) {
            pauseMonitoring()
            return false
        }
        return true
    }

    private suspend fun evaluate(fix: Location) {
        if (!MonitoringControl.canMonitor(this)) return
        val ageMillis = (SystemClock.elapsedRealtimeNanos() - fix.elapsedRealtimeNanos) / 1_000_000
        if (ageMillis !in 0L..30_000L) return
        val now = System.currentTimeMillis()
        val distance = FloatArray(1)
        val zone = ZoneId.systemDefault()
        for (reminder in repository.currentReminders()) {
            if (!RuleEngine.pending(reminder) || !RuleEngine.locationMayTrigger(reminder, now, zone)) continue
            val latitude = reminder.latitude ?: continue
            val longitude = reminder.longitude ?: continue
            Location.distanceBetween(fix.latitude, fix.longitude, latitude, longitude, distance)
            val evidence = LocationEvidence(now - ageMillis, distance[0].toDouble())
            if (RuleEngine.locationEligible(reminder, now, zone, evidence)) {
                deliverReminder(repository, alerts, reminder) { current ->
                    scope.isActive && collectingLocation &&
                        MonitoringControl.requested(this@LocationMonitoringService) &&
                        MonitoringControl.canMonitor(this@LocationMonitoringService) &&
                        RuleEngine.locationEligible(current, System.currentTimeMillis(), ZoneId.systemDefault(), evidence)
                }
            }
        }
    }

    private fun pauseMonitoring() {
        MonitoringControl.publish(
            if (MonitoringControl.requested(this)) MonitoringControl.State.NeedsResume else MonitoringControl.State.Stopped
        )
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        if (collectingLocation) client.removeLocationUpdates(callbacks)
        collectingLocation = false
        unregisterReceiver(locationSettings)
        MonitoringControl.publish(
            if (MonitoringControl.requested(this)) MonitoringControl.State.NeedsResume else MonitoringControl.State.Stopped
        )
        super.onDestroy()
    }
}
