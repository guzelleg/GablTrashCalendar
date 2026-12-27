package at.gabl.calendar.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import at.gabl.calendar.data.GablRepository
import at.gabl.calendar.data.UserPreferencesStore
import at.gabl.calendar.data.model.UserPreferencesState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZonedDateTime

object ReminderScheduler {

    const val ACTION_PER_PICKUP = "at.gabl.calendar.ACTION_PER_PICKUP_REMINDER"
    const val ACTION_WEEKLY_SUMMARY = "at.gabl.calendar.ACTION_WEEKLY_SUMMARY_REMINDER"

    private const val REQ_PER_PICKUP = 1001
    private const val REQ_WEEKLY_SUMMARY = 1002

    private val syncMutex = Mutex()

    /**
     * Cancels all scheduled reminder alarms in AlarmManager and clears any active notifications
     * posted by the app from the device notification tray.
     */
    fun clearAllReminders(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAlarm(appContext, alarmManager, ACTION_PER_PICKUP, REQ_PER_PICKUP)
        cancelAlarm(appContext, alarmManager, ACTION_WEEKLY_SUMMARY, REQ_WEEKLY_SUMMARY)
        runCatching {
            NotificationManagerCompat.from(appContext).cancelAll()
        }
    }

    /**
     * Shows every reminder that has fallen due since the last sync, then sets the next alarms.
     * Alarms only trigger this function, so a late, cancelled or missed alarm (phone off, force stop,
     * restored backup) is caught up by whichever sync runs next.
     */
    suspend fun syncReminders(
        context: Context,
        repository: GablRepository,
        preferencesStore: UserPreferencesStore
    ) = syncMutex.withLock {
        val now = ZonedDateTime.now(ReminderCalculator.VIENNA_ZONE)
        val state = preferencesStore.getSnapshot()
        val schedules = resolveSchedules(state, repository)
        deliverDueReminders(context.applicationContext, preferencesStore, state, schedules, now)
        preferencesStore.setReminderCheckpoint(now.toInstant())
        scheduleNextAlarms(context.applicationContext, schedules, now)
    }

    /**
     * Runs a settings or address [change]. Reminders due under the old settings are shown first, and
     * the new settings only apply from now on, so a change never triggers reminders for the past.
     */
    suspend fun applyChange(
        context: Context,
        repository: GablRepository,
        preferencesStore: UserPreferencesStore,
        change: suspend () -> Unit
    ) = syncMutex.withLock {
        val appContext = context.applicationContext
        val before = preferencesStore.getSnapshot()
        deliverDueReminders(
            context = appContext,
            preferencesStore = preferencesStore,
            state = before,
            schedules = resolveSchedules(before, repository),
            now = ZonedDateTime.now(ReminderCalculator.VIENNA_ZONE)
        )

        change()

        val now = ZonedDateTime.now(ReminderCalculator.VIENNA_ZONE)
        val after = preferencesStore.getSnapshot()
        preferencesStore.setReminderCheckpoint(now.toInstant())
        scheduleNextAlarms(appContext, resolveSchedules(after, repository), now)
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    private suspend fun resolveSchedules(
        state: UserPreferencesState,
        repository: GablRepository
    ): List<AddressSchedulePair> {
        return state.savedAddresses.filter { it.reminders.enabled }.map { addr ->
            AddressSchedulePair(address = addr, schedule = repository.resolveSchedule(addr))
        }
    }

    private suspend fun deliverDueReminders(
        context: Context,
        preferencesStore: UserPreferencesStore,
        state: UserPreferencesState,
        schedules: List<AddressSchedulePair>,
        now: ZonedDateTime
    ) {
        if (schedules.isEmpty()) return
        val checkpoint = preferencesStore.getReminderCheckpoint()
            ?.atZone(ReminderCalculator.VIENNA_ZONE) ?: return
        val languageCode = state.language.resolveLanguageCode()
        val addressCount = state.savedAddresses.size

        for (due in ReminderCalculator.findDuePerPickupTriggers(checkpoint, now, schedules)) {
            val addressIds = due.itemsByAddress.map { (address, _) -> address.id }
            NotificationHelper.showPerPickupNotification(
                context = context,
                language = state.language,
                pickupDate = due.pickupDate,
                body = ReminderCalculator.formatPerPickupBody(due.itemsByAddress, languageCode, addressCount),
                tag = notificationTag(due.pickupDate, addressIds)
            )
        }

        for (summary in ReminderCalculator.findDueWeeklySummaries(checkpoint, now, schedules)) {
            NotificationHelper.showWeeklySummaryNotification(
                context = context,
                language = state.language,
                pickupCount = summary.entries.size,
                preview = ReminderCalculator.formatWeeklyPreview(summary, languageCode),
                body = ReminderCalculator.formatWeeklyBody(summary, languageCode, addressCount),
                tag = notificationTag(summary.windowStart, summary.entries.map { it.address.id })
            )
        }
    }

    /** Different days or addresses get their own notification instead of replacing each other. */
    private fun notificationTag(date: LocalDate, addressIds: List<String>): String =
        (listOf(date.toString()) + addressIds.distinct().sorted()).joinToString("|")

    private fun scheduleNextAlarms(
        context: Context,
        schedules: List<AddressSchedulePair>,
        now: ZonedDateTime
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAlarm(context, alarmManager, ACTION_PER_PICKUP, REQ_PER_PICKUP)
        cancelAlarm(context, alarmManager, ACTION_WEEKLY_SUMMARY, REQ_WEEKLY_SUMMARY)
        if (schedules.isEmpty()) return

        ReminderCalculator.computeNextPerPickupTrigger(now, schedules)?.let { next ->
            setAlarm(context, alarmManager, ACTION_PER_PICKUP, REQ_PER_PICKUP, next.triggerAt)
        }
        ReminderCalculator.computeNextWeeklyTrigger(now, schedules)?.let { next ->
            setAlarm(context, alarmManager, ACTION_WEEKLY_SUMMARY, REQ_WEEKLY_SUMMARY, next)
        }
    }

    private fun setAlarm(
        context: Context,
        alarmManager: AlarmManager,
        action: String,
        requestCode: Int,
        triggerAt: ZonedDateTime
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAt(context, alarmManager, triggerAt.toInstant().toEpochMilli(), pendingIntent)
    }

    private fun scheduleAt(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        if (canScheduleExactAlarms(context)) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAlarm(
        context: Context,
        alarmManager: AlarmManager,
        action: String,
        requestCode: Int
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
        }
        val existing = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }
}
