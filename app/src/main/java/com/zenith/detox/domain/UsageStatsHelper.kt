package com.zenith.detox.domain

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import com.zenith.detox.data.db.ManagedAppEntity
import com.zenith.detox.data.db.ProfileTag
import java.util.Calendar

data class AppUsageSummary(
    val packageName: String,
    val todayMinutes: Int,
    val weeklyMinutes: Int
)

object UsageStatsHelper {

    val DEFAULT_REEL_PACKAGES = setOf(
        "com.google.android.youtube",
        "com.instagram.android",
        "com.facebook.katana"
    )

    val DEFAULT_DISTRACTING_PACKAGES = setOf(
        "com.google.android.youtube",
        "com.instagram.android",
        "com.facebook.katana",
        "com.snapchat.android",
        "com.zhiliaoapp.musically",
        "com.twitter.android",
        "com.reddit.frontpage"
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getAppScreenTimeStats(context: Context, packageName: String): Pair<Long, Long> {
        if (!hasUsageStatsPermission(context)) return 0L to 0L
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startOfWeek = now - 7L * 24 * 60 * 60 * 1000

        val todayStats = usm.queryAndAggregateUsageStats(startOfToday, now)
        val weekStats = usm.queryAndAggregateUsageStats(startOfWeek, now)

        val todayMs = todayStats[packageName]?.totalTimeInForeground ?: 0L
        val weekMs = weekStats[packageName]?.totalTimeInForeground ?: 0L
        return todayMs to weekMs
    }

    fun getAllAppsUsageMap(context: Context): Map<String, AppUsageSummary> {
        if (!hasUsageStatsPermission(context)) return emptyMap()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfWeek = now - 7L * 24 * 60 * 60 * 1000

        val todayMap = usm.queryAndAggregateUsageStats(startOfToday, now)
        val weekMap = usm.queryAndAggregateUsageStats(startOfWeek, now)

        val keys = (todayMap.keys + weekMap.keys).toSet()
        return keys.associateWith { pkg ->
            val tMin = ((todayMap[pkg]?.totalTimeInForeground ?: 0L) / 60_000L).toInt()
            val wMin = ((weekMap[pkg]?.totalTimeInForeground ?: 0L) / 60_000L).toInt()
            AppUsageSummary(pkg, tMin, wMin)
        }
    }

    fun getTotalScreenTimeTodayAndWeek(context: Context): Pair<Long, Long> {
        if (!hasUsageStatsPermission(context)) return 0L to 0L
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfWeek = now - 7L * 24 * 60 * 60 * 1000

        val todayStats = usm.queryAndAggregateUsageStats(startOfToday, now)
        val weekStats = usm.queryAndAggregateUsageStats(startOfWeek, now)

        val todayMs = todayStats.values
            .filter { it.packageName != context.packageName }
            .sumOf { it.totalTimeInForeground }
        val weekMs = weekStats.values
            .filter { it.packageName != context.packageName }
            .sumOf { it.totalTimeInForeground }
        return todayMs to weekMs
    }

    fun getLastNightPickupTimestampMs(context: Context): Long {
        if (!hasUsageStatsPermission(context)) return 0L
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
        }
        val windowEnd = cal.timeInMillis
        val windowStart = windowEnd - 6L * 60 * 60 * 1000 // 22:30 -> 04:30
        if (System.currentTimeMillis() < windowStart) return 0L

        val events = usm.queryEvents(windowStart, minOf(windowEnd, System.currentTimeMillis()))
        val event = UsageEvents.Event()
        var lastInteractiveMs = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.SCREEN_INTERACTIVE ||
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            ) {
                if (event.timeStamp > lastInteractiveMs) {
                    lastInteractiveMs = event.timeStamp
                }
            }
        }
        return lastInteractiveMs
    }

    fun queryInstalledLaunchableApps(context: Context): List<ManagedAppEntity> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolved
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val isReelApp = pkg in DEFAULT_REEL_PACKAGES
                val isDistracting = pkg in DEFAULT_DISTRACTING_PACKAGES
                ManagedAppEntity(
                    packageName = pkg,
                    originalName = label,
                    isFavorite = label.lowercase() in setOf("phone", "messages", "whatsapp", "camera", "chrome"),
                    profileTag = if (isDistracting) ProfileTag.PERSONAL else ProfileTag.ALL,
                    allowDuringAllowOnly = label.lowercase() in setOf("phone", "contacts", "messages", "clock", "settings"),
                    enableBreatheDelay = isDistracting,
                    enableUsageBreaker = isDistracting,
                    enableReelEndGate = isReelApp,
                    askEntryTimePrompt = isDistracting
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.originalName.lowercase() }
            .toList()
    }

    fun formatDurationShort(ms: Long): String {
        val totalMinutes = (ms / 60_000L).toInt()
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    }

    fun formatSecondsMmSs(seconds: Long): String {
        val m = seconds / 60
        val s = seconds % 60
        return "%02d:%02d".format(m, s)
    }
}
