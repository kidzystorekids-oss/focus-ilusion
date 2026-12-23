package com.zenith.detox.domain

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zenith.detox.MainActivity
import com.zenith.detox.R
import com.zenith.detox.data.db.HabitReminderFrequency
import com.zenith.detox.data.db.ZenithDatabase
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class HabitReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = ZenithDatabase.getInstance(applicationContext)
        val habits = db.habitDao().getAllSync()
        val today = LocalDate.now().toEpochDay()
        val completedIds = db.habitCompletionDao().getForDaySync(today).map { it.habitId }.toSet()
        val now = LocalDateTime.now()

        habits.forEach { habit ->
            if (habit.reminderFrequency == HabitReminderFrequency.NONE) return@forEach
            // #23 Smart Reminder Suppression: stop reminding once completed today
            if (habit.smartSuppress && habit.id in completedIds) return@forEach

            val shouldFire = when (habit.reminderFrequency) {
                HabitReminderFrequency.DAILY -> now.hour == habit.reminderHour
                HabitReminderFrequency.INTERVAL_2H -> (now.hour % 2 == 0) && now.hour in 7..22
                HabitReminderFrequency.WEEKLY -> now.dayOfWeek.value == 1 && now.hour == habit.reminderHour
                HabitReminderFrequency.MONTHLY -> now.dayOfMonth == 1 && now.hour == habit.reminderHour
                HabitReminderFrequency.NONE -> false
            }

            if (shouldFire) {
                sendHabitNotification(habit.id.toInt(), habit.title, habit.isBadHabit)
            }
        }
        return Result.success()
    }

    private fun sendHabitNotification(id: Int, title: String, isBadHabit: Boolean) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "zenith_habit_reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Habit Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
        }
        val tapIntent = Intent(applicationContext, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            applicationContext,
            id,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (isBadHabit) {
            "Stay strong! Log your progress for \"$title\""
        } else {
            "Time for your habit: \"$title\""
        }
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_zenith_launcher)
            .setContentTitle("Zenith Habit Check-in")
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(4000 + id, notification)
    }

    companion object {
        private const val WORK_NAME = "zenith_habit_reminder_hourly"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<HabitReminderWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
