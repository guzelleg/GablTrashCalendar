package at.gabl.calendar.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import at.gabl.calendar.GablApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Woken by the reminder alarms. [ReminderScheduler.syncReminders] works out what is due. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? GablApplication ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                ReminderScheduler.syncReminders(
                    context = app,
                    repository = app.repository,
                    preferencesStore = app.preferencesStore
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
