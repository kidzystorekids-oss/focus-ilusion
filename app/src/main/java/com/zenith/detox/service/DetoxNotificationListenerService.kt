package com.zenith.detox.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.zenith.detox.data.db.CapturedNotificationEntity
import com.zenith.detox.data.db.NotificationBucket
import com.zenith.detox.data.db.ZenithDatabase
import com.zenith.detox.data.prefs.DetoxPreferences
import com.zenith.detox.domain.RuleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class DetoxNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return
        if (sbn.isOngoing) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        scope.launch {
            val db = ZenithDatabase.getInstance(applicationContext)
            val prefs = DetoxPreferences(applicationContext)
            val settings = prefs.settingsFlow.first()
            val rules = db.focusRuleDao().getEnabledSync()
            val now = LocalDateTime.now()

            val focusNotifBlockActive = settings.isHardModeCurrentlyLocked ||
                rules.any { it.blockNotifications && RuleEngine.isScheduleActiveNow(it, now) }

            val isEssential = isEssentialNotification(pkg, title, text)
            val appLabel = resolveAppLabel(pkg)

            val bucket = when {
                isEssential -> NotificationBucket.ESSENTIAL
                focusNotifBlockActive -> {
                    cancelNotification(sbn.key)
                    NotificationBucket.BLOCKED
                }
                settings.notificationDigestEnabled -> {
                    cancelNotification(sbn.key)
                    NotificationBucket.DIGEST_SUMMARY
                }
                else -> NotificationBucket.ESSENTIAL
            }

            db.capturedNotificationDao().insert(
                CapturedNotificationEntity(
                    packageName = pkg,
                    appName = appLabel,
                    title = title,
                    text = text,
                    timestampMs = sbn.postTime,
                    bucket = bucket,
                    isRead = bucket == NotificationBucket.ESSENTIAL
                )
            )
        }
    }

    private fun isEssentialNotification(pkg: String, title: String, text: String): Boolean {
        if (pkg in ESSENTIAL_PACKAGES) return true
        val combined = "$title $text".lowercase()
        return ESSENTIAL_KEYWORDS.any { combined.contains(it) }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            packageManager.getApplicationLabel(info).toString()
        }.getOrElse { pkg.substringAfterLast('.') }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val ESSENTIAL_PACKAGES = setOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.android.calendar",
            "com.google.android.calendar"
        )

        private val ESSENTIAL_KEYWORDS = listOf(
            "otp", "verification code", "one-time password", "incoming call", "missed call", "alarm", "urgent"
        )
    }
}
