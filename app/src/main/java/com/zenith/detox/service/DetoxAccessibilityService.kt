package com.zenith.detox.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.zenith.detox.MainActivity
import com.zenith.detox.data.db.DailyWellnessEntity
import com.zenith.detox.data.db.ZenithDatabase
import com.zenith.detox.data.prefs.DetoxPreferences
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.domain.AppAccessDecision
import com.zenith.detox.domain.RuleEngine
import com.zenith.detox.domain.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class DetoxAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var db: ZenithDatabase
    private lateinit var prefs: DetoxPreferences
    private lateinit var overlayManager: OverlayManager

    // Active foreground session tracking
    private var currentForegroundPkg: String = ""
    private var currentSessionStartMs: Long = 0L
    private var reelsWatchedInSession: Int = 0
    private var lastReelTriggerMs: Long = 0L
    private var lastReelSignature: String = ""
    private var inReelSurfaceSinceMs: Long = 0L
    private var lastUsageBreakerPromptMs: Long = 0L
    private var breatheGracePkg: String = ""
    private var breatheGraceUntilMs: Long = 0L

    private val fallbackReelChecker = object : Runnable {
        override fun run() {
            checkFallbackReelDuration()
            checkActiveSessionExpiry()
            mainHandler.postDelayed(this, 2000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        db = ZenithDatabase.getInstance(applicationContext)
        prefs = DetoxPreferences(applicationContext)
        overlayManager = OverlayManager(this)
        mainHandler.postDelayed(fallbackReelChecker, 2000L)
    }

    override fun onDestroy() {
        instance = null
        mainHandler.removeCallbacks(fallbackReelChecker)
        overlayManager.dismiss()
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() {
        overlayManager.dismiss()
    }

    fun lockScreenFromGesture() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == applicationContext.packageName) return

        val rootNode = rootInActiveWindow

        scope.launch {
            val settings = prefs.settingsFlow.first()
            val installMs = com.zenith.detox.domain.TrialManager.getAppInstallTimeMs(applicationContext)
            if (com.zenith.detox.domain.TrialManager.evaluate(settings, installMs).isPaywallRequired) {
                return@launch
            }

            // 1. Anti-Bypass & Uninstall Guard (#41, #15)
            if (isUninstallOrBypassAttempt(pkg, rootNode, settings)) {
                overlayManager.showHardBlockOverlay(
                    appName = "System Guard",
                    reason = "Strict / Uninstall Protection active hai. Aap abhi settings ya uninstall nahi khol sakte.",
                    isHardMode = true,
                    useAccessibilityOverlay = true,
                    onGoHome = { goToZenithHome() }
                )
                performGlobalAction(GLOBAL_ACTION_HOME)
                return@launch
            }

            // 2. Foreground App Change Tracking + Rule Evaluation
            if (pkg != currentForegroundPkg && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                onForegroundAppChanged(pkg, settings)
            }

            // 3. Browser URL & Adult Website Blocker (#7+15)
            if (pkg in BROWSER_PACKAGES && rootNode != null) {
                val blockedDomains = db.blockedDomainDao().getEnabledDomainsSync()
                val currentUrl = extractBrowserUrl(rootNode)
                if (currentUrl != null) {
                    val matched = RuleEngine.isBlockedDomainMatch(currentUrl, blockedDomains)
                    if (matched != null) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        overlayManager.showHardBlockOverlay(
                            appName = matched,
                            reason = "Website Blocker (#7+15): \"$matched\" blocked hai.",
                            isHardMode = settings.isHardModeCurrentlyLocked,
                            useAccessibilityOverlay = true,
                            onGoHome = { goToZenithHome() }
                        )
                        return@launch
                    }
                }
            }

            // 4. Reels / Shorts Detection (YT, IG, FB)
            if (pkg in REEL_TARGET_PACKAGES && rootNode != null) {
                val appConfig = db.managedAppDao().getByPackage(pkg)
                val inReels = isInsideReelsOrShortsSurface(pkg, rootNode)

                if (inReels) {
                    if (inReelSurfaceSinceMs == 0L) {
                        inReelSurfaceSinceMs = System.currentTimeMillis()
                    }
                    // Strict Reels Blocker (#4+15) overrides normal Reel-End Gate
                    if (appConfig?.strictReelsBlock == true || settings.isHardModeCurrentlyLocked) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        overlayManager.showHardBlockOverlay(
                            appName = "${appDisplayName(pkg)} Reels/Shorts",
                            reason = "Strict Reels Blocker active hai — sirf messages/search use kar sakte hain.",
                            isHardMode = true,
                            useAccessibilityOverlay = true,
                            onGoHome = { goToZenithHome() }
                        )
                        return@launch
                    }

                    // Custom Reel-End 7s Pause + 5s Auto-Close Gate
                    if (settings.reelGateEnabled && (appConfig?.enableReelEndGate != false)) {
                        handleReelTransitionEvent(pkg, event, rootNode, settings)
                    }
                } else {
                    inReelSurfaceSinceMs = 0L
                }
            }

            // 5. Usage Breaker (#53)
            checkUsageBreaker(pkg, settings)
        }
    }

    private suspend fun onForegroundAppChanged(pkg: String, settings: DetoxSettings) {
        currentForegroundPkg = pkg
        currentSessionStartMs = System.currentTimeMillis()
        reelsWatchedInSession = 0
        lastReelSignature = ""
        inReelSurfaceSinceMs = 0L
        lastUsageBreakerPromptMs = 0L

        val appConfig = db.managedAppDao().getByPackage(pkg)
        val todayEpoch = LocalDate.now().toEpochDay()

        // Track daily open count
        val updatedOpenCount = if (appConfig != null) {
            val count = if (appConfig.lastOpenCountDay == todayEpoch) appConfig.opensToday + 1 else 1
            db.managedAppDao().upsert(appConfig.copy(opensToday = count, lastOpenCountDay = todayEpoch))
            count
        } else 1

        // Check breathe grace period
        if (pkg == breatheGracePkg && System.currentTimeMillis() < breatheGraceUntilMs) {
            return
        }

        val (todayMs, _) = UsageStatsHelper.getAppScreenTimeStats(applicationContext, pkg)
        val todayMinutes = (todayMs / 60_000L).toInt()
        val rules = db.focusRuleDao().getEnabledSync()
        val grantExpiry = sessionGrantExpiryMap[pkg]?.first ?: 0L
        val cooldownEnd = cooldownExpiryMap[pkg] ?: 0L

        when (
            val decision = RuleEngine.evaluateAppAccess(
                packageName = pkg,
                appConfig = appConfig,
                todayUsageMinutes = todayMinutes,
                todayOpensCount = updatedOpenCount,
                activeRules = rules,
                settings = settings,
                activeSessionGrantUntilMs = grantExpiry,
                cooldownUntilMs = cooldownEnd
            )
        ) {
            is AppAccessDecision.HardBlocked -> {
                overlayManager.showHardBlockOverlay(
                    appName = appConfig?.displayName ?: appDisplayName(pkg),
                    reason = decision.reason,
                    isHardMode = decision.isHardMode,
                    useAccessibilityOverlay = true,
                    onGoHome = { goToZenithHome() }
                )
            }
            is AppAccessDecision.AskEntryTime -> {
                overlayManager.showAppEntryTimePrompt(
                    appName = decision.appName,
                    useAccessibilityOverlay = true,
                    onTimeSelected = { mins, _ ->
                        grantSession(pkg, mins)
                    },
                    onCancelGoHome = { goToZenithHome() }
                )
            }
            is AppAccessDecision.BreatheDelay -> {
                overlayManager.showBreatheDelayOverlay(
                    appName = appConfig?.displayName ?: appDisplayName(pkg),
                    delaySeconds = decision.seconds,
                    useAccessibilityOverlay = true,
                    onProceed = {
                        breatheGracePkg = pkg
                        breatheGraceUntilMs = System.currentTimeMillis() + 5 * 60_000L
                    },
                    onCancelGoHome = { goToZenithHome() }
                )
            }
            AppAccessDecision.Allowed -> Unit
        }
    }

    private fun checkActiveSessionExpiry() {
        val pkg = currentForegroundPkg
        if (pkg.isBlank() || overlayManager.isShowing) return
        val grant = sessionGrantExpiryMap[pkg] ?: return
        val now = System.currentTimeMillis()
        if (now < grant.first) return

        scope.launch {
            val settings = prefs.settingsFlow.first()
            val appConfig = db.managedAppDao().getByPackage(pkg)
            sessionGrantExpiryMap.remove(pkg)

            overlayManager.showSessionTimeUpOverlay(
                appName = appConfig?.displayName ?: appDisplayName(pkg),
                grantedMinutes = grant.second,
                allowExtraMinutes = !settings.isHardModeCurrentlyLocked,
                useAccessibilityOverlay = true,
                onAddTwoMinutes = {
                    grantSession(pkg, 2)
                },
                onExitHome = {
                    val cooldownMin = if ((appConfig?.cooldownMinutes ?: 0) > 0) {
                        appConfig!!.cooldownMinutes
                    } else {
                        settings.defaultCooldownMinutes
                    }
                    if (cooldownMin > 0) {
                        cooldownExpiryMap[pkg] = System.currentTimeMillis() + cooldownMin * 60_000L
                    }
                    goToZenithHome()
                }
            )
        }
    }

    private suspend fun handleReelTransitionEvent(
        pkg: String,
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo,
        settings: DetoxSettings
    ) {
        if (overlayManager.isShowing) return
        val now = System.currentTimeMillis()
        // Debounce at least 3.5s between reel-end triggers
        if (now - lastReelTriggerMs < 3500L) return

        val signature = extractReelSignature(pkg, rootNode)
        val isScrollAdvance = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        val isContentChanged = signature.isNotBlank() && lastReelSignature.isNotBlank() && signature != lastReelSignature

        if (lastReelSignature.isBlank() && signature.isNotBlank()) {
            lastReelSignature = signature
            return
        }

        if (isScrollAdvance || isContentChanged) {
            if (signature.isNotBlank()) lastReelSignature = signature
            triggerReelEndGateOverlay(pkg, settings)
        }
    }

    private fun checkFallbackReelDuration() {
        val pkg = currentForegroundPkg
        if (pkg !in REEL_TARGET_PACKAGES || inReelSurfaceSinceMs == 0L || overlayManager.isShowing) return
        scope.launch {
            val settings = prefs.settingsFlow.first()
            if (!settings.reelGateEnabled) return@launch
            val appConfig = db.managedAppDao().getByPackage(pkg)
            if (appConfig?.strictReelsBlock == true || appConfig?.enableReelEndGate == false) return@launch

            val elapsedSec = (System.currentTimeMillis() - inReelSurfaceSinceMs) / 1000L
            if (elapsedSec >= settings.reelFallbackDetectSeconds &&
                System.currentTimeMillis() - lastReelTriggerMs >= settings.reelFallbackDetectSeconds * 1000L
            ) {
                triggerReelEndGateOverlay(pkg, settings)
            }
        }
    }

    private suspend fun triggerReelEndGateOverlay(pkg: String, settings: DetoxSettings) {
        val now = System.currentTimeMillis()
        lastReelTriggerMs = now
        inReelSurfaceSinceMs = now
        reelsWatchedInSession++

        val todayEpoch = LocalDate.now().toEpochDay()
        val existing = db.dailyWellnessDao().getDaySync(todayEpoch) ?: DailyWellnessEntity(dateEpochDay = todayEpoch)
        db.dailyWellnessDao().upsert(existing.copy(reelsWatchedCount = existing.reelsWatchedCount + 1))

        val (todayAppMs, weekAppMs) = UsageStatsHelper.getAppScreenTimeStats(applicationContext, pkg)
        val (todayTotalMs, weekTotalMs) = UsageStatsHelper.getTotalScreenTimeTodayAndWeek(applicationContext)
        val displayTodayMs = if (todayAppMs > 0L) todayAppMs else todayTotalMs
        val displayWeekMs = if (weekAppMs > 0L) weekAppMs else weekTotalMs

        val sessionElapsedSec = ((now - currentSessionStartMs) / 1000L).coerceAtLeast(1L)

        overlayManager.showReelEndGate(
            stats = ReelGateStats(
                appDisplayName = appDisplayName(pkg),
                reelsWatchedSession = reelsWatchedInSession,
                sessionElapsedSeconds = sessionElapsedSec,
                todayScreenTimeMs = displayTodayMs,
                weeklyScreenTimeMs = displayWeekMs
            ),
            pauseSeconds = settings.reelPauseSeconds,
            autoCloseSeconds = settings.reelAutoCloseSeconds,
            useAccessibilityOverlay = true,
            onContinue = {
                inReelSurfaceSinceMs = System.currentTimeMillis()
            },
            onAutoCloseApp = {
                scope.launch {
                    val cur = db.dailyWellnessDao().getDaySync(todayEpoch) ?: DailyWellnessEntity(dateEpochDay = todayEpoch)
                    db.dailyWellnessDao().upsert(cur.copy(reelsAutoClosedCount = cur.reelsAutoClosedCount + 1))
                }
                goToZenithHome()
            }
        )
    }

    private suspend fun checkUsageBreaker(pkg: String, settings: DetoxSettings) {
        if (currentSessionStartMs == 0L || overlayManager.isShowing) return
        val appConfig = db.managedAppDao().getByPackage(pkg) ?: return
        if (!appConfig.enableUsageBreaker || settings.usageBreakerMinutes <= 0) return

        val now = System.currentTimeMillis()
        val sessionMin = (now - currentSessionStartMs) / 60_000L
        if (sessionMin >= settings.usageBreakerMinutes && now - lastUsageBreakerPromptMs >= settings.usageBreakerMinutes * 60_000L) {
            lastUsageBreakerPromptMs = now
            overlayManager.showBreatheDelayOverlay(
                appName = appConfig.displayName,
                delaySeconds = 5,
                useAccessibilityOverlay = true,
                onProceed = {},
                onCancelGoHome = { goToZenithHome() }
            )
        }
    }

    private fun isUninstallOrBypassAttempt(
        pkg: String,
        root: AccessibilityNodeInfo?,
        settings: DetoxSettings
    ): Boolean {
        val guardActive = settings.isHardModeCurrentlyLocked || settings.uninstallProtectionEnabled
        if (!guardActive || root == null) return false

        if (pkg in INSTALLER_PACKAGES && settings.isHardModeCurrentlyLocked) {
            return nodeTreeContainsText(root, listOf("zenith", "detox", "uninstall"))
        }
        if (pkg == "com.android.settings" && settings.isHardModeCurrentlyLocked) {
            return nodeTreeContainsText(root, listOf("zenith detox", "deactivate", "force stop", "uninstall"))
        }
        return false
    }

    private fun isInsideReelsOrShortsSurface(pkg: String, root: AccessibilityNodeInfo): Boolean {
        val hints = when (pkg) {
            "com.google.android.youtube" -> listOf("reel_recycler", "reel_player", "shorts_player", "reel_watch_fragment")
            "com.instagram.android" -> listOf("clips_viewer", "reel_viewer", "clips_video_container", "clips_swipe_refresh")
            "com.facebook.katana" -> listOf("reels_viewer", "fb_shorts", "reels_tab", "video_reels")
            else -> emptyList()
        }
        return nodeTreeContainsViewIdOrDesc(root, hints)
    }

    private fun extractReelSignature(pkg: String, root: AccessibilityNodeInfo): String {
        val buffer = StringBuilder()
        collectTextNodes(root, buffer, maxChars = 140)
        return "$pkg:${buffer.toString().hashCode()}"
    }

    private fun extractBrowserUrl(root: AccessibilityNodeInfo): String? {
        val urlIds = listOf("url_bar", "location_bar", "mozac_browser_toolbar_url_view", "omnibox", "search_box_text")
        return findTextByViewIdHint(root, urlIds)
    }

    private fun findTextByViewIdHint(node: AccessibilityNodeInfo, idHints: List<String>): String? {
        val vid = node.viewIdResourceName?.lowercase().orEmpty()
        if (idHints.any { vid.contains(it) }) {
            val txt = node.text?.toString()?.trim()
            if (!txt.isNullOrBlank()) return txt
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val res = findTextByViewIdHint(child, idHints)
            if (res != null) return res
        }
        return null
    }

    private fun nodeTreeContainsViewIdOrDesc(node: AccessibilityNodeInfo, hints: List<String>): Boolean {
        val vid = node.viewIdResourceName?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        if (hints.any { vid.contains(it) || desc.contains(it) }) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (nodeTreeContainsViewIdOrDesc(child, hints)) return true
        }
        return false
    }

    private fun nodeTreeContainsText(node: AccessibilityNodeInfo, terms: List<String>): Boolean {
        val txt = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        if (terms.any { txt.contains(it) || desc.contains(it) }) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (nodeTreeContainsText(child, terms)) return true
        }
        return false
    }

    private fun collectTextNodes(node: AccessibilityNodeInfo, sb: StringBuilder, maxChars: Int) {
        if (sb.length >= maxChars) return
        node.text?.toString()?.trim()?.takeIf { it.length > 2 }?.let {
            sb.append(it).append('|')
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectTextNodes(child, sb, maxChars)
            if (sb.length >= maxChars) return
        }
    }

    private fun goToZenithHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        mainHandler.postDelayed({
            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            runCatching { startActivity(intent) }
        }, 180L)
    }

    private fun appDisplayName(pkg: String): String = when (pkg) {
        "com.google.android.youtube" -> "YouTube"
        "com.instagram.android" -> "Instagram"
        "com.facebook.katana" -> "Facebook"
        "com.snapchat.android" -> "Snapchat"
        else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }

    companion object {
        @Volatile
        var instance: DetoxAccessibilityService? = null

        val sessionGrantExpiryMap = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Int>>()
        val cooldownExpiryMap = java.util.concurrent.ConcurrentHashMap<String, Long>()

        fun grantSession(pkg: String, minutes: Int) {
            val safeMin = minutes.coerceIn(1, 180)
            sessionGrantExpiryMap[pkg] = (System.currentTimeMillis() + safeMin * 60_000L) to safeMin
        }

        val REEL_TARGET_PACKAGES = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.facebook.katana"
        )

        val BROWSER_PACKAGES = setOf(
            "com.android.chrome",
            "com.brave.browser",
            "com.microsoft.emmx",
            "org.mozilla.firefox",
            "com.sec.android.app.sbrowser",
            "com.opera.browser"
        )

        val INSTALLER_PACKAGES = setOf(
            "com.android.packageinstaller",
            "com.google.android.packageinstaller"
        )
    }
}
