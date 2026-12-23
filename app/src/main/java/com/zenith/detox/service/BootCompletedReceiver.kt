package com.zenith.detox.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenith.detox.domain.HabitReminderWorker

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            HabitReminderWorker.schedule(context)
        }
    }
}
