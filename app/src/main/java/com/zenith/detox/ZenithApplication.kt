package com.zenith.detox

import android.app.Application
import com.zenith.detox.data.db.ZenithDatabase
import com.zenith.detox.domain.HabitReminderWorker

class ZenithApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ZenithDatabase.getInstance(this)
        HabitReminderWorker.schedule(this)
    }
}
