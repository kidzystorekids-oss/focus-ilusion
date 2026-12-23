package com.zenith.detox.domain

import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.ProPlanType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrialManagerTest {

    @Test
    fun withinThreeDays_trialIsActiveAndNoPaywall() {
        val now = 1_700_000_000_000L
        val twoDaysAgo = now - (2L * 24 * 60 * 60 * 1000L)
        val settings = DetoxSettings(firstLaunchEpochMs = twoDaysAgo, isProUnlocked = false)

        val status = TrialManager.evaluate(settings, installTimeMs = twoDaysAgo, nowMs = now)
        assertTrue(status.isTrialActive)
        assertFalse(status.isPaywallRequired)
        assertEquals(2, status.daysElapsed)
    }

    @Test
    fun afterThreeDays_paywallIsRequiredUnlessProUnlocked() {
        val now = 1_700_000_000_000L
        val fourDaysAgo = now - (4L * 24 * 60 * 60 * 1000L)

        val unpaid = DetoxSettings(firstLaunchEpochMs = fourDaysAgo, isProUnlocked = false)
        val unpaidStatus = TrialManager.evaluate(unpaid, installTimeMs = fourDaysAgo, nowMs = now)
        assertTrue(unpaidStatus.isPaywallRequired)
        assertFalse(unpaidStatus.isTrialActive)

        val paidLifetime = unpaid.copy(isProUnlocked = true, proPlanType = ProPlanType.LIFETIME)
        val paidStatus = TrialManager.evaluate(paidLifetime, installTimeMs = fourDaysAgo, nowMs = now)
        assertFalse(paidStatus.isPaywallRequired)
        assertTrue(paidStatus.isProUnlocked)
        assertEquals(ProPlanType.LIFETIME, paidStatus.planType)
    }

    @Test
    fun earliestTimestampPreventsClearingDataReset() {
        val now = 1_700_000_000_000L
        val installFourDaysAgo = now - (4L * 24 * 60 * 60 * 1000L)
        val clearedDataToday = DetoxSettings(firstLaunchEpochMs = now, isProUnlocked = false)

        val status = TrialManager.evaluate(clearedDataToday, installTimeMs = installFourDaysAgo, nowMs = now)
        assertTrue(status.isPaywallRequired)
    }
}
