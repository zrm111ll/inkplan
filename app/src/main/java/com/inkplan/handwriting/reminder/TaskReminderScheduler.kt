package com.inkplan.handwriting.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.inkplan.handwriting.data.DateUtils
import com.inkplan.handwriting.data.TodoTaskEntity

object TaskReminderScheduler {

    fun sync(context: Context, task: TodoTaskEntity) {
        if (!task.reminderEnabled || task.isDone || task.startTime.isNullOrBlank()) {
            cancel(context, task.id)
            return
        }
        val triggerAt = DateUtils.toEpochMillis(task.date, task.startTime) ?: run {
            cancel(context, task.id)
            return
        }
        if (triggerAt <= System.currentTimeMillis()) {
            cancel(context, task.id)
            return
        }
        schedule(context, task, triggerAt)
    }

    private fun schedule(context: Context, task: TodoTaskEntity, triggerAtMillis: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(
            context = appContext,
            taskId = task.id,
            title = task.title,
            timeLabel = DateUtils.formatTimeRange(task.startTime, task.endTime).orEmpty(),
            createIfMissing = true
        ) ?: return

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun cancel(context: Context, taskId: Long) {
        if (taskId <= 0L) return
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(
            context = appContext,
            taskId = taskId,
            title = "",
            timeLabel = "",
            createIfMissing = false
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun buildPendingIntent(
        context: Context,
        taskId: Long,
        title: String,
        timeLabel: String,
        createIfMissing: Boolean
    ): PendingIntent? {
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMIND
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(TaskReminderReceiver.EXTRA_TITLE, title)
            putExtra(TaskReminderReceiver.EXTRA_TIME_LABEL, timeLabel)
        }
        val flags = if (createIfMissing) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        val requestCode = (taskId and 0x7FFFFFFFL).toInt()
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }
}
