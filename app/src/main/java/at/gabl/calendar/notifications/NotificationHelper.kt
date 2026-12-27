package at.gabl.calendar.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import at.gabl.calendar.MainActivity
import at.gabl.calendar.R
import at.gabl.calendar.data.model.AppLanguage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object NotificationHelper {

    const val CHANNEL_PICKUP = "pickup_reminders"
    const val CHANNEL_WEEKLY = "weekly_summary"

    private const val NOTIF_ID_PICKUP = 2001
    private const val NOTIF_ID_WEEKLY = 2002

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val pickupChannel = NotificationChannel(
            CHANNEL_PICKUP,
            context.getString(R.string.notif_channel_pickup_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_pickup_desc)
        }

        val weeklyChannel = NotificationChannel(
            CHANNEL_WEEKLY,
            context.getString(R.string.notif_channel_weekly_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_weekly_desc)
        }

        manager.createNotificationChannels(listOf(pickupChannel, weeklyChannel))
    }

    fun localizedContext(context: Context, language: AppLanguage): Context {
        val locale = language.toLocale()
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(locale))
        return context.createConfigurationContext(config)
    }

    fun showPerPickupNotification(
        context: Context,
        language: AppLanguage,
        pickupDate: LocalDate,
        body: String,
        tag: String
    ) {
        if (!hasNotificationPermission(context)) return
        val locCtx = localizedContext(context, language)
        val formattedDate = pickupDate.format(
            DateTimeFormatter.ofPattern("EEE, d. MMM", language.toLocale())
        )
        val title = locCtx.getString(R.string.notif_pickup_title, formattedDate)

        postNotification(
            context = context,
            channelId = CHANNEL_PICKUP,
            notificationId = NOTIF_ID_PICKUP,
            title = title,
            preview = body.replace("\n", " · "),
            body = body,
            tag = tag
        )
    }

    fun showWeeklySummaryNotification(
        context: Context,
        language: AppLanguage,
        pickupCount: Int,
        preview: String,
        body: String,
        tag: String
    ) {
        if (!hasNotificationPermission(context)) return
        val locCtx = localizedContext(context, language)
        val baseTitle = locCtx.getString(R.string.notif_weekly_title)
        val title = if (pickupCount > 1) "$baseTitle ($pickupCount)" else baseTitle

        postNotification(
            context = context,
            channelId = CHANNEL_WEEKLY,
            notificationId = NOTIF_ID_WEEKLY,
            title = title,
            preview = preview,
            body = body,
            tag = tag
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        preview: String,
        body: String,
        tag: String
    ) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_bin)
            .setContentTitle(title)
            // Closed notifications show a single line, so it has to mention every pickup
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(tag, notificationId, notification)
        }
    }
}
