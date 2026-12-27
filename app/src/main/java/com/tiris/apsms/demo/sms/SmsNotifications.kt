package com.tiris.apsms.demo.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tiris.apsms.demo.MainActivity
import com.tiris.apsms.demo.R

/**
 * Posts user-facing reminders for SMS that need attention.
 *
 * - URGENT: high-importance channel, heads-up + sound/vibration.
 * - TODO: low-importance silent channel, no heads-up, no sound.
 * - NOTICE / MARKETING / SPAM / UNKNOWN: no system notification.
 */
object SmsNotifications {
    const val CHANNEL_URGENT = "sms_urgent_alerts"
    const val CHANNEL_TODO = "sms_todo_reminders"
    private const val CHANNEL_GROUP = "sms_smart_alerts"
    private const val NOTIFICATION_ID = 1001
    private const val TAG = "SmsNotifications"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannelGroup(
            NotificationChannelGroup(
                CHANNEL_GROUP,
                context.getString(R.string.notif_channel_group),
            ),
        )

        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            context.getString(R.string.notif_channel_urgent_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_urgent_desc)
            group = CHANNEL_GROUP
            enableVibration(true)
        }

        val todoChannel = NotificationChannel(
            CHANNEL_TODO,
            context.getString(R.string.notif_channel_todo_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notif_channel_todo_desc)
            group = CHANNEL_GROUP
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannels(listOf(urgentChannel, todoChannel))
    }

    fun show(context: Context, message: SmsMessage) {
        val urgent = message.level == SmsLevel.URGENT
        val todo = message.level == SmsLevel.TODO
        if (!urgent && !todo) return
        if (!canPostNotifications(context)) return

        val appContext = context.applicationContext
        ensureChannels(appContext)

        val title = notificationTitle(appContext, message, urgent)
        val body = notificationBody(appContext, message)
        val channelId = if (urgent) CHANNEL_URGENT else CHANNEL_TODO

        val contentIntent = PendingIntent.getActivity(
            appContext,
            message.id.hashCode(),
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_SMS_ID, message.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(if (urgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)

        if (urgent) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            }
        } else {
            builder.setSilent(true)
            builder.setDefaults(0)
        }

        try {
            NotificationManagerCompat.from(appContext).notify(message.id, NOTIFICATION_ID, builder.build())
        } catch (error: SecurityException) {
            Log.w(TAG, "Unable to post notification without permission", error)
        }
    }

    fun cancel(context: Context, messageId: String) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(messageId, NOTIFICATION_ID)
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun notificationTitle(context: Context, message: SmsMessage, urgent: Boolean): String {
        val category = message.category.trim()
        return when {
            urgent && category.isNotEmpty() ->
                context.getString(R.string.notif_urgent_title_with_category, category)
            urgent -> context.getString(R.string.notif_urgent_title)
            category.isNotEmpty() ->
                context.getString(R.string.notif_todo_title_with_category, category)
            else -> context.getString(R.string.notif_todo_title)
        }
    }

    private fun notificationBody(context: Context, message: SmsMessage): String {
        if (message.category.contains("验证码")) {
            return context.getString(R.string.notif_otp_body)
        }
        val summary = message.summary.trim()
        val action = message.action.trim()
        return when {
            summary.isNotEmpty() && action.isNotEmpty() && message.level == SmsLevel.TODO ->
                context.getString(R.string.notif_todo_body_with_action, summary, action)
            summary.isNotEmpty() -> summary
            else -> context.getString(R.string.notif_default_body)
        }
    }

    const val EXTRA_SMS_ID = "com.tiris.apsms.demo.extra.SMS_ID"
}
