package com.zenith.detox.domain

import android.content.Context
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.ProPlanType

data class TrialStatus(
    val isProUnlocked: Boolean,
    val isTrialActive: Boolean,
    val isPaywallRequired: Boolean,
    val remainingMillis: Long,
    val daysElapsed: Int,
    val planType: ProPlanType
) {
    val remainingLabel: String
        get() {
            if (isProUnlocked) return if (planType == ProPlanType.LIFETIME) "PRO LIFETIME" else "PRO YEARLY"
            if (isPaywallRequired) return "3-Day Trial Ended"
            val totalHours = (remainingMillis / 3_600_000L).toInt().coerceAtLeast(0)
            val days = totalHours / 24
            val hrs = totalHours % 24
            return "Free Trial: ${days}d ${hrs}h left"
        }
}

object TrialManager {
    const val TRIAL_DURATION_MS = 3L * 24 * 60 * 60 * 1000L

    fun getAppInstallTimeMs(context: Context): Long {
        return runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrElse { System.currentTimeMillis() }
    }

    fun evaluate(
        settings: DetoxSettings,
        installTimeMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): TrialStatus {
        if (settings.isProUnlocked) {
            return TrialStatus(
                isProUnlocked = true,
                isTrialActive = false,
                isPaywallRequired = false,
                remainingMillis = 0L,
                daysElapsed = 0,
                planType = settings.proPlanType
            )
        }

        val anchorMs = listOf(settings.firstLaunchEpochMs, installTimeMs)
            .filter { it > 0L }
            .minOrNull() ?: nowMs

        val elapsedMs = (nowMs - anchorMs).coerceAtLeast(0L)
        val remainingMs = (TRIAL_DURATION_MS - elapsedMs).coerceAtLeast(0L)
        val daysElapsed = (elapsedMs / (24L * 60 * 60 * 1000L)).toInt()
        val trialExpired = elapsedMs > TRIAL_DURATION_MS

        return TrialStatus(
            isProUnlocked = false,
            isTrialActive = !trialExpired,
            isPaywallRequired = trialExpired,
            remainingMillis = remainingMs,
            daysElapsed = daysElapsed,
            planType = ProPlanType.NONE
        )
    }
}
