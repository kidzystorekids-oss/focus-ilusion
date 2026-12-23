package com.zenith.detox.domain

import com.zenith.detox.data.db.FocusRuleEntity
import com.zenith.detox.data.db.ManagedAppEntity
import com.zenith.detox.data.db.RuleType
import com.zenith.detox.data.prefs.DetoxSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RuleEngineTest {

    @Test
    fun overnightSchedule_matchesLateNightAndEarlyMorning() {
        val nightRule = FocusRuleEntity(
            name = "Bedtime",
            ruleType = RuleType.SCHEDULE,
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 7 * 60,
            daysMask = 0b1111111,
            isEnabled = true
        )
        assertTrue(RuleEngine.isScheduleActiveNow(nightRule, LocalDateTime.of(2026, 12, 22, 23, 30)))
        assertTrue(RuleEngine.isScheduleActiveNow(nightRule, LocalDateTime.of(2026, 12, 23, 6, 15)))
    }

    @Test
    fun allowOnlyMode_blocksNonWhitelistedApps() {
        val ig = ManagedAppEntity(packageName = "com.instagram.android", originalName = "Instagram", allowDuringAllowOnly = false)
        val dialer = ManagedAppEntity(packageName = "com.example.notes", originalName = "Notes", allowDuringAllowOnly = true)
        val settings = DetoxSettings(allowOnlyModeActive = true, hardModeActiveUntilMs = System.currentTimeMillis() + 60_000)

        val igDecision = RuleEngine.evaluateAppAccess("com.instagram.android", ig, 0, 1, emptyList(), settings)
        val notesDecision = RuleEngine.evaluateAppAccess("com.example.notes", dialer, 0, 1, emptyList(), settings)

        assertTrue(igDecision is AppAccessDecision.HardBlocked)
        assertEquals(AppAccessDecision.Allowed, notesDecision)
    }

    @Test
    fun dailyLimitsAndBreatheDelay_precedenceIsHardThenSoft() {
        val ig = ManagedAppEntity(
            packageName = "com.instagram.android",
            originalName = "Instagram",
            dailyLimitMinutes = 30,
            dailyOpenLimit = 5,
            enableBreatheDelay = true
        )
        val settings = DetoxSettings(breatheDelaySeconds = 7)

        val underLimit = RuleEngine.evaluateAppAccess("com.instagram.android", ig, 10, 2, emptyList(), settings)
        assertTrue(underLimit is AppAccessDecision.BreatheDelay)

        val overTime = RuleEngine.evaluateAppAccess("com.instagram.android", ig, 30, 2, emptyList(), settings)
        assertTrue(overTime is AppAccessDecision.HardBlocked)

        val overOpens = RuleEngine.evaluateAppAccess("com.instagram.android", ig, 10, 5, emptyList(), settings)
        assertTrue(overOpens is AppAccessDecision.HardBlocked)
    }

    @Test
    fun blockedDomainMatch_catchesSubdomainsAndPaths() {
        val domains = listOf("pornhub.com", "reddit.com")
        assertNotNull(RuleEngine.isBlockedDomainMatch("https://www.pornhub.com/video", domains))
        assertNotNull(RuleEngine.isBlockedDomainMatch("old.reddit.com", domains))
        assertNull(RuleEngine.isBlockedDomainMatch("khanacademy.org", domains))
    }

    @Test
    fun wellnessScore_calculatesFocusSleepRestWithinBounds() {
        val (f, s, r) = RuleEngine.calculateWellnessScore(
            totalScreenTimeMinutes = 90,
            habitsCompleted = 3,
            habitsTotal = 3,
            reelsWatched = 4,
            lateNightPickupAfterMidnight = false
        )
        assertTrue(f in 50..100)
        assertEquals(94, s)
        assertTrue(r >= 90)
    }

    @Test
    fun entryTimePrompt_asksBeforeOpeningAndCooldownBlocksAfterExpiry() {
        val ig = ManagedAppEntity(
            packageName = "com.instagram.android",
            originalName = "Instagram",
            askEntryTimePrompt = true
        )
        val settings = DetoxSettings(entryTimePromptEnabled = true)
        val now = 1_700_000_000_000L

        val ask = RuleEngine.evaluateAppAccess(
            packageName = "com.instagram.android",
            appConfig = ig,
            todayUsageMinutes = 5,
            todayOpensCount = 1,
            activeRules = emptyList(),
            settings = settings,
            activeSessionGrantUntilMs = 0L,
            cooldownUntilMs = 0L,
            nowEpochMs = now
        )
        assertTrue(ask is AppAccessDecision.AskEntryTime)

        val granted = RuleEngine.evaluateAppAccess(
            packageName = "com.instagram.android",
            appConfig = ig,
            todayUsageMinutes = 5,
            todayOpensCount = 1,
            activeRules = emptyList(),
            settings = settings,
            activeSessionGrantUntilMs = now + 5 * 60_000L,
            cooldownUntilMs = 0L,
            nowEpochMs = now
        )
        assertEquals(AppAccessDecision.Allowed, granted)

        val cooling = RuleEngine.evaluateAppAccess(
            packageName = "com.instagram.android",
            appConfig = ig,
            todayUsageMinutes = 5,
            todayOpensCount = 1,
            activeRules = emptyList(),
            settings = settings,
            activeSessionGrantUntilMs = 0L,
            cooldownUntilMs = now + 3 * 60_000L,
            nowEpochMs = now
        )
        assertTrue(cooling is AppAccessDecision.HardBlocked)
    }
}
