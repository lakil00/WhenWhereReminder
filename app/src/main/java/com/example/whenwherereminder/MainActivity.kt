package com.example.whenwherereminder

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.whenwherereminder.ui.ReminderApp
import com.example.whenwherereminder.ui.ReminderViewModel
import com.example.whenwherereminder.ui.theme.WhenWhereReminderTheme

class MainActivity : ComponentActivity() {
    private lateinit var model: ReminderViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[ReminderViewModel::class.java]
        if (savedInstanceState == null) openReminder(intent)
        enableEdgeToEdge()
        setContent {
            WhenWhereReminderTheme {
                ReminderApp(activity = this, model = model)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openReminder(intent)
    }

    override fun onResume() {
        super.onResume()
        model.refreshAccess()
    }

    private fun openReminder(intent: Intent) {
        intent.getStringExtra(EXTRA_REMINDER_ID)?.toLongOrNull()?.takeIf { it > 0 }?.let {
            model.openReminder(it)
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
