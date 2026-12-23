package com.zenith.detox.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zenith.detox.data.db.ProfileTag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore by preferencesDataStore(name = "zenith_prefs")

enum class LauncherThemeMode(val label: String) {
    ZEN_PITCH_AMOLED("AMOLED Zen"),
    E_INK_PAPER("E-Ink Paper"),
    FOREST_SAGE("Forest Sage"),
    MIDNIGHT_SLATE("Midnight Slate"),
    SEPIA_ZEN("Sepia Sand"),
    MONOCHROME_DETOX("Pure Monochrome"),
    MATERIAL_DARK("Material Dark"),
    MATERIAL_LIGHT("Material Light")
}

enum class ZenWallpaperStyle(val label: String, val isLightBackground: Boolean = false) {
    NIGHT_CITY("Night City"),
    SAGE_TREE("Sage Tree"),
    STAR_COMET("Star Comet"),
    INK_CRANE("Ink Crane", isLightBackground = true),
    SUNSET_OCEAN("Sunset Ocean"),
    CUSTOM_PHOTO("My Photos"),
    SOLID("No Wallpaper")
}

enum class HomeAppDisplayMode(val label: String) {
    TEXT_ONLY("Text Only"),
    MINIMAL_DOTS("Minimal Dots")
}

enum class HomeAlignment(val label: String) { LEFT("Left"), CENTER("Center") }
enum class ClockStyle { MINIMAL, EDITORIAL, STACKED, COMPACT }
enum class FontChoice { SANS, SERIF, MONO, ROUNDED }
enum class AppSortOrder { ALPHABETICAL, PRIORITY_PINNED, MOST_USED }
enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("en", "English"),
    HINGLISH("hi_latn", "Hinglish"),
    HINDI("hi", "हिन्दी")
}

enum class ProPlanType { NONE, YEARLY, LIFETIME }
enum class FlipTransitionStyle { BOOK_3D_FLIP, SMOOTH_SLIDE, DEPTH_FADE }
enum class FlipPanelId(val title: String, val subtitle: String) {
    REEL_GATE_AND_BLOCKER("Blocker & 7s Reel Gate", "Hard Mode, Allow-Only, Schedules, DNS Shield"),
    HABITS("Habits & Goals", "Good/Bad habits, Heatmap, Confetti"),
    WELLNESS_SCORE("Wellness Score", "Focus + Sleep + Rest Score, Gems, 7-Day Report"),
    NOTIFICATION_DIGEST("Notification Digest", "Essential vs Summary vs Focus-Blocked"),
    SETUP_AND_THEMES("Theme, Home & Permissions", "Zen Wallpapers, Home Settings, Flip Manager, Setup")
}

data class DetoxSettings(
    val themeMode: LauncherThemeMode = LauncherThemeMode.MIDNIGHT_SLATE,
    val wallpaperStyle: ZenWallpaperStyle = ZenWallpaperStyle.NIGHT_CITY,
    val customWallpaperUri: String = "",
    val wallpaperIntensity: Float = 0.85f,
    val accentColorHex: Long = 0xFF6EE7B7,
    val clockStyle: ClockStyle = ClockStyle.MINIMAL,
    val use24HourClock: Boolean = false,
    val showClockOnHome: Boolean = true,
    val showDateAndBatteryOnHome: Boolean = true,
    val showProfileToggleOnHome: Boolean = false,
    val showBottomShortcutsOnHome: Boolean = true,
    val homeAlignment: HomeAlignment = HomeAlignment.CENTER,
    val homeAppDisplayMode: HomeAppDisplayMode = HomeAppDisplayMode.TEXT_ONLY,
    val homeAppFontSizeSp: Int = 22,
    val fontChoice: FontChoice = FontChoice.SANS,
    val hideStatusBar: Boolean = false,
    val appSortOrder: AppSortOrder = AppSortOrder.ALPHABETICAL,
    val language: AppLanguage = AppLanguage.HINGLISH,
    val activeProfile: ProfileTag = ProfileTag.ALL,
    val hardModeActiveUntilMs: Long = 0L,
    val allowOnlyModeActive: Boolean = false,
    val uninstallProtectionEnabled: Boolean = true,
    val pinHash: String = "",
    val reelGateEnabled: Boolean = true,
    val reelPauseSeconds: Int = 7,
    val reelAutoCloseSeconds: Int = 5,
    val reelFallbackDetectSeconds: Int = 22,
    val breatheDelaySeconds: Int = 7,
    val usageBreakerMinutes: Int = 15,
    val notificationDigestEnabled: Boolean = true,
    val vpnBlockerEnabled: Boolean = false,
    val doubleTapToSleepEnabled: Boolean = true,
    val totalFocusGems: Int = 0,
    val firstLaunchEpochMs: Long = 0L,
    val isProUnlocked: Boolean = false,
    val proPlanType: ProPlanType = ProPlanType.NONE,
    val leftFlipEnabled: Boolean = true,
    val rightFlipEnabled: Boolean = true,
    val flipTransitionStyle: FlipTransitionStyle = FlipTransitionStyle.BOOK_3D_FLIP,
    val leftFlipPanelOrder: List<FlipPanelId> = FlipPanelId.entries.toList(),
    val hiddenFlipPanels: Set<FlipPanelId> = emptySet(),
    val showWaveBarInRightFlip: Boolean = true,
    val showUsageBadgesOnHome: Boolean = true,
    val entryTimePromptEnabled: Boolean = true,
    val defaultCooldownMinutes: Int = 5
) {
    val isHardModeCurrentlyLocked: Boolean
        get() = hardModeActiveUntilMs > System.currentTimeMillis()
}

class DetoxPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val WALLPAPER_INTENSITY = androidx.datastore.preferences.core.floatPreferencesKey("wallpaper_intensity")
        val ACCENT_COLOR = longPreferencesKey("accent_color")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val USE_24H = booleanPreferencesKey("use_24h")
        val SHOW_CLOCK_HOME = booleanPreferencesKey("show_clock_home")
        val SHOW_DATE_BATT_HOME = booleanPreferencesKey("show_date_batt_home")
        val SHOW_PROFILE_HOME = booleanPreferencesKey("show_profile_home")
        val SHOW_SHORTCUTS_HOME = booleanPreferencesKey("show_shortcuts_home")
        val HOME_ALIGNMENT = stringPreferencesKey("home_alignment")
        val HOME_APP_DISPLAY = stringPreferencesKey("home_app_display")
        val HOME_APP_FONT_SP = intPreferencesKey("home_app_font_sp")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val LANGUAGE = stringPreferencesKey("language")
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val HARD_MODE_UNTIL = longPreferencesKey("hard_mode_until")
        val ALLOW_ONLY_ACTIVE = booleanPreferencesKey("allow_only_active")
        val UNINSTALL_PROT = booleanPreferencesKey("uninstall_prot")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val REEL_GATE_ENABLED = booleanPreferencesKey("reel_gate_enabled")
        val REEL_PAUSE_SEC = intPreferencesKey("reel_pause_sec")
        val REEL_AUTOCLOSE_SEC = intPreferencesKey("reel_autoclose_sec")
        val REEL_FALLBACK_SEC = intPreferencesKey("reel_fallback_sec")
        val BREATHE_DELAY_SEC = intPreferencesKey("breathe_delay_sec")
        val USAGE_BREAKER_MIN = intPreferencesKey("usage_breaker_min")
        val NOTIF_DIGEST = booleanPreferencesKey("notif_digest")
        val VPN_BLOCKER = booleanPreferencesKey("vpn_blocker")
        val DOUBLE_TAP_SLEEP = booleanPreferencesKey("double_tap_sleep")
        val FOCUS_GEMS = intPreferencesKey("focus_gems")
        val FIRST_LAUNCH_MS = longPreferencesKey("first_launch_ms")
        val IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
        val PRO_PLAN_TYPE = stringPreferencesKey("pro_plan_type")
        val LEFT_FLIP_ENABLED = booleanPreferencesKey("left_flip_enabled")
        val RIGHT_FLIP_ENABLED = booleanPreferencesKey("right_flip_enabled")
        val FLIP_STYLE = stringPreferencesKey("flip_style")
        val LEFT_FLIP_ORDER = stringPreferencesKey("left_flip_order")
        val HIDDEN_FLIP_PANELS = stringPreferencesKey("hidden_flip_panels")
        val SHOW_WAVE_RIGHT = booleanPreferencesKey("show_wave_right")
        val SHOW_USAGE_HOME = booleanPreferencesKey("show_usage_home")
        val ENTRY_TIME_PROMPT = booleanPreferencesKey("entry_time_prompt")
        val DEFAULT_COOLDOWN_MIN = intPreferencesKey("default_cooldown_min")
    }

    val settingsFlow: Flow<DetoxSettings> = context.dataStore.data.map { p ->
        val parsedOrder = p[Keys.LEFT_FLIP_ORDER]
            ?.split(",")
            ?.mapNotNull { name -> runCatching { FlipPanelId.valueOf(name) }.getOrNull() }
            ?.distinct()
            .orEmpty()
        val fullOrder = (parsedOrder + FlipPanelId.entries.filter { it !in parsedOrder })
        val hiddenSet = p[Keys.HIDDEN_FLIP_PANELS]
            ?.split(",")
            ?.mapNotNull { name -> runCatching { FlipPanelId.valueOf(name) }.getOrNull() }
            ?.toSet()
            ?: emptySet()

        DetoxSettings(
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { LauncherThemeMode.valueOf(it) }.getOrNull() }
                ?: LauncherThemeMode.MIDNIGHT_SLATE,
            wallpaperStyle = p[Keys.WALLPAPER_STYLE]?.let { runCatching { ZenWallpaperStyle.valueOf(it) }.getOrNull() }
                ?: ZenWallpaperStyle.NIGHT_CITY,
            customWallpaperUri = p[Keys.CUSTOM_WALLPAPER_URI] ?: "",
            wallpaperIntensity = p[Keys.WALLPAPER_INTENSITY] ?: 0.85f,
            accentColorHex = p[Keys.ACCENT_COLOR] ?: 0xFF6EE7B7,
            clockStyle = p[Keys.CLOCK_STYLE]?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
                ?: ClockStyle.MINIMAL,
            use24HourClock = p[Keys.USE_24H] ?: false,
            showClockOnHome = p[Keys.SHOW_CLOCK_HOME] ?: true,
            showDateAndBatteryOnHome = p[Keys.SHOW_DATE_BATT_HOME] ?: true,
            showProfileToggleOnHome = p[Keys.SHOW_PROFILE_HOME] ?: false,
            showBottomShortcutsOnHome = p[Keys.SHOW_SHORTCUTS_HOME] ?: true,
            homeAlignment = p[Keys.HOME_ALIGNMENT]?.let { runCatching { HomeAlignment.valueOf(it) }.getOrNull() }
                ?: HomeAlignment.CENTER,
            homeAppDisplayMode = p[Keys.HOME_APP_DISPLAY]?.let { runCatching { HomeAppDisplayMode.valueOf(it) }.getOrNull() }
                ?: HomeAppDisplayMode.TEXT_ONLY,
            homeAppFontSizeSp = p[Keys.HOME_APP_FONT_SP] ?: 22,
            fontChoice = p[Keys.FONT_CHOICE]?.let { runCatching { FontChoice.valueOf(it) }.getOrNull() }
                ?: FontChoice.SANS,
            hideStatusBar = p[Keys.HIDE_STATUS_BAR] ?: false,
            appSortOrder = p[Keys.SORT_ORDER]?.let { runCatching { AppSortOrder.valueOf(it) }.getOrNull() }
                ?: AppSortOrder.ALPHABETICAL,
            language = p[Keys.LANGUAGE]?.let { code -> AppLanguage.entries.find { it.code == code } }
                ?: AppLanguage.HINGLISH,
            activeProfile = p[Keys.ACTIVE_PROFILE]?.let { runCatching { ProfileTag.valueOf(it) }.getOrNull() }
                ?: ProfileTag.ALL,
            hardModeActiveUntilMs = p[Keys.HARD_MODE_UNTIL] ?: 0L,
            allowOnlyModeActive = p[Keys.ALLOW_ONLY_ACTIVE] ?: false,
            uninstallProtectionEnabled = p[Keys.UNINSTALL_PROT] ?: true,
            pinHash = p[Keys.PIN_HASH] ?: "",
            reelGateEnabled = p[Keys.REEL_GATE_ENABLED] ?: true,
            reelPauseSeconds = p[Keys.REEL_PAUSE_SEC] ?: 7,
            reelAutoCloseSeconds = p[Keys.REEL_AUTOCLOSE_SEC] ?: 5,
            reelFallbackDetectSeconds = p[Keys.REEL_FALLBACK_SEC] ?: 22,
            breatheDelaySeconds = p[Keys.BREATHE_DELAY_SEC] ?: 7,
            usageBreakerMinutes = p[Keys.USAGE_BREAKER_MIN] ?: 15,
            notificationDigestEnabled = p[Keys.NOTIF_DIGEST] ?: true,
            vpnBlockerEnabled = p[Keys.VPN_BLOCKER] ?: false,
            doubleTapToSleepEnabled = p[Keys.DOUBLE_TAP_SLEEP] ?: true,
            totalFocusGems = p[Keys.FOCUS_GEMS] ?: 0,
            firstLaunchEpochMs = p[Keys.FIRST_LAUNCH_MS] ?: 0L,
            isProUnlocked = p[Keys.IS_PRO_UNLOCKED] ?: false,
            proPlanType = p[Keys.PRO_PLAN_TYPE]?.let { runCatching { ProPlanType.valueOf(it) }.getOrNull() }
                ?: ProPlanType.NONE,
            leftFlipEnabled = p[Keys.LEFT_FLIP_ENABLED] ?: true,
            rightFlipEnabled = p[Keys.RIGHT_FLIP_ENABLED] ?: true,
            flipTransitionStyle = p[Keys.FLIP_STYLE]?.let { runCatching { FlipTransitionStyle.valueOf(it) }.getOrNull() }
                ?: FlipTransitionStyle.BOOK_3D_FLIP,
            leftFlipPanelOrder = fullOrder,
            hiddenFlipPanels = hiddenSet,
            showWaveBarInRightFlip = p[Keys.SHOW_WAVE_RIGHT] ?: true,
            showUsageBadgesOnHome = p[Keys.SHOW_USAGE_HOME] ?: true,
            entryTimePromptEnabled = p[Keys.ENTRY_TIME_PROMPT] ?: true,
            defaultCooldownMinutes = p[Keys.DEFAULT_COOLDOWN_MIN] ?: 5
        )
    }

    suspend fun setEntryTimeConfig(enabled: Boolean, cooldownMin: Int) = context.dataStore.edit {
        it[Keys.ENTRY_TIME_PROMPT] = enabled
        it[Keys.DEFAULT_COOLDOWN_MIN] = cooldownMin
    }

    suspend fun setWallpaperConfig(style: ZenWallpaperStyle, intensity: Float, customUri: String? = null) = context.dataStore.edit {
        it[Keys.WALLPAPER_STYLE] = style.name
        it[Keys.WALLPAPER_INTENSITY] = intensity
        if (customUri != null) {
            it[Keys.CUSTOM_WALLPAPER_URI] = customUri
        }
    }

    suspend fun setHomeScreenConfig(
        use24h: Boolean,
        showClock: Boolean,
        showDateBattery: Boolean,
        showProfileToggle: Boolean,
        showBottomShortcuts: Boolean,
        alignment: HomeAlignment,
        displayMode: HomeAppDisplayMode,
        appFontSp: Int
    ) = context.dataStore.edit {
        it[Keys.USE_24H] = use24h
        it[Keys.SHOW_CLOCK_HOME] = showClock
        it[Keys.SHOW_DATE_BATT_HOME] = showDateBattery
        it[Keys.SHOW_PROFILE_HOME] = showProfileToggle
        it[Keys.SHOW_SHORTCUTS_HOME] = showBottomShortcuts
        it[Keys.HOME_ALIGNMENT] = alignment.name
        it[Keys.HOME_APP_DISPLAY] = displayMode.name
        it[Keys.HOME_APP_FONT_SP] = appFontSp
    }

    suspend fun setFlipConfig(
        leftEnabled: Boolean,
        rightEnabled: Boolean,
        style: FlipTransitionStyle,
        showWaveInRight: Boolean,
        showUsageHome: Boolean
    ) = context.dataStore.edit {
        it[Keys.LEFT_FLIP_ENABLED] = leftEnabled
        it[Keys.RIGHT_FLIP_ENABLED] = rightEnabled
        it[Keys.FLIP_STYLE] = style.name
        it[Keys.SHOW_WAVE_RIGHT] = showWaveInRight
        it[Keys.SHOW_USAGE_HOME] = showUsageHome
    }

    suspend fun setLeftFlipPanelOrder(order: List<FlipPanelId>) = context.dataStore.edit {
        it[Keys.LEFT_FLIP_ORDER] = order.joinToString(",") { id -> id.name }
    }

    suspend fun setHiddenFlipPanels(hidden: Set<FlipPanelId>) = context.dataStore.edit {
        it[Keys.HIDDEN_FLIP_PANELS] = hidden.joinToString(",") { id -> id.name }
    }

    suspend fun ensureFirstLaunchRecorded(installTimeMs: Long) = context.dataStore.edit {
        val current = it[Keys.FIRST_LAUNCH_MS] ?: 0L
        if (current == 0L) {
            it[Keys.FIRST_LAUNCH_MS] = minOf(installTimeMs, System.currentTimeMillis())
        }
    }

    suspend fun setProStatus(unlocked: Boolean, planType: ProPlanType) = context.dataStore.edit {
        it[Keys.IS_PRO_UNLOCKED] = unlocked
        it[Keys.PRO_PLAN_TYPE] = planType.name
    }

    suspend fun updateThemeMode(mode: LauncherThemeMode) = context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun updateAccentColor(hex: Long) = context.dataStore.edit { it[Keys.ACCENT_COLOR] = hex }
    suspend fun updateClockStyle(style: ClockStyle) = context.dataStore.edit { it[Keys.CLOCK_STYLE] = style.name }
    suspend fun updateFontChoice(font: FontChoice) = context.dataStore.edit { it[Keys.FONT_CHOICE] = font.name }
    suspend fun updateHideStatusBar(hide: Boolean) = context.dataStore.edit { it[Keys.HIDE_STATUS_BAR] = hide }
    suspend fun updateSortOrder(order: AppSortOrder) = context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    suspend fun updateLanguage(lang: AppLanguage) = context.dataStore.edit { it[Keys.LANGUAGE] = lang.code }
    suspend fun updateActiveProfile(profile: ProfileTag) = context.dataStore.edit { it[Keys.ACTIVE_PROFILE] = profile.name }
    suspend fun setHardModeUntil(untilMs: Long) = context.dataStore.edit { it[Keys.HARD_MODE_UNTIL] = untilMs }
    suspend fun setAllowOnlyActive(active: Boolean) = context.dataStore.edit { it[Keys.ALLOW_ONLY_ACTIVE] = active }
    suspend fun setUninstallProtection(enabled: Boolean) = context.dataStore.edit { it[Keys.UNINSTALL_PROT] = enabled }
    suspend fun setReelGateEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.REEL_GATE_ENABLED] = enabled }
    suspend fun setReelTiming(pauseSec: Int, autoCloseSec: Int, fallbackSec: Int) = context.dataStore.edit {
        it[Keys.REEL_PAUSE_SEC] = pauseSec
        it[Keys.REEL_AUTOCLOSE_SEC] = autoCloseSec
        it[Keys.REEL_FALLBACK_SEC] = fallbackSec
    }
    suspend fun setBreatheDelaySeconds(sec: Int) = context.dataStore.edit { it[Keys.BREATHE_DELAY_SEC] = sec }
    suspend fun setUsageBreakerMinutes(min: Int) = context.dataStore.edit { it[Keys.USAGE_BREAKER_MIN] = min }
    suspend fun setNotificationDigestEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.NOTIF_DIGEST] = enabled }
    suspend fun setVpnBlockerEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.VPN_BLOCKER] = enabled }
    suspend fun setDoubleTapToSleep(enabled: Boolean) = context.dataStore.edit { it[Keys.DOUBLE_TAP_SLEEP] = enabled }
    suspend fun addFocusGems(delta: Int) = context.dataStore.edit {
        val current = it[Keys.FOCUS_GEMS] ?: 0
        it[Keys.FOCUS_GEMS] = (current + delta).coerceAtLeast(0)
    }

    suspend fun setPin(rawPin: String) = context.dataStore.edit {
        it[Keys.PIN_HASH] = if (rawPin.isBlank()) "" else hashPin(rawPin)
    }

    fun verifyPin(rawPin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return true
        return hashPin(rawPin) == storedHash
    }

    private fun hashPin(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
