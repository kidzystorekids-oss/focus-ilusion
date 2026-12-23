package com.zenith.detox.ui

import android.app.Application
import android.content.Intent
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zenith.detox.data.db.BlockedDomainEntity
import com.zenith.detox.data.db.CapturedNotificationEntity
import com.zenith.detox.data.db.DailyWellnessEntity
import com.zenith.detox.data.db.FocusRuleEntity
import com.zenith.detox.data.db.HabitCompletionEntity
import com.zenith.detox.data.db.HabitEntity
import com.zenith.detox.data.db.HabitGoalEntity
import com.zenith.detox.data.db.HabitReminderFrequency
import com.zenith.detox.data.db.ManagedAppEntity
import com.zenith.detox.data.db.ProfileTag
import com.zenith.detox.data.db.RuleType
import com.zenith.detox.data.db.ZenithDatabase
import com.zenith.detox.data.prefs.AppLanguage
import com.zenith.detox.data.prefs.AppSortOrder
import com.zenith.detox.data.prefs.ClockStyle
import com.zenith.detox.data.prefs.DetoxPreferences
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.FontChoice
import com.zenith.detox.data.prefs.LauncherThemeMode
import com.zenith.detox.domain.AppUsageSummary
import com.zenith.detox.domain.RuleEngine
import com.zenith.detox.domain.UsageStatsHelper
import com.zenith.detox.service.DetoxAccessibilityService
import com.zenith.detox.service.OverlayManager
import com.zenith.detox.service.ReelGateStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

import com.zenith.detox.billing.PlayBillingManager
import com.zenith.detox.data.prefs.ProPlanType
import com.zenith.detox.domain.TrialManager
import com.zenith.detox.domain.TrialStatus
import kotlinx.coroutines.flow.map

class ZenithViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx = application.applicationContext
    private val db = ZenithDatabase.getInstance(ctx)
    val prefs = DetoxPreferences(ctx)
    val billingManager = PlayBillingManager(ctx, prefs)
    private val overlayManager = OverlayManager(ctx)
    private val installTimeMs = TrialManager.getAppInstallTimeMs(ctx)

    val settings: StateFlow<DetoxSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, DetoxSettings())

    val trialStatus: StateFlow<TrialStatus> = settings
        .map { TrialManager.evaluate(it, installTimeMs) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TrialManager.evaluate(DetoxSettings(), installTimeMs))

    val managedApps: StateFlow<List<ManagedAppEntity>> = db.managedAppDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val focusRules: StateFlow<List<FocusRuleEntity>> = db.focusRuleDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val blockedDomains: StateFlow<List<BlockedDomainEntity>> = db.blockedDomainDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val habitGoals: StateFlow<List<HabitGoalEntity>> = db.habitGoalDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val habits: StateFlow<List<HabitEntity>> = db.habitDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val todayEpochDay = LocalDate.now().toEpochDay()
    val recentCompletions: StateFlow<List<HabitCompletionEntity>> =
        db.habitCompletionDao().observeSince(todayEpochDay - 90)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentWellness: StateFlow<List<DailyWellnessEntity>> = db.dailyWellnessDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val capturedNotifications: StateFlow<List<CapturedNotificationEntity>> =
        db.capturedNotificationDao().observeRecent()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _usageMap = MutableStateFlow<Map<String, AppUsageSummary>>(emptyMap())
    val usageMap: StateFlow<Map<String, AppUsageSummary>> = _usageMap.asStateFlow()

    private val _confettiCounter = MutableStateFlow(0)
    val confettiCounter: StateFlow<Int> = _confettiCounter.asStateFlow()

    val todayCompletedHabitIds: StateFlow<Set<Long>> =
        combine(recentCompletions, habits) { comps, _ ->
            val today = LocalDate.now().toEpochDay()
            comps.filter { it.dateEpochDay == today }.map { it.habitId }.toSet()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        viewModelScope.launch {
            prefs.ensureFirstLaunchRecorded(installTimeMs)
        }
        billingManager.connect()
        refreshInstalledAppsAndUsage()
    }

    fun unlockProDebugOnly(planType: ProPlanType) {
        viewModelScope.launch {
            prefs.setProStatus(unlocked = true, planType = planType)
        }
    }

    override fun onCleared() {
        billingManager.destroy()
        super.onCleared()
    }

    fun refreshInstalledAppsAndUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val installed = UsageStatsHelper.queryInstalledLaunchableApps(ctx)
            db.managedAppDao().insertIgnore(installed)
            _usageMap.value = UsageStatsHelper.getAllAppsUsageMap(ctx)
            recomputeTodayWellness()
        }
    }

    suspend fun recomputeTodayWellness() {
        val today = LocalDate.now().toEpochDay()
        val (todayMs, _) = UsageStatsHelper.getTotalScreenTimeTodayAndWeek(ctx)
        val totalMin = (todayMs / 60_000L).toInt()
        val habitsList = db.habitDao().getAllSync()
        val completedToday = db.habitCompletionDao().getForDaySync(today).size
        val lastPickup = UsageStatsHelper.getLastNightPickupTimestampMs(ctx)
        val existing = db.dailyWellnessDao().getDaySync(today) ?: DailyWellnessEntity(dateEpochDay = today)

        val (focusScore, sleepScore, restScore) = RuleEngine.calculateWellnessScore(
            totalScreenTimeMinutes = totalMin,
            habitsCompleted = completedToday,
            habitsTotal = habitsList.size,
            reelsWatched = existing.reelsWatchedCount,
            lateNightPickupAfterMidnight = lastPickup > 0L
        )
        val total = (focusScore + sleepScore + restScore) / 3
        db.dailyWellnessDao().upsert(
            existing.copy(
                focusScore = focusScore,
                sleepScore = sleepScore,
                restScore = restScore,
                totalScore = total,
                totalScreenTimeMs = todayMs,
                lastNightPickupEpochMs = lastPickup
            )
        )
    }

    fun launchApp(packageName: String) {
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(launchIntent)
        } else {
            Toast.makeText(ctx, "App launch nahi ho paya", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerDoubleTapSleep() {
        if (!settings.value.doubleTapToSleepEnabled) return
        DetoxAccessibilityService.instance?.lockScreenFromGesture()
            ?: Toast.makeText(ctx, "Double-Tap Sleep ke liye Accessibility enable karein", Toast.LENGTH_SHORT).show()
    }

    fun updateAppConfig(app: ManagedAppEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.managedAppDao().upsert(app)
        }
    }

    fun addOrUpdateRule(rule: FocusRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.focusRuleDao().upsert(rule)
        }
    }

    fun deleteRule(rule: FocusRuleEntity) {
        if (settings.value.isHardModeCurrentlyLocked) {
            Toast.makeText(ctx, "Hard Mode active hai — rule delete nahi kar sakte!", Toast.LENGTH_SHORT).show()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.focusRuleDao().delete(rule)
        }
    }

    fun activateHardModeForMinutes(minutes: Int) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + minutes * 60_000L
            prefs.setHardModeUntil(until)
            prefs.addFocusGems(5)
        }
    }

    fun addBlockedDomain(domain: String, category: String = "CUSTOM") {
        val clean = domain.trim().lowercase()
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.blockedDomainDao().upsert(BlockedDomainEntity(clean, category, true))
        }
    }

    fun toggleDomain(domain: BlockedDomainEntity) {
        if (settings.value.isHardModeCurrentlyLocked && domain.isEnabled) {
            Toast.makeText(ctx, "Hard Mode active hai — blocked site off nahi kar sakte!", Toast.LENGTH_SHORT).show()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.blockedDomainDao().upsert(domain.copy(isEnabled = !domain.isEnabled))
        }
    }

    fun addGoal(title: String, colorHex: Long) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.habitGoalDao().upsert(HabitGoalEntity(title = title.trim(), colorHex = colorHex))
        }
    }

    fun addHabit(
        title: String,
        goalId: Long?,
        isBadHabit: Boolean,
        iconKey: String,
        colorHex: Long,
        ringStyle: String,
        freq: HabitReminderFrequency,
        hour: Int,
        minute: Int,
        smartSuppress: Boolean
    ) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.habitDao().upsert(
                HabitEntity(
                    goalId = goalId,
                    title = title.trim(),
                    isBadHabit = isBadHabit,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    ringStyle = ringStyle,
                    reminderFrequency = freq,
                    reminderHour = hour,
                    reminderMinute = minute,
                    smartSuppress = smartSuppress
                )
            )
        }
    }

    fun toggleHabitToday(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val today = LocalDate.now().toEpochDay()
            val existing = db.habitCompletionDao().getForHabitAndDay(habit.id, today)
            if (existing == null) {
                db.habitCompletionDao().insert(HabitCompletionEntity(habitId = habit.id, dateEpochDay = today))
                val newStreak = habit.currentStreak + 1
                db.habitDao().update(
                    habit.copy(
                        currentStreak = newStreak,
                        bestStreak = maxOf(habit.bestStreak, newStreak)
                    )
                )
                prefs.addFocusGems(2)
                _confettiCounter.value += 1
            } else {
                db.habitCompletionDao().deleteForHabitAndDay(habit.id, today)
                db.habitDao().update(habit.copy(currentStreak = (habit.currentStreak - 1).coerceAtLeast(0)))
            }
            recomputeTodayWellness()
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.habitDao().delete(habit)
        }
    }

    fun markNotificationsRead() {
        viewModelScope.launch(Dispatchers.IO) {
            db.capturedNotificationDao().markAllRead()
        }
    }

    fun clearNotifications() {
        viewModelScope.launch(Dispatchers.IO) {
            db.capturedNotificationDao().clearAll()
        }
    }

    fun testReelEndOverlaySimulator() {
        val s = settings.value
        val a11yRunning = DetoxAccessibilityService.instance != null
        val (_, weekTotalMs) = UsageStatsHelper.getTotalScreenTimeTodayAndWeek(ctx)
        val (todayTotalMs, _) = UsageStatsHelper.getTotalScreenTimeTodayAndWeek(ctx)

        overlayManager.showReelEndGate(
            stats = ReelGateStats(
                appDisplayName = "Instagram (Demo)",
                reelsWatchedSession = 3,
                sessionElapsedSeconds = 185,
                todayScreenTimeMs = todayTotalMs.coerceAtLeast(42 * 60_000L),
                weeklyScreenTimeMs = weekTotalMs.coerceAtLeast(5 * 3600_000L)
            ),
            pauseSeconds = s.reelPauseSeconds,
            autoCloseSeconds = s.reelAutoCloseSeconds,
            useAccessibilityOverlay = a11yRunning,
            onContinue = {
                Toast.makeText(ctx, "Overlay closed — continued!", Toast.LENGTH_SHORT).show()
            },
            onAutoCloseApp = {
                Toast.makeText(ctx, "5s expired! Auto-closed app.", Toast.LENGTH_LONG).show()
            }
        )
    }

    // Settings mutations
    fun setThemeMode(mode: LauncherThemeMode) = viewModelScope.launch { prefs.updateThemeMode(mode) }
    fun setAccentColor(hex: Long) = viewModelScope.launch { prefs.updateAccentColor(hex) }
    fun setClockStyle(style: ClockStyle) = viewModelScope.launch { prefs.updateClockStyle(style) }
    fun setFontChoice(font: FontChoice) = viewModelScope.launch { prefs.updateFontChoice(font) }
    fun setHideStatusBar(hide: Boolean) = viewModelScope.launch { prefs.updateHideStatusBar(hide) }
    fun setSortOrder(order: AppSortOrder) = viewModelScope.launch { prefs.updateSortOrder(order) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { prefs.updateLanguage(lang) }
    fun setActiveProfile(tag: ProfileTag) = viewModelScope.launch { prefs.updateActiveProfile(tag) }
    fun setAllowOnlyActive(active: Boolean) = viewModelScope.launch { prefs.setAllowOnlyActive(active) }
    fun setUninstallProtection(enabled: Boolean) = viewModelScope.launch { prefs.setUninstallProtection(enabled) }
    fun setPin(pin: String) = viewModelScope.launch { prefs.setPin(pin) }
    fun setReelGateEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setReelGateEnabled(enabled) }
    fun setReelTimings(pauseSec: Int, autoCloseSec: Int, fallbackSec: Int) =
        viewModelScope.launch { prefs.setReelTiming(pauseSec, autoCloseSec, fallbackSec) }
    fun setBreatheDelay(sec: Int) = viewModelScope.launch { prefs.setBreatheDelaySeconds(sec) }
    fun setUsageBreaker(min: Int) = viewModelScope.launch { prefs.setUsageBreakerMinutes(min) }
    fun setNotifDigest(enabled: Boolean) = viewModelScope.launch { prefs.setNotificationDigestEnabled(enabled) }
    fun setVpnBlocker(enabled: Boolean) = viewModelScope.launch { prefs.setVpnBlockerEnabled(enabled) }
    fun setDoubleTapSleep(enabled: Boolean) = viewModelScope.launch { prefs.setDoubleTapToSleep(enabled) }

    fun updateFlipConfig(
        leftEnabled: Boolean = settings.value.leftFlipEnabled,
        rightEnabled: Boolean = settings.value.rightFlipEnabled,
        style: com.zenith.detox.data.prefs.FlipTransitionStyle = settings.value.flipTransitionStyle,
        showWaveInRight: Boolean = settings.value.showWaveBarInRightFlip,
        showUsageHome: Boolean = settings.value.showUsageBadgesOnHome
    ) = viewModelScope.launch {
        prefs.setFlipConfig(leftEnabled, rightEnabled, style, showWaveInRight, showUsageHome)
    }

    fun toggleFlipPanelVisibility(panelId: com.zenith.detox.data.prefs.FlipPanelId) = viewModelScope.launch {
        val current = settings.value.hiddenFlipPanels.toMutableSet()
        if (panelId in current) current.remove(panelId) else current.add(panelId)
        prefs.setHiddenFlipPanels(current)
    }

    fun moveFlipPanel(panelId: com.zenith.detox.data.prefs.FlipPanelId, direction: Int) = viewModelScope.launch {
        val list = settings.value.leftFlipPanelOrder.toMutableList()
        val idx = list.indexOf(panelId)
        if (idx < 0) return@launch
        val target = (idx + direction).coerceIn(0, list.lastIndex)
        if (target == idx) return@launch
        val item = list.removeAt(idx)
        list.add(target, item)
        prefs.setLeftFlipPanelOrder(list)
    }

    fun updateWallpaperConfig(
        style: com.zenith.detox.data.prefs.ZenWallpaperStyle = settings.value.wallpaperStyle,
        intensity: Float = settings.value.wallpaperIntensity,
        customUri: String? = null
    ) = viewModelScope.launch {
        prefs.setWallpaperConfig(style, intensity, customUri)
    }

    fun updateHomeScreenConfig(
        use24h: Boolean = settings.value.use24HourClock,
        showClock: Boolean = settings.value.showClockOnHome,
        showDateBattery: Boolean = settings.value.showDateAndBatteryOnHome,
        showProfileToggle: Boolean = settings.value.showProfileToggleOnHome,
        showBottomShortcuts: Boolean = settings.value.showBottomShortcutsOnHome,
        alignment: com.zenith.detox.data.prefs.HomeAlignment = settings.value.homeAlignment,
        displayMode: com.zenith.detox.data.prefs.HomeAppDisplayMode = settings.value.homeAppDisplayMode,
        appFontSp: Int = settings.value.homeAppFontSizeSp
    ) = viewModelScope.launch {
        prefs.setHomeScreenConfig(
            use24h, showClock, showDateBattery, showProfileToggle, showBottomShortcuts, alignment, displayMode, appFontSp
        )
    }

    fun setEntryTimeConfig(enabled: Boolean, cooldownMin: Int) = viewModelScope.launch {
        prefs.setEntryTimeConfig(enabled, cooldownMin)
    }

    fun shouldAskEntryTime(app: ManagedAppEntity): Boolean {
        val s = settings.value
        if (!s.entryTimePromptEnabled || !app.askEntryTimePrompt) return false
        val grantExpiry = DetoxAccessibilityService.sessionGrantExpiryMap[app.packageName]?.first ?: 0L
        return grantExpiry <= System.currentTimeMillis()
    }

    fun getCooldownRemainingMinutes(packageName: String): Int {
        val until = DetoxAccessibilityService.cooldownExpiryMap[packageName] ?: 0L
        val now = System.currentTimeMillis()
        return if (until > now) ((until - now + 59_999L) / 60_000L).toInt().coerceAtLeast(1) else 0
    }

    fun grantEntryAndLaunch(packageName: String, minutes: Int) {
        DetoxAccessibilityService.grantSession(packageName, minutes)
        launchApp(packageName)
    }
}
