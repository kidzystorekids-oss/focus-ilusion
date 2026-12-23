package com.zenith.detox.domain

import com.zenith.detox.data.db.FocusRuleEntity
import com.zenith.detox.data.db.ManagedAppEntity
import com.zenith.detox.data.db.RuleType
import com.zenith.detox.data.prefs.DetoxSettings
import java.time.DayOfWeek
import java.time.LocalDateTime

sealed class AppAccessDecision {
    data object Allowed : AppAccessDecision()
    data class AskEntryTime(val appName: String) : AppAccessDecision()
    data class BreatheDelay(val seconds: Int, val reason: String) : AppAccessDecision()
    data class HardBlocked(val reason: String, val isHardMode: Boolean) : AppAccessDecision()
}

object RuleEngine {

    fun isScheduleActiveNow(rule: FocusRuleEntity, now: LocalDateTime): Boolean {
        if (!rule.isEnabled) return false
        val dayBit = when (now.dayOfWeek) {
            DayOfWeek.MONDAY -> 1 shl 0
            DayOfWeek.TUESDAY -> 1 shl 1
            DayOfWeek.WEDNESDAY -> 1 shl 2
            DayOfWeek.THURSDAY -> 1 shl 3
            DayOfWeek.FRIDAY -> 1 shl 4
            DayOfWeek.SATURDAY -> 1 shl 5
            DayOfWeek.SUNDAY -> 1 shl 6
        }
        if ((rule.daysMask and dayBit) == 0) return false

        val minuteOfDay = now.hour * 60 + now.minute
        return if (rule.startMinuteOfDay <= rule.endMinuteOfDay) {
            minuteOfDay in rule.startMinuteOfDay..rule.endMinuteOfDay
        } else {
            // Overnight schedule (e.g., 23:00 -> 07:00)
            minuteOfDay >= rule.startMinuteOfDay || minuteOfDay <= rule.endMinuteOfDay
        }
    }

    fun evaluateAppAccess(
        packageName: String,
        appConfig: ManagedAppEntity?,
        todayUsageMinutes: Int,
        todayOpensCount: Int,
        activeRules: List<FocusRuleEntity>,
        settings: DetoxSettings,
        now: LocalDateTime = LocalDateTime.now(),
        selfPackage: String = "com.zenith.detox",
        activeSessionGrantUntilMs: Long = 0L,
        cooldownUntilMs: Long = 0L,
        nowEpochMs: Long = System.currentTimeMillis()
    ): AppAccessDecision {
        if (packageName == selfPackage || isSystemEssential(packageName)) {
            return AppAccessDecision.Allowed
        }

        // 1. Global Allow-Only (Whitelist) Mode (#39)
        if (settings.allowOnlyModeActive) {
            val allowed = appConfig?.allowDuringAllowOnly == true
            if (!allowed) {
                return AppAccessDecision.HardBlocked(
                    reason = "Allow-Only Mode active — sirf whitelisted apps allowed hain.",
                    isHardMode = settings.isHardModeCurrentlyLocked
                )
            }
        }

        // 2. Active Focus Rules (#16, #37, #38)
        for (rule in activeRules) {
            if (!isScheduleActiveNow(rule, now)) continue
            val targets = rule.targetPackagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (rule.ruleType == RuleType.ALLOW_ONLY) {
                if (packageName !in targets) {
                    return AppAccessDecision.HardBlocked(
                        reason = "${rule.name} (Allow-Only) active hai.",
                        isHardMode = rule.isHardMode
                    )
                }
            } else if (packageName in targets || targets.isEmpty()) {
                return AppAccessDecision.HardBlocked(
                    reason = "${rule.name} schedule active hai.",
                    isHardMode = rule.isHardMode
                )
            }
        }

        // 3. Daily Time Limit (#3+15, #37)
        if (appConfig != null && appConfig.dailyLimitMinutes > 0 && todayUsageMinutes >= appConfig.dailyLimitMinutes) {
            return AppAccessDecision.HardBlocked(
                reason = "Daily time limit (${appConfig.dailyLimitMinutes}m) poori ho gayi hai.",
                isHardMode = settings.isHardModeCurrentlyLocked
            )
        }

        // 4. Daily Open Count Limit (#37)
        if (appConfig != null && appConfig.dailyOpenLimit > 0 && todayOpensCount >= appConfig.dailyOpenLimit) {
            return AppAccessDecision.HardBlocked(
                reason = "Daily open limit (${appConfig.dailyOpenLimit} opens) poori ho gayi hai.",
                isHardMode = settings.isHardModeCurrentlyLocked
            )
        }

        // 5. Post-Session Cooldown Lock
        if (cooldownUntilMs > nowEpochMs) {
            val remMin = ((cooldownUntilMs - nowEpochMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
            return AppAccessDecision.HardBlocked(
                reason = "Cooldown active hai — ${remMin}m baad dubara khol sakte hain.",
                isHardMode = false
            )
        }

        // 6. Zen Detox App Entry Time Prompt (if not already granted)
        if (settings.entryTimePromptEnabled && appConfig?.askEntryTimePrompt == true && activeSessionGrantUntilMs <= nowEpochMs) {
            return AppAccessDecision.AskEntryTime(appConfig.displayName)
        }

        // 7. Normal Mode Mindful Launch Delay ("Breathe", #63)
        if (appConfig?.enableBreatheDelay == true && settings.breatheDelaySeconds > 0 && activeSessionGrantUntilMs <= nowEpochMs) {
            return AppAccessDecision.BreatheDelay(
                seconds = settings.breatheDelaySeconds,
                reason = "Breathe for ${settings.breatheDelaySeconds}s — kya aapko abhi ye app kholna zaroori hai?"
            )
        }

        return AppAccessDecision.Allowed
    }

    fun calculateWellnessScore(
        totalScreenTimeMinutes: Int,
        habitsCompleted: Int,
        habitsTotal: Int,
        reelsWatched: Int,
        lateNightPickupAfterMidnight: Boolean
    ): Triple<Int, Int, Int> {
        // Focus Score (0..100)
        val screenPenalty = (totalScreenTimeMinutes / 5).coerceAtMost(55)
        val reelPenalty = (reelsWatched * 2).coerceAtMost(25)
        val focusScore = (100 - screenPenalty - reelPenalty).coerceIn(10, 100)

        // Sleep / Rest Score (0..100)
        val sleepScore = if (lateNightPickupAfterMidnight) 62 else 94

        // Habit / Rest combined
        val habitRatio = if (habitsTotal > 0) (habitsCompleted * 100) / habitsTotal else 80
        val restScore = ((habitRatio + sleepScore) / 2).coerceIn(10, 100)

        return Triple(focusScore, sleepScore, restScore)
    }

    fun recommendSmartDailyLimitMinutes(weeklyAvgDailyMinutes: Int): Int {
        return when {
            weeklyAvgDailyMinutes <= 15 -> 15
            weeklyAvgDailyMinutes <= 45 -> (weeklyAvgDailyMinutes * 0.8).toInt()
            weeklyAvgDailyMinutes <= 120 -> (weeklyAvgDailyMinutes * 0.7).toInt()
            else -> 60
        }
    }

    fun isBlockedDomainMatch(urlOrHost: String, blockedDomains: List<String>): String? {
        val clean = urlOrHost.lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .trim()
        if (clean.isBlank()) return null
        return blockedDomains.firstOrNull { domain ->
            val d = domain.lowercase().trim()
            d.isNotEmpty() && (clean == d || clean.endsWith(".$d") || clean.contains(d))
        }
    }

    private fun isSystemEssential(pkg: String): Boolean {
        return pkg in setOf(
            "com.android.systemui",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.phone",
            "com.android.emergency",
            "com.google.android.inputmethod.latin"
        )
    }
}
