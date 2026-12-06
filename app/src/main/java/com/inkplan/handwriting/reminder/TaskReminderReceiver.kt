package com.inkplan.handwriting.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.inkplan.handwriting.MainActivity
import com.inkplan.handwriting.data.PreferencesStore
import com.inkplan.handwriting.i18n.AppStrings
import com.inkplan.handwriting.i18n.stringsFor

class TaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_REMIND) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: return
        val timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL).orEmpty()
        val strings = stringsFor(PreferencesStore(context).appLanguage)

        ensureChannel(context, strings)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (taskId and 0x7FFFFFFFL).toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (timeLabel.isNotBlank()) {
            strings.reminderTimeText(timeLabel)
        } else {
            strings.reminderDefaultText
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle(title)
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context)
            .notify((taskId and 0x7FFFFFFFL).toInt().coerceAtLeast(1), notification)
    }

    private fun ensureChannel(context: Context, strings: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.reminderChannelName,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = strings.reminderChannelDesc
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.inkplan.handwriting.ACTION_REMIND"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        private const val CHANNEL_ID = "inkplan_reminders"
    }
}
